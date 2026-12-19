package tr.mehaz.app.mim

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Alıntı denetimi (1.25.0; Takhrij'in yöntemlerinden, MIT — kod taşınmadı, yöntem Kotlin'de yeniden yazıldı):
 * gösterilen alıntı kaynak metinde (sayfa ya da paragraf, veritabanından) **birebir** mi, yalnız harf farkıyla mı
 * (hareke, elif, ة/ه, Türkçe şapka), **yaklaşık** mı, yoksa doğrulanamıyor mu. Ayrıca alıntının hemen önünde ya da
 * ardında olumsuzluk, şart ya da istisna sözü varsa uyarır: "لا يجوز ذلك" içinden "يجوز ذلك" alıntılanırsa anlam
 * tersine döner.
 *
 * Saf mantık; model yok. Metin eşleşmesi kaynağın ne dediğini gösterir; yorum, bağlam ve hüküm ayrıca incelenir.
 */
object AlintiDenetimi {
    enum class Durum(val ad: String) {
        BIREBIR("Birebir"),
        NORMALIZE("Harf farkıyla aynı"),
        YAKLASIK("Yaklaşık"),
        DOGRULANAMADI("Doğrulanamadı"),
    }

    /** [benzerlik]: 0–1 (birebir 1); [uyari]: alıntının kesildiği yerde olumsuzluk/şart/istisna sözü (yoksa null). */
    data class Sonuc(val durum: Durum, val benzerlik: Double, val uyari: String?)

    /** Yaklaşık sayılmak için en az kelime benzerliği. */
    const val YAKLASIK_ESIK = 0.85

    fun denetle(alinti: String, kaynak: String): Sonuc {
        val a = alinti.trim()
        if (a.isEmpty() || kaynak.isBlank()) return Sonuc(Durum.DOGRULANAMADI, 0.0, null)
        val i = kaynak.indexOf(a)
        if (i >= 0) return Sonuc(Durum.BIREBIR, 1.0, kesikUyari(kaynak, i, i + a.length))
        val na = AramaNormu.normallestir(a).trim()
        val nk = AramaNormu.normallestir(kaynak)
        if (na.isNotEmpty() && (" $nk ").contains(" $na ")) return Sonuc(Durum.NORMALIZE, 1.0, kesikUyariNormalize(nk, na))
        val ak = na.split(' ').filter { it.isNotEmpty() }
        val kk = nk.split(' ').filter { it.isNotEmpty() }
        val (bas, oran) = enIyiPencere(ak, kk)
        return if (bas >= 0 && oran >= YAKLASIK_ESIK) {
            Sonuc(Durum.YAKLASIK, oran, kelimeUyarisi(kk.getOrNull(bas - 1), kk.getOrNull(bas - 2), kk.getOrNull(bas + ak.size)))
        } else {
            Sonuc(Durum.DOGRULANAMADI, oran, null)
        }
    }

    /**
     * Yalnız kesik uyarısı (Sor kartı): [alinti] [kaynak]'ın birebir parçasıysa önündeki ve ardındaki kelimeye bakar;
     * değilse normalize metinde arar. Bulamazsa null.
     */
    fun kesikUyarisi(alinti: String, kaynak: String?): String? {
        if (kaynak.isNullOrBlank()) return null
        val a = alinti.trim().trim('…').trim()
        if (a.isEmpty()) return null
        // Alıntı paragrafta birden çok geçebilir; kartın hangisi olduğu bilinmez: herhangi bir geçişte söz varsa uyarılır.
        var i = kaynak.indexOf(a)
        if (i >= 0) {
            while (i >= 0) {
                kesikUyari(kaynak, i, i + a.length)?.let { return it }
                i = kaynak.indexOf(a, i + 1)
            }
            return null
        }
        val na = AramaNormu.normallestir(a).trim()
        return if (na.isEmpty()) null else kesikUyariNormalize(AramaNormu.normallestir(kaynak), na)
    }

    /** Harf benzerliği: 1 − Levenshtein / uzun olanın uzunluğu (0–1). */
    fun harfBenzerligi(a: String, b: String): Double {
        if (a == b) return 1.0
        val n = maxOf(a.length, b.length)
        if (n == 0) return 1.0
        var onceki = IntArray(b.length + 1) { it }
        var simdi = IntArray(b.length + 1)
        for (i in 1..a.length) {
            simdi[0] = i
            for (j in 1..b.length) {
                val m = if (a[i - 1] == b[j - 1]) 0 else 1
                simdi[j] = minOf(onceki[j] + 1, simdi[j - 1] + 1, onceki[j - 1] + m)
            }
            val t = onceki; onceki = simdi; simdi = t
        }
        return 1.0 - onceki[b.length].toDouble() / n
    }

    /**
     * Kelime dizilerinin benzerliği: kelime düzeyinde hizalama (eksik ve fazla kelime 1, değişen kelime 1 − harf
     * benzerliği maliyet); 1 − maliyet / uzun dizinin kelime sayısı.
     */
    fun kelimeBenzerligi(a: List<String>, b: List<String>): Double {
        val n = maxOf(a.size, b.size)
        if (n == 0) return 1.0
        var onceki = DoubleArray(b.size + 1) { it.toDouble() }
        var simdi = DoubleArray(b.size + 1)
        for (i in 1..a.size) {
            simdi[0] = i.toDouble()
            for (j in 1..b.size) {
                val d = 1.0 - harfBenzerligi(a[i - 1], b[j - 1])
                simdi[j] = minOf(onceki[j] + 1, simdi[j - 1] + 1, onceki[j - 1] + d)
            }
            val t = onceki; onceki = simdi; simdi = t
        }
        return (1.0 - onceki[b.size] / n).coerceIn(0.0, 1.0)
    }

