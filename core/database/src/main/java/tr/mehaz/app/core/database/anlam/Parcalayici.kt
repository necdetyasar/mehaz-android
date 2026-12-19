package tr.mehaz.app.core.database.anlam

import tr.mehaz.app.core.database.arama.SayfaMetni

/**
 * Anlam dizini parçalaması (ARAMA.md 6, Görev 6.3a). Bir sayfanın aranan metni (SayfaMetni.cikar ile aynı metin)
 * en çok [EN_COK] belirteçlik parçalara bölünür; ardışık parçalar ~[ORTUSME] belirteç örtüşür.
 *
 * - Sınırlar blok (paragraf) sınırlarıdır; bir blok sığmazsa cümle, o da sığmazsa kelime sınırından bölünür.
 * - Başlık bloğu kendinden sonraki blokla aynı parçada kalır (başlık bağı kopmaz); başlık yeni parça başlatır.
 * - Parça sayfayı aşmaz: her parçanın sayfası ve metindeki yeri ([Parca.bas], [Parca.son]) kesindir; sonuçta
 *   gösterilen metin ve sayfa numarası her zaman veritabanındaki kitap metninden gelir.
 * - Dipnotlar sayfa metninde olduğu gibi kalır (SayfaMetni zengin bloktaki dipnot numarasını atar, metni değil).
 */
object Parcalayici {
    /**
     * Parçalama kuralları değişirse artar; anlam dizini yeni kuşakla yeniden kurulur.
     * 2 (1.22.0, K63): modele giden Arapça metinden hareke ve tatvil silinir (harekeli metin anlam aramasını bozuyor).
     * 3 (1.25.0, K68): parçanın başlığı sayfa başlığı yerine içindekilerden bölüm yolu ("Kitap — Bab › Fasıl").
     */
    const val SURUM = 3
    const val EN_COK = 400
    const val ORTUSME = 48
    /** Bundan kısa parça tek başına anlam taşımaz; sayfada başka parça varsa öncekine katılır. */
    const val EN_AZ = 8

    /** [bas], [son]: sayfa metninde (SayfaMetni.cikar) karakter aralığı, son hariç. */
    data class Parca(val sira: Int, val bas: Int, val son: Int, val metin: String)

    private class Birim(val bas: Int, val son: Int, val belirtec: Int, val baslik: Boolean)

    private val CUMLE_SONU = Regex("(?<=[.!?;:؟؛۔])\\s+")

    /** [say]: modelin belirteçleyicisiyle belirteç sayısı. */
    fun parcala(bloklarJson: String, say: (String) -> Int, enCok: Int = EN_COK, ortusme: Int = ORTUSME): List<Parca> {
        require(enCok > ortusme * 2 && ortusme >= 0)
        val bolumler = SayfaMetni.bolumler(bloklarJson)
        val metin = bolumler.joinToString(" ") { it.metin }
        val birimler = ArrayList<Birim>()
        var konum = 0
        for (b in bolumler) {
            val bas = konum
            konum += b.metin.length + 1
            if (b.metin.isBlank()) continue
            bol(metin, bas, bas + b.metin.length, b.baslik, say, enCok, birimler)
        }
        if (birimler.isEmpty()) return emptyList()

        val araliklar = ArrayList<IntArray>() // [bas, son]
        var bas = -1
        var son = -1
        var toplam = 0
        var basliktaBekliyor = false
        fun kapat() {
            if (bas >= 0 && son > bas) araliklar += intArrayOf(bas, son)
        }
        for (b in birimler) {
            val yeniBaslik = b.baslik && !basliktaBekliyor && bas >= 0
            if (bas < 0) {
                bas = b.bas; son = b.son; toplam = b.belirtec
            } else if (yeniBaslik || (!basliktaBekliyor && toplam + b.belirtec > enCok)) {
                // Başlıktan hemen sonraki blok sınırı aşsa da başlıkla kalır (model 2048 belirtece kadar okur).
                kapat()
                // Örtüşme: önceki parçanın sonundan ~ortusme belirteç (başlıkla başlayan parçada örtüşme yok).
                val o = if (yeniBaslik || ortusme == 0) b.bas else ortusmeBasi(metin, bas, son, say, ortusme, enCok - b.belirtec)
                // Örtüşmeye yer yoksa (o == son) parça bir sonraki birimin başından başlar, boşluktan değil.
                bas = if (o < son) minOf(o, b.bas) else b.bas
                son = b.son
                toplam = (if (bas < b.bas) say(metin.substring(bas, b.bas)) else 0) + b.belirtec
            } else {
                son = b.son
                toplam += b.belirtec
            }
            basliktaBekliyor = b.baslik
        }
        kapat()
        // Çok kısa son parça öncekine katılır (sığıyorsa).
        if (araliklar.size >= 2) {
            val sonA = araliklar.last()
            val parca = metin.substring(sonA[0], sonA[1])
            val onceki = araliklar[araliklar.size - 2]
            if (say(parca) < EN_AZ && say(metin.substring(onceki[0], sonA[1])) <= enCok) {
                araliklar.removeAt(araliklar.size - 1)
                onceki[1] = sonA[1]
            }
        }
        return araliklar.mapIndexed { i, a -> Parca(i, a[0], a[1], metin.substring(a[0], a[1])) }
    }

