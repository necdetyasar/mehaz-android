package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.MiniJson
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.util.Base64
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/** Dosya Kütüphane.html biçimine uymuyor; ileti kullanıcıya gösterilebilecek sade Türkçedir. */
class KitapDosyasiHatasi(mesaj: String) : IllegalArgumentException(mesaj)

data class IcindekilerSatiri(val duzey: Int, val baslik: String, val sayfaNo: Int)

/** Bir kitabın meta bilgisi (KITAP_BICIMI.md "meta alanları"), denetlenmiş. */
data class KitapMeta(
    val id: String,
    val baslik: String,
    val arapcaBaslik: String?,
    val muellif: String?,
    val dil: String,
    val renk: Int?,
    val parcaBoyu: Int,
    val sayfaNumaralari: List<Int>,
    val icindekiler: List<IcindekilerSatiri>,
    val aranmayanlar: Set<Int>,
    val birim: String?,
    val sayfaBasliklari: List<String?>?,
) {
    val sayfaSayisi: Int get() = sayfaNumaralari.size
    val parcaSayisi: Int get() = (sayfaSayisi + parcaBoyu - 1) / parcaBoyu
}

/** Veritabanına yazılacak hâliyle bir sayfa. [bloklarJson] blok dizisidir (H ve F temizlenmiş). */
data class KitapSayfasi(
    val sira: Int,
    val no: Int,
    val baslik: String?,
    val bloklarJson: String,
    val aranabilir: Boolean,
)

/**
 * Kütüphane.html ayrıştırıcısı (Görev 2.2b, KITAP_BICIMI.md).
 *
 * Dosya belleğe alınmaz: [tara] bir kez baştan sona okur, meta'yı ve her parçanın dosyadaki yerini
 * not eder. [sayfalar] bir kitabın parçalarını sırayla, yalnız gerekeni okuyarak açar.
 */
object KutuphaneDosyasi {

    private val KIMLIK = Regex("^[A-Za-z0-9_-]{1,64}$")
    private const val EN_BUYUK_META = 32 * 1024 * 1024
    private const val EN_BUYUK_PARCA = 64 * 1024 * 1024
    private const val EN_BUYUK_ACILMIS = 64 * 1024 * 1024
    private const val EN_COK_SAYFA = 200_000

    /** Dosyadaki bir parçanın ham (base64) içeriğinin yeri. */
    data class ParcaYeri(val bas: Long, val son: Long)

    class Tarama(val kitaplar: List<KitapMeta>, val parcalar: Map<String, Map<Int, ParcaYeri>>)

    /** Dosyayı tarar: meta'yı okur ve denetler, parça yerlerini toplar. */
    fun tara(dosya: File): Tarama {
        var metaMetni: String? = null
        val parcalar = HashMap<String, HashMap<Int, ParcaYeri>>()
        BufferedInputStream(FileInputStream(dosya), 1 shl 16).use { girdi ->
            val t = BetikTarayici(girdi)
            while (true) {
                val b = t.sonrakiBetik(metaIcin = { it == "meta" }) ?: break
                when {
                    b.id == "meta" -> {
                        if (metaMetni != null) throw KitapDosyasiHatasi("Dosyada iki kitap listesi (meta) var.")
                        metaMetni = b.icerik ?: throw KitapDosyasiHatasi("Kitap listesi (meta) çok büyük.")
                    }
                    b.id != null && b.id.startsWith("d-") -> {
                        val ayrac = b.id.lastIndexOf('-')
                        val kitap = b.id.substring(2, ayrac.coerceAtLeast(2))
                        val no = b.id.substring(ayrac + 1).toIntOrNull()
                        if (ayrac <= 2 || no == null || no < 0 || !KIMLIK.matches(kitap)) continue
                        val k = parcalar.getOrPut(kitap) { HashMap() }
                        if (k.put(no, ParcaYeri(b.bas, b.son)) != null) {
                            throw KitapDosyasiHatasi("\"$kitap\" kitabının $no. parçası iki kez var.")
                        }
                    }
                }
            }
        }
        val meta = metaMetni ?: throw KitapDosyasiHatasi("Bu dosya bir Me'haz kütüphanesi değil: kitap listesi (meta) bulunamadı.")
        val kitaplar = metaCozumle(meta)
        return Tarama(kitaplar, parcalar)
    }