    /**
     * Kaynakta alıntıya en çok benzeyen kelime penceresi (alıntı boyunda ±2 kelime): (başlangıç kelimesi, benzerlik).
     * Önce ortak kelime sayısıyla aday pencereler seçilir (uzun metinde hepsini hizalamamak için).
     */
    fun enIyiPencere(alinti: List<String>, kaynak: List<String>): Pair<Int, Double> {
        if (alinti.isEmpty() || kaynak.isEmpty()) return -1 to 0.0
        val ak = alinti.toSet()
        val boy = alinti.size
        val adaylar = (0..maxOf(0, kaynak.size - boy)).map { s ->
            s to (s until minOf(kaynak.size, s + boy)).count { kaynak[it] in ak }
        }.sortedByDescending { it.second }.take(EN_COK_ADAY_PENCERE)
        var enIyi = -1 to 0.0
        for ((s, _) in adaylar) {
            for (u in maxOf(1, boy - 2)..(boy + 2)) {
                if (s + u > kaynak.size) break
                val o = kelimeBenzerligi(alinti, kaynak.subList(s, s + u))
                if (o > enIyi.second) enIyi = s to o
            }
        }
        return enIyi
    }
    private const val EN_COK_ADAY_PENCERE = 12

    // ───────────── Kesik uyarısı ─────────────

    /** Alıntının önünde (son iki kelime) aranan Arapça sözler: olumsuzluk, şart, istisna (normalize). */
    private val AR_ONCE = mapOf(
        "لا" to "olumsuzluk", "لم" to "olumsuzluk", "لن" to "olumsuzluk", "ليس" to "olumsuzluk", "ليست" to "olumsuzluk",
        "غير" to "olumsuzluk", "بغير" to "olumsuzluk", "بلا" to "olumsuzluk", "الا" to "istisna", "سوي" to "istisna",
        "اذا" to "şart", "لو" to "şart", "لولا" to "şart", "متي" to "şart",
    )
    /** Alıntının hemen ardında aranan sözler (istisna ve Türkçe olumsuzluk). */
    private val AR_SONRA = mapOf("الا" to "istisna", "سوي" to "istisna", "غير" to "istisna", "لكن" to "istidrak")
    private val TR_ONCE = mapOf("eger" to "şart", "sayet" to "şart", "ancak" to "kayıt", "meger" to "kayıt", "hic" to "olumsuzluk")
    private val TR_SONRA = mapOf(
        "degil" to "olumsuzluk", "degildir" to "olumsuzluk", "olmaz" to "olumsuzluk", "olmadikca" to "şart",
        "haric" to "istisna", "disinda" to "istisna", "mustesna" to "istisna", "ancak" to "kayıt",
    )

    private fun kesikUyari(kaynak: String, bas: Int, son: Int): String? {
        // Özgün kelimeler (uyarıda kitaptaki yazımıyla görünür); karşılaştırma normalize biçimle.
        fun kelimeler(t: String) = t.split(Regex("\\s+")).map { it.trim { c -> !c.isLetterOrDigit() && Character.getType(c) != Character.NON_SPACING_MARK.toInt() } }
            .filter { AramaNormu.normallestir(it).isNotBlank() }
        val once = kelimeler(kaynak.substring(maxOf(0, bas - 60), bas))
        val sonra = kelimeler(kaynak.substring(son, minOf(kaynak.length, son + 40)))
        // Alıntı kelimenin ortasında başlıyorsa önceki "kelime" yarımdır; yine de söz listesinde değilse sorun olmaz.
        return kelimeUyarisi(once.lastOrNull(), once.getOrNull(once.size - 2), sonra.firstOrNull())
    }

    private fun kesikUyariNormalize(nk: String, na: String): String? {
        val dolgu = " $nk "
        var i = dolgu.indexOf(" $na ")
        while (i >= 0) {
            val once = nk.substring(0, maxOf(0, i - 1)).split(' ').filter { it.isNotEmpty() }
            val sonra = nk.substring(minOf(nk.length, i + na.length)).split(' ').filter { it.isNotEmpty() }
            kelimeUyarisi(once.lastOrNull(), once.getOrNull(once.size - 2), sonra.firstOrNull())?.let { return it }
            i = dolgu.indexOf(" $na ", i + 1)
        }
        return null
    }

    private fun kelimeUyarisi(onceki: String?, ikiOnceki: String?, sonraki: String?): String? {
        fun bul(k: String?, ar: Map<String, String>, tr: Map<String, String>): Pair<String, String>? {
            if (k == null) return null
            val n = AramaNormu.normallestir(k).trim()
            // Bitişik و / ف atılarak da bakılır ("ولا" → "لا", "فلا" → "لا").
            val g = if (n.length >= 3 && n[0] in "وف") n.substring(1) else n
            return (ar[n] ?: ar[g])?.let { k to it } ?: tr[n]?.let { k to it }
        }
        bul(onceki, AR_ONCE, TR_ONCE)?.let { (k, tur) -> return "Alıntının hemen önünde «$k» ($tur) var; alıntı tek başına anlamı değiştirebilir." }
        bul(ikiOnceki, AR_ONCE.filterValues { it == "olumsuzluk" }, emptyMap())?.let { (k, tur) ->
            return "Alıntının iki kelime önünde «$k» ($tur) var; paragrafı birlikte oku."
        }
        bul(sonraki, AR_SONRA, TR_SONRA)?.let { (k, tur) -> return "Alıntının hemen ardında «$k» ($tur) var; alıntı tek başına anlamı değiştirebilir." }
        return null
    }
}
