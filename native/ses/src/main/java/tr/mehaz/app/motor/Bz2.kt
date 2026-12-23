package tr.mehaz.app.motor

import java.io.IOException
import java.io.InputStream

/**
 * bzip2 açıcı (3.4.0, K90): ses modeli tek bir `.tar.bz2` dosyası olarak iner, Android'de hazır açıcı yoktur. Açık
 * biçim tanımına göre yazıldı; her bloğun ve bütün dosyanın sağlaması (CRC) denetlenir.
 */
class Bz2Girdisi(private val g: InputStream) : InputStream() {
    private val tampon = ByteArray(1 shl 16)
    private var tamponYer = 0
    private var tamponSon = 0
    private var bitler = 0L
    private var bitSayisi = 0

    private var blokBoyu = 0
    private var tt = IntArray(0)
    private var kalan = 0
    private var yer = 0
    private var tekrar = 0
    private var onceki = -1
    private var ayni = 0
    private var blokCrc = 0
    private var beklenenCrc = 0
    private var toplamCrc = 0
    private var bitti = false

    private fun bayt(): Int {
        if (tamponYer == tamponSon) {
            tamponSon = g.read(tampon)
            tamponYer = 0
            if (tamponSon <= 0) { tamponSon = 0; return -1 }
        }
        return tampon[tamponYer++].toInt() and 0xFF
    }

    private fun bit(n: Int): Int {
        while (bitSayisi < n) {
            val b = bayt()
            if (b < 0) throw IOException("bz2: dosya yarım")
            bitler = (bitler shl 8) or b.toLong()
            bitSayisi += 8
        }
        bitSayisi -= n
        return ((bitler ushr bitSayisi) and ((1L shl n) - 1)).toInt()
    }

    init { baslik() }

    private fun baslik() {
        if (bit(8) != 'B'.code || bit(8) != 'Z'.code || bit(8) != 'h'.code) throw IOException("bz2 değil")
        val d = bit(8) - '0'.code
        if (d !in 1..9) throw IOException("bz2: boy")
        blokBoyu = d * 100_000
        if (tt.size < blokBoyu) tt = IntArray(blokBoyu)
        toplamCrc = 0
        blok()
    }

    /** Sıradaki blok açılır; dosya sonuysa [bitti]. */
    private fun blok() {
        val imza = (bit(24).toLong() shl 24) or bit(24).toLong()
        val crc = (bit(16) shl 16) or bit(16)
        if (imza == 0x177245385090L) {
            if (crc != toplamCrc) throw IOException("bz2: sağlama tutmadı")
            bitSayisi -= bitSayisi % 8
            // Art arda eklenmiş ikinci akış olabilir.
            val b = if (bitSayisi > 0) bit(8) else bayt()
            if (b < 0) { bitti = true; return }
            bitler = (bitler shl 8) or b.toLong()
            bitSayisi += 8
            baslik()
            return
        }
        if (imza != 0x314159265359L) throw IOException("bz2: blok başı bozuk")
        beklenenCrc = crc
        blokCrc = -1
        if (bit(1) != 0) throw IOException("bz2: eski biçim")
        val bas = bit(24)

        val gruplar = bit(16)
        val kullanilan = IntArray(256)
        var n = 0
        for (i in 0 until 16) if (gruplar and (0x8000 ushr i) != 0) {
            val m = bit(16)
            for (j in 0 until 16) if (m and (0x8000 ushr j) != 0) kullanilan[n++] = i * 16 + j
        }
        if (n == 0) throw IOException("bz2: boş blok")
        val alfabe = n + 2

        val tabloSayisi = bit(3)
        val seciciSayisi = bit(15)
        if (tabloSayisi !in 2..6 || seciciSayisi < 1) throw IOException("bz2: tablo")
        val secici = ByteArray(seciciSayisi)
        val sira = IntArray(tabloSayisi) { it }
        for (i in 0 until seciciSayisi) {
            var j = 0
            while (bit(1) == 1) if (++j >= tabloSayisi) throw IOException("bz2: seçici")
            val x = sira[j]
            while (j > 0) { sira[j] = sira[j - 1]; j-- }
            sira[0] = x
            secici[i] = x.toByte()
        }

        val sinir = Array(tabloSayisi) { IntArray(22) }
        val taban = Array(tabloSayisi) { IntArray(22) }
        val simge = Array(tabloSayisi) { IntArray(alfabe) }
        val enAz = IntArray(tabloSayisi)
        for (t in 0 until tabloSayisi) {
            val boy = IntArray(alfabe)
            var u = bit(5)
            for (i in 0 until alfabe) {
                while (true) {
                    if (u !in 1..20) throw IOException("bz2: kod boyu")
                    if (bit(1) == 0) break
                    u += if (bit(1) == 0) 1 else -1
                }
                boy[i] = u
            }
            val az = boy.min()
            val cok = boy.max()
            enAz[t] = az
            var p = 0
            for (b in az..cok) for (i in 0 until alfabe) if (boy[i] == b) simge[t][p++] = i
            val adet = IntArray(22)
            for (b in boy) adet[b]++
            var kod = 0
            var ilk = 0
            for (b in 1..20) {
                taban[t][b] = ilk - kod
                kod += adet[b]
                ilk += adet[b]
                sinir[t][b] = if (b < az) -1 else kod - 1
                kod = kod shl 1
            }
        }

        // Huffman + sıfır koşuları + öne alma (MTF)
        val sayac = IntArray(256)
        val mtf = IntArray(n) { kullanilan[it] }
        var uzunluk = 0
        var grup = -1
        var grupKalan = 0
        var tablo = 0
        var kosu = 0
        var basamak = 1
        while (true) {
            if (grupKalan == 0) {
                if (++grup >= seciciSayisi) throw IOException("bz2: seçici bitti")
                tablo = secici[grup].toInt()
                grupKalan = 50
            }
            grupKalan--
            var b = enAz[tablo]
            var kod = bit(b)
            while (kod > sinir[tablo][b]) { b++; if (b > 20) throw IOException("bz2: kod"); kod = (kod shl 1) or bit(1) }
            val k = kod + taban[tablo][b]
            if (k !in 0 until alfabe) throw IOException("bz2: kod")
            val s = simge[tablo][k]
            if (s <= 1) {
                if (basamak > blokBoyu) throw IOException("bz2: koşu")
                kosu += basamak shl s
                basamak = basamak shl 1
                continue
            }
            if (kosu > 0) {
                if (uzunluk + kosu > blokBoyu) throw IOException("bz2: blok taştı")
                val c = mtf[0]
                sayac[c] += kosu
                repeat(kosu) { tt[uzunluk++] = c }
                kosu = 0
                basamak = 1
            }
            if (s == alfabe - 1) break
            if (uzunluk >= blokBoyu) throw IOException("bz2: blok taştı")
            val c = mtf[s - 1]
            System.arraycopy(mtf, 0, mtf, 1, s - 1)
            mtf[0] = c
            sayac[c]++
            tt[uzunluk++] = c
        }
        if (bas >= uzunluk) throw IOException("bz2: başlangıç")

        // Burrows–Wheeler tersi
        val ilkYer = IntArray(256)
        var t = 0
        for (i in 0 until 256) { ilkYer[i] = t; t += sayac[i] }
        for (i in 0 until uzunluk) {
            val c = tt[i] and 0xFF
            tt[ilkYer[c]] = tt[ilkYer[c]] or (i shl 8)
            ilkYer[c]++
        }
        kalan = uzunluk
        yer = tt[bas] ushr 8
        tekrar = 0
        onceki = -1
        ayni = 0
    }