    /**
     * Modele giden metin: kalın yazı işaretleri (\u0001/\u0002) çıkarılır; Arapça hareke, Kur'an işaretleri ve tatvil
     * silinir (K63). Ofsetler değişmez: bu yalnız modele giden kopyadır, gösterilen metin ve aralık kitabın metnidir.
     */
    fun modelMetni(metin: String): String = harekesiz(metin.replace("\u0001", "").replace("\u0002", ""))

    /**
     * Arapça hareke (U+064B–U+065F), üstün elif (U+0670), Kur'an işaretleri (U+06D6–U+06ED) ve tatvil (U+0640) silinir;
     * harfler ve öbür diller olduğu gibi kalır. Sorgu metnine de uygulanır (dizinle aynı biçim).
     */
    fun harekesiz(metin: String): String {
        if (metin.none { harekeMi(it) }) return metin
        val sb = StringBuilder(metin.length)
        for (c in metin) if (!harekeMi(c)) sb.append(c)
        return sb.toString()
    }

    private fun harekeMi(c: Char): Boolean =
        c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED' || c == '\u0640'


    /** Bir bloğu birimlere böler: sığarsa tek birim; değilse cümleler; cümle de sığmazsa kelime kelime. */
    private fun bol(metin: String, bas: Int, son: Int, baslik: Boolean, say: (String) -> Int, enCok: Int, l: MutableList<Birim>) {
        val (b, s) = kirp(metin, bas, son) ?: return
        val n = say(metin.substring(b, s))
        if (n <= enCok) {
            l += Birim(b, s, n, baslik)
            return
        }
        val cumleler = parcalarAyir(metin, b, s, CUMLE_SONU)
        if (cumleler.size > 1) {
            for ((cb, cs) in cumleler) bol(metin, cb, cs, false, say, enCok, l)
            return
        }
        // Tek uzun cümle: kelimelerle, sığdığı kadar.
        var ab = b
        var sonKelime = b
        var i = b
        while (i < s) {
            val bosluk = metin.indexOf(' ', i).let { if (it < 0 || it >= s) s else it }
            if (say(metin.substring(ab, bosluk)) > enCok && sonKelime > ab) {
                l += Birim(ab, sonKelime, say(metin.substring(ab, sonKelime)), false)
                ab = sonKelime + 1
            }
            sonKelime = bosluk
            i = bosluk + 1
        }
        if (s > ab && say(metin.substring(ab, s)) <= enCok) {
            kirp(metin, ab, s)?.let { (kb, ks) -> l += Birim(kb, ks, say(metin.substring(kb, ks)), false) }
        } else if (s > ab) {
            // Boşluksuz çok uzun dizgi (olağan dışı): karakterle bölünür.
            var x = ab
            while (x < s) {
                var y = minOf(s, x + enCok)
                while (y > x + 1 && say(metin.substring(x, y)) > enCok) y = x + (y - x) * 3 / 4
                kirp(metin, x, y)?.let { (kb, ks) -> l += Birim(kb, ks, say(metin.substring(kb, ks)), false) }
                x = y
            }
        }
    }

    private fun parcalarAyir(metin: String, bas: Int, son: Int, ayirici: Regex): List<Pair<Int, Int>> {
        val l = ArrayList<Pair<Int, Int>>()
        var x = bas
        for (m in ayirici.findAll(metin.substring(bas, son))) {
            val y = bas + m.range.first
            if (y > x) l += x to y
            x = bas + m.range.last + 1
        }
        if (son > x) l += x to son
        return l
    }

    private fun kirp(metin: String, bas: Int, son: Int): Pair<Int, Int>? {
        var b = bas
        var s = son
        while (b < s && metin[b].isWhitespace()) b++
        while (s > b && metin[s - 1].isWhitespace()) s--
        return if (s > b) b to s else null
    }

    /** Parçanın sonundan geriye kelime kelime: ~[ortusme] belirteç (en çok [sinir]) kapsayan başlangıç. */
    private fun ortusmeBasi(metin: String, bas: Int, son: Int, say: (String) -> Int, ortusme: Int, sinir: Int): Int {
        var o = son
        var i = son
        while (i > bas) {
            val k = metin.lastIndexOf(' ', i - 1)
            val aday = if (k < bas) bas else k + 1
            val n = say(metin.substring(aday, son))
            if (n > minOf(ortusme, sinir)) break
            o = aday
            if (n >= ortusme || aday == bas) break
            i = k
        }
        return o
    }