    /** meta JSON'unu denetler. */
    fun metaCozumle(metin: String): List<KitapMeta> {
        val kok = try {
            MiniJson.oku(metin)
        } catch (e: MiniJson.JsonHatasi) {
            throw KitapDosyasiHatasi("Kitap listesi (meta) okunamadı: ${e.message}")
        }
        val liste = kok as? List<*> ?: throw KitapDosyasiHatasi("Kitap listesi (meta) bir dizi değil.")
        if (liste.isEmpty()) throw KitapDosyasiHatasi("Dosyada kitap yok.")
        val sonuc = liste.mapIndexed { i, o -> kitapMeta(o, i + 1) }
        val tekrar = sonuc.groupBy { it.id }.filterValues { it.size > 1 }.keys
        if (tekrar.isNotEmpty()) throw KitapDosyasiHatasi("Aynı kimlikli kitap birden çok kez var: ${tekrar.joinToString()}")
        return sonuc
    }

    private fun tam(o: Any?): Int? {
        val d = o as? Double ?: return null
        if (d != Math.rint(d) || d < Int.MIN_VALUE || d > Int.MAX_VALUE) return null
        return d.toInt()
    }

    private fun kitapMeta(o: Any?, sira: Int): KitapMeta {
        val m = o as? Map<*, *> ?: throw KitapDosyasiHatasi("$sira. kitabın bilgisi okunamadı.")
        val id = (m["id"] as? String)?.takeIf { KIMLIK.matches(it) }
            ?: throw KitapDosyasiHatasi("$sira. kitabın kimliği (id) geçersiz.")
        fun hata(n: String): Nothing = throw KitapDosyasiHatasi("\"$id\" kitabında $n geçersiz.")
        fun secimliMetin(k: String): String? = when (val v = m[k]) {
            null -> null
            is String -> v.takeIf { it.isNotBlank() }?.also { if (it.length > 2000) hata(k) }
            else -> hata(k)
        }
        val baslik = (m["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 2000 } ?: hata("ad (title)")
        val dil = (m["lang"] as? String)?.takeIf { it == "tr" || it == "ar" } ?: hata("dil (lang)")
        val renk = m["hue"]?.let { tam(it) ?: hata("renk (hue)") }
        val ch = tam(m["ch"])?.takeIf { it in 1..100_000 } ?: hata("parça boyu (ch)")
        val nums = (m["nums"] as? List<*>) ?: hata("sayfa numaraları (nums)")
        if (nums.isEmpty() || nums.size > EN_COK_SAYFA) hata("sayfa numaraları (nums)")
        val numaralar = ArrayList<Int>(nums.size)
        for (n in nums) {
            val v = tam(n) ?: hata("sayfa numaraları (nums)")
            if (numaralar.isNotEmpty() && v <= numaralar.last()) hata("sayfa numaraları (nums; artan olmalı)")
            numaralar += v
        }
        val toc = when (val t = m["toc"]) {
            null -> emptyList()
            is List<*> -> t.map { s ->
                val l = s as? List<*> ?: hata("içindekiler (toc)")
                val d = tam(l.getOrNull(0))?.takeIf { it in 1..5 } ?: hata("içindekiler düzeyi")
                val b = l.getOrNull(1) as? String ?: hata("içindekiler başlığı")
                val p = tam(l.getOrNull(2)) ?: hata("içindekiler sayfası")
                IcindekilerSatiri(d, b, p)
            }
            else -> hata("içindekiler (toc)")
        }
        val ns = when (val v = m["ns"]) {
            null -> emptySet()
            is List<*> -> v.map { tam(it) ?: hata("aranmayan sayfalar (ns)") }.toSet()
            else -> hata("aranmayan sayfalar (ns)")
        }
        // at: okuyucudaki gibi sayfa NUMARASIYLA dizinlenir (at[n-1]); sayfa sayısıyla değil.
        val at = when (val v = m["at"]) {
            null -> null
            is List<*> -> {
                if (v.size > 2_000_000) hata("sayfa başlıkları (at)")
                v.map { x -> if (x == null) null else x as? String ?: hata("sayfa başlıkları (at)") }
            }
            else -> hata("sayfa başlıkları (at)")
        }
        val birim = secimliMetin("unit")
        // Okuyucu birimi kaçışsız yazar ("‹ Önceki " + unit): işaretleme karakteri kabul edilmez.
        if (birim != null && birim.any { it in "<>&\"'`" }) hata("birim (unit)")
        return KitapMeta(
            id = id,
            baslik = baslik,
            arapcaBaslik = secimliMetin("ar"),
            muellif = secimliMetin("author"),
            dil = dil,
            renk = renk,
            parcaBoyu = ch,
            sayfaNumaralari = numaralar,
            icindekiler = toc,
            aranmayanlar = ns,
            birim = birim,
            sayfaBasliklari = at,
        )
    }

    /** Temizlik sayaçları (rapor için). */
    class Sayac {
        var silinenEtiket = 0
        var silinenNitelik = 0
        var bilinmeyenBlok = 0
    }

    val BILINEN_BLOKLAR = setOf("p", "q", "h", "h1", "h2", "h3", "H", "M", "F", "R", "r", "x")

    /** İçeriği kullanılmayan türler (ayraç, okunamayan Arapça yer tutucusu). */
    private val ICERIKSIZ = setOf("r", "x")

    /** Bilinmeyen tür okuyucuda sınıf adı olarak yazılır: yalnız harf ve rakam. */
    private val TUR_ADI = Regex("^[A-Za-z0-9]{1,3}$")

    /** R: ilgili yazılar, virgüllü sayfa numaraları (okuyucu bağlantıya kaçışsız yazar). */
    private val ILGILI = Regex("^\\s*\\d{1,9}(\\s*,\\s*\\d{1,9})*\\s*$")

    /**
     * Kitabın sayfalarını sırayla [islem]'e verir; her parça yalnız gerektiğinde okunur. Parça eksik, bozuk
     * veya meta ile uyuşmuyorsa [KitapDosyasiHatasi] fırlatır. [islem] hata fırlatırsa dosya yine kapanır.
     */
    fun sayfalariOku(dosya: File, tarama: Tarama, kitap: KitapMeta, sayac: Sayac = Sayac(), islem: (KitapSayfasi) -> Unit) {
        val yerler = tarama.parcalar[kitap.id] ?: emptyMap()
        RandomAccessFile(dosya, "r").use { raf ->
            for (pc in 0 until kitap.parcaSayisi) {
                val yer = yerler[pc] ?: throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabının ${pc + 1}. parçası dosyada yok.")
                val bas = pc * kitap.parcaBoyu
                val adet = minOf(kitap.parcaBoyu, kitap.sayfaSayisi - bas)
                val sayfaListesi = parcaAc(raf, yer, kitap)
                if (sayfaListesi.size != adet) {
                    throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabının ${pc + 1}. parçasında $adet yerine ${sayfaListesi.size} sayfa var.")
                }
                sayfaListesi.forEachIndexed { k, s ->
                    val sira = bas + k
                    val l = s as? List<*>
                    val no = tam(l?.getOrNull(0))
                    val bloklar = l?.getOrNull(1) as? List<*>
                    if (no == null || bloklar == null) throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabında ${sira + 1}. sayfa okunamadı.")
                    if (no != kitap.sayfaNumaralari[sira]) {
                        throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabında ${sira + 1}. sayfanın numarası $no, beklenen ${kitap.sayfaNumaralari[sira]}.")
                    }
                    islem(
                        KitapSayfasi(
                            sira = sira,
                            no = no,
                            baslik = kitap.sayfaBasliklari?.getOrNull(no - 1),
                            bloklarJson = MiniJson.yaz(bloklariTemizle(bloklar, kitap, no, sayac)),
                            aranabilir = no !in kitap.aranmayanlar,
                        ),
                    )
                }
            }
        }
    }

    /** Bütün sayfalar liste olarak (küçük kitaplar ve testler için). */
    fun sayfalar(dosya: File, tarama: Tarama, kitap: KitapMeta, sayac: Sayac = Sayac()): List<KitapSayfasi> =
        ArrayList<KitapSayfasi>().also { l -> sayfalariOku(dosya, tarama, kitap, sayac) { l += it } }

    private fun bloklariTemizle(bloklar: List<*>, kitap: KitapMeta, no: Int, sayac: Sayac): List<Any?> = bloklar.map { b ->
        val l = b as? List<*>
        val tur = l?.getOrNull(0) as? String
        fun bozuk(ne: String): Nothing = throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabında s. $no'de $ne.")
        if (l == null || tur == null) bozuk("bozuk blok")
        if (tur !in BILINEN_BLOKLAR) {
            if (!TUR_ADI.matches(tur)) bozuk("geçersiz blok türü")
            sayac.bilinmeyenBlok++
        }
        if (tur !in ICERIKSIZ && l.getOrNull(1) !is String) bozuk("içeriği okunamayan blok ($tur)")
        if (tur == "R" && !ILGILI.matches(l[1] as String)) bozuk("geçersiz ilgili yazı listesi")
        if (tur == "H" || tur == "F") {
            val html = l[1] as String
            val t = HtmlTemizleyici.temizleRaporlu(html)
            sayac.silinenEtiket += t.silinenEtiket
            sayac.silinenNitelik += t.silinenNitelik
            l.toMutableList().also { it[1] = t.html }
        } else {
            l
        }
    }

    private fun parcaAc(raf: RandomAccessFile, yer: ParcaYeri, kitap: KitapMeta): List<*> {
        val uzunluk = yer.son - yer.bas
        if (uzunluk > EN_BUYUK_PARCA) throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabında çok büyük parça.")
        val ham = ByteArray(uzunluk.toInt())
        raf.seek(yer.bas)
        raf.readFully(ham)
        val sikistirilmis = try {
            Base64.getMimeDecoder().decode(ham)
        } catch (e: IllegalArgumentException) {
            throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabında bozuk parça (base64).")
        }
        val metin = try {
            ac(sikistirilmis)
        } catch (e: DataFormatException) {
            throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabında bozuk parça (sıkıştırma).")
        }
        return try {
            MiniJson.oku(metin) as? List<*>
        } catch (e: MiniJson.JsonHatasi) {
            null
        } ?: throw KitapDosyasiHatasi("\"${kitap.baslik}\" kitabında bozuk parça (JSON).")
    }

    private fun ac(veri: ByteArray): String {
        val inf = Inflater()
        try {
            inf.setInput(veri)
            val cikti = ByteArrayOutputStream(minOf(veri.size * 4, 1 shl 20))
            val tampon = ByteArray(64 * 1024)
            while (!inf.finished()) {
                val n = inf.inflate(tampon)
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) throw DataFormatException("eksik veri")
                cikti.write(tampon, 0, n)
                if (cikti.size() > EN_BUYUK_ACILMIS) throw DataFormatException("çok büyük")
            }
            return cikti.toString(Charsets.UTF_8.name())
        } finally {
            inf.end()
        }
    }

    // ---- Akış tarayıcı: <script ...>içerik</script> ----

    private class Betik(val id: String?, val bas: Long, val son: Long, val icerik: String?)

    private class BetikTarayici(private val g: BufferedInputStream) {
        private var konum = 0L

        private fun oku(): Int {
            val b = g.read()
            if (b >= 0) konum++
            return b
        }

        /** "<script" bulana dek ilerler (büyük/küçük harf duyarsız). */
        private fun ara(desen: ByteArray): Boolean {
            var e = 0
            while (true) {
                val b = oku()
                if (b < 0) return false
                val k = if (b in 'A'.code..'Z'.code) b + 32 else b
                e = if (k == desen[e].toInt()) e + 1 else if (k == desen[0].toInt()) 1 else 0
                if (e == desen.size) return true
            }
        }

        fun sonrakiBetik(metaIcin: (String?) -> Boolean): Betik? {
            while (true) {
                if (!ara(ACILIS)) return null
                // "<script" ardından boşluk veya '>' gelmeli
                val etiket = StringBuilder()
                var b = oku()
                if (b < 0) return null
                if (b != '>'.code && !(b.toChar().isWhitespace())) continue
                while (b >= 0 && b != '>'.code) {
                    etiket.append(b.toChar())
                    if (etiket.length > 4096) throw KitapDosyasiHatasi("Dosyada bozuk etiket var.")
                    b = oku()
                }
                if (b < 0) return null
                val id = ID_NITELIGI.find(etiket)?.let { it.groupValues[2].ifEmpty { it.groupValues[3] } }
                val bas = konum
                val topla = metaIcin(id)
                val tampon = if (topla) ByteArrayOutputStream() else null
                // "</script" bul
                var e = 0
                val desen = KAPANIS
                while (true) {
                    val c = oku()
                    if (c < 0) throw KitapDosyasiHatasi("Dosya yarım: kapanmamış bölüm var.")
                    val k = if (c in 'A'.code..'Z'.code) c + 32 else c
                    if (tampon != null) {
                        tampon.write(c)
                        if (tampon.size() > EN_BUYUK_META) return Betik(id, bas, konum, null).also { atla(desen) }
                    }
                    e = if (k == desen[e].toInt()) e + 1 else if (k == desen[0].toInt()) 1 else 0
                    if (e == desen.size) break
                }
                val son = konum - desen.size
                val icerik = tampon?.let { val a = it.toByteArray(); String(a, 0, a.size - desen.size, Charsets.UTF_8) }
                return Betik(id, bas, son, icerik)
            }
        }

        private fun atla(desen: ByteArray) {
            var e = 0
            while (true) {
                val c = oku()
                if (c < 0) return
                val k = if (c in 'A'.code..'Z'.code) c + 32 else c
                e = if (k == desen[e].toInt()) e + 1 else if (k == desen[0].toInt()) 1 else 0
                if (e == desen.size) return
            }
        }

        companion object {
            val ACILIS = "<script".toByteArray()
            val KAPANIS = "</script".toByteArray()
            val ID_NITELIGI = Regex("""(?i)(^|\s)id\s*=\s*(?:"([^"]*)"|'([^']*)')""")
        }
    }
}