    private fun sonrakiHam(): Int {
        if (kalan == 0) return -1
        kalan--
        val v = tt[yer]
        yer = v ushr 8
        return v and 0xFF
    }

    override fun read(): Int {
        while (!bitti) {
            if (tekrar > 0) { tekrar--; return cikan(onceki) }
            val c = sonrakiHam()
            if (c < 0) {
                if (blokCrc.inv() != beklenenCrc) throw IOException("bz2: sağlama tutmadı")
                toplamCrc = ((toplamCrc shl 1) or (toplamCrc ushr 31)) xor beklenenCrc
                blok()
                continue
            }
            if (ayni == 4) {
                // Dört aynı bayttan sonraki bayt tekrar sayısıdır.
                tekrar = c
                ayni = 0
                continue
            }
            if (c == onceki) ayni++ else { onceki = c; ayni = 1 }
            return cikan(c)
        }
        return -1
    }

    private fun cikan(c: Int): Int {
        blokCrc = (blokCrc shl 8) xor CRC[(blokCrc ushr 24) xor c]
        return c
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        var i = 0
        while (i < len) {
            val c = read()
            if (c < 0) break
            b[off + i++] = c.toByte()
        }
        return if (i == 0) -1 else i
    }

    override fun close() = g.close()

    private companion object {
        val CRC = IntArray(256) { i ->
            var c = i shl 24
            repeat(8) { c = if (c < 0) (c shl 1) xor 0x04C11DB7 else c shl 1 }
            c
        }
    }
}

/** tar içindeki dosyalar; yalnız düz dosyalar verilir, yolun son parçası addır (klasör dışına yazılamaz). */
object Tar {
    fun gez(g: InputStream, dosya: (ad: String, boy: Long, icerik: InputStream) -> Unit) {
        val bas = ByteArray(512)
        while (true) {
            if (!doldur(g, bas) || bas.all { it == 0.toByte() }) return
            val ad = String(bas, 0, 100, Charsets.UTF_8).substringBefore('\u0000')
            val boy = String(bas, 124, 12, Charsets.US_ASCII).trim(' ', '\u0000').toLongOrNull(8) ?: throw IOException("tar bozuk")
            val tur = bas[156].toInt().toChar()
            val icerik = object : InputStream() {
                var kalan = boy
                override fun read(): Int = if (kalan <= 0) -1 else g.read().also { if (it < 0) throw IOException("tar yarım"); kalan-- }
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (kalan <= 0) return -1
                    val n = g.read(b, off, minOf(len.toLong(), kalan).toInt())
                    if (n < 0) throw IOException("tar yarım")
                    kalan -= n
                    return n
                }
            }
            val kisa = ad.trimEnd('/').substringAfterLast('/')
            if ((tur == '0' || tur == '\u0000') && kisa.isNotEmpty() && kisa != "." && kisa != "..") dosya(kisa, boy, icerik)
            // Kullanılmayan içerik ve 512'ye tamamlayan boşluk atlanır.
            val cop = ByteArray(1 shl 14)
            while (icerik.read(cop, 0, cop.size) >= 0) Unit
            var bosluk = ((512 - boy % 512) % 512).toInt()
            while (bosluk > 0) { val n = g.read(cop, 0, bosluk); if (n < 0) return; bosluk -= n }
        }
    }

    private fun doldur(g: InputStream, b: ByteArray): Boolean {
        var i = 0
        while (i < b.size) { val n = g.read(b, i, b.size - i); if (n < 0) return false; i += n }
        return true
    }
}