    /** İçindekiler satırı (toc): düzey 1 en üst. */
    data class Baslik(val duzey: Int, val baslik: String, val sayfaNo: Int)

    /** Bölüm yolunda en çok bu kadar düzey (en alttakiler) ve bu kadar harf. */
    const val YOL_DUZEY = 3
    const val YOL_HARF = 160

    /**
     * Sayfanın bölüm yolu (1.25.0): içindekiler sırasıyla gezilir; sayfaya kadar (sayfa no ≤ [sayfaNo]) açılan her başlık
     * kendi düzeyinden alttakileri kapatır. Sonuç en dıştan içe başlıklar ("Kitâbü't-Tahâre", "Bâbü'l-Mesh"); en çok
     * [YOL_DUZEY] düzey. Başlık metni kitaptan gelir; model yazmaz. İçindekiler yoksa boş.
     */
    fun bolumYolu(icindekiler: List<Baslik>, sayfaNo: Int): List<String> {
        val yigin = ArrayList<Baslik>()
        for (b in icindekiler) {
            if (b.sayfaNo > sayfaNo) continue
            val t = b.baslik.trim()
            if (t.isEmpty()) continue
            while (yigin.isNotEmpty() && yigin.last().duzey >= b.duzey) yigin.removeAt(yigin.size - 1)
            yigin += b.copy(baslik = t)
        }
        return yigin.takeLast(YOL_DUZEY).map { it.baslik }
    }

    /**
     * Gömmede parçanın başlığı: "Kitap — Bab › Fasıl"; bölüm yolu yoksa sayfa başlığı (1.24 davranışı). Çok uzunsa
     * dıştaki başlıklar atılır (en içteki kalır).
     */
    fun parcaBasligi(kitap: String?, yol: List<String>, sayfaBasligi: String?): String? {
        var y = yol
        while (y.size > 1 && y.joinToString(" › ").length > YOL_HARF) y = y.drop(1)
        val bolum = y.joinToString(" › ").take(YOL_HARF).ifBlank { null } ?: sayfaBasligi?.takeIf { it.isNotBlank() }
        return listOfNotNull(kitap?.takeIf { it.isNotBlank() }, bolum).joinToString(" — ").ifEmpty { null }
    }
}

/**
 * Anlam modeli (Görev 6.3a). Uygulamada ONNX Runtime ile EmbeddingGemma; testte uydurma gömücü.
 * Vektörler birim uzunlukta (L2 normalize) döner.
 */
interface Gomucu {
    /** Vektör boyutu. */
    val boyut: Int
    /** Model dosyasının SHA-256 özeti: dizin kuşağı buna bağlıdır. */
    val modelOzeti: String
    fun belirtecSay(metin: String): Int
    /** [baslik]: eser (ve bölüm) adı; yoksa null. */
    fun belgeler(parcalar: List<Pair<String?, String>>): List<FloatArray>
    fun sorgu(metin: String): FloatArray
}

/** EmbeddingGemma'nın kendi istem biçimleri (model kartı: arama sorgusu ve belge). */
object GemmaIstemleri {
    fun sorgu(metin: String) = "task: search result | query: ${Parcalayici.harekesiz(metin)}"
    fun belge(baslik: String?, metin: String) = "title: ${baslik?.takeIf { it.isNotBlank() } ?: "none"} | text: $metin"
}

/**
 * Qwen3-Embedding istem biçimleri (1.25.0, K68; model kartı): sorguda tek satır görev tanımı, belgede istem yok.
 * Belgenin başlığı (eser — bölüm yolu) ilk satıra yazılır. Harekeler Gemma'daki gibi silinir.
 */
object QwenIstemleri {
    const val GOREV = "Given a question, retrieve passages from Islamic books that answer the question"
    fun sorgu(metin: String) = "Instruct: $GOREV\nQuery:${Parcalayici.harekesiz(metin)}"
    fun belge(baslik: String?, metin: String) = baslik?.takeIf { it.isNotBlank() }?.let { "$it\n$metin" } ?: metin
}

/** Vektör ↔ SQLite BLOB (float32, küçük uçlu; sqlite-vec'in beklediği biçim). */
object Vektor {
    fun blob(v: FloatArray): ByteArray {
        val b = java.nio.ByteBuffer.allocate(v.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        for (x in v) b.putFloat(x)
        return b.array()
    }

    fun coz(b: ByteArray): FloatArray {
        val bb = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        return FloatArray(b.size / 4) { bb.getFloat() }
    }

    /** L2 normalize; sıfır ya da sonlu olmayan vektörde null. */
    fun normalize(v: FloatArray): FloatArray? {
        var t = 0.0
        for (x in v) {
            if (!x.isFinite()) return null
            t += x.toDouble() * x
        }
        if (t <= 1e-12) return null
        val k = (1.0 / Math.sqrt(t)).toFloat()
        return FloatArray(v.size) { v[it] * k }
    }
}
