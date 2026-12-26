package tr.mehaz.app.core.database.arama

/** Kelimeyle ilgili ortak kurallar: yazının dili, soru kelimeleri, okuyucuda boyanacak ifadeler. */
object Kelimeler {
    fun arapca(k: String): Boolean = k.isNotEmpty() && Character.UnicodeScript.of(k[0].code) == Character.UnicodeScript.ARABIC

    /** Çoğunlukta olan yazı: "ar" ya da "tr"; harf yoksa null. */
    fun dil(metin: String): String? {
        var ar = 0
        var diger = 0
        for (c in metin) if (c.isLetter()) if (Character.UnicodeScript.of(c.code) == Character.UnicodeScript.ARABIC) ar++ else diger++
        return if (ar + diger < 2) null else if (ar > diger) "ar" else "tr"
    }

    /** Yapay zekâya giden kopya: kalın yazı imleri, hareke, Kur'an işaretleri ve tatvil silinir. Kitabın metni değişmez. */
    fun sade(metin: String): String = buildString(metin.length) {
        for (c in metin) if (c != '\u0001' && c != '\u0002' && !(c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED' || c == '\u0640')) append(c)
    }

    /** Aranacak kökler: "nedir, bir, في" gibi yer tutan kelimeler atılır. */
    fun kokler(metin: String): List<String> =
        AramaNormu.normallestir(metin).split(' ').filter { it.length >= 2 && it !in DURAK }.map(KabaKok::kok).distinct()

    /**
     * Okuyucuda yeri boyamak için normalize ifadeler: her biri en çok [adim] kelime. Uzun tek ifade yerine kısa parçalar, araya dipnot ya
     * da satır girince de yerin bulunmasını sağlar.
     */
    fun boyama(metin: String, adim: Int = 5): List<String> =
        AramaNormu.normallestir(metin).split(' ').filter { it.isNotEmpty() }.chunked(adim)
            .filter { it.size > 1 }.map { it.joinToString(" ") }.filter { it.length <= 200 }.take(20)

    private val DURAK: Set<String> = (
        "nedir ne neler nelerdir nasıl nasıldır kaç kaçtır hangi hangisi hangileri neden niçin niye kim kimdir kime kimlere midir mıdır mudur müdür mi mı mu mü " +
            "var yok için ile olan olur olmaz olmalı ise gibi bir bu şu ve veya de da ki eğer demek denir hakkında " +
            "ما ماذا هو هي هل كم كيف متى أين لماذا من على في عن إلى الذي التي أي أن إن او لا إذا كل قد ثم باب كتاب حكم"
        ).split(' ').flatMapTo(HashSet()) { AramaNormu.normallestir(it).split(' ') }
}

/**
 * Kelimenin kaba kökü (3.7.0, K94): dizinde ve soruda aynı kural uygulanır. Arapçada baştaki bitişik harf ve sondaki zamir ya da
 * çoğul eki atılır, Türkçede ilk beş harf kalır. Sözlük yoktur; kök yalnız aday bulur.
 */
object KabaKok {
    fun kok(k: String): String {
        if (!Kelimeler.arapca(k)) return k.take(5)
        // Önce "ال" ve bitişiği, sonra tek harf: "الوضوء", "والوضوء" ve "وضوء" aynı köke iner.
        fun at(w: String, ekler: List<String>) = ekler.firstOrNull { w.startsWith(it) && w.length - it.length >= 3 }?.let { w.substring(it.length) } ?: w
        val y = at(at(k, ON), TEK)
        return SON.firstOrNull { y.endsWith(it) && y.length - it.length >= 3 }?.let { y.dropLast(it.length) } ?: y
    }

    fun metin(ham: String): String = AramaNormu.normallestir(ham).split(' ').filter { it.isNotEmpty() }.joinToString(" ", transform = ::kok)

    private val ON = "وال بال كال فال لل ال".split(' ')
    private val TEK = "و ف ب ل ك".split(' ')
    private val SON = "هما كما ات ون ين ان ها هم كم نا يه ه ي ا ك".split(' ')
}

/**
 * Yapay zekânın gösterdiği parça sayfada gerçekten geçiyor mu (K101). Noktalama, hareke ve harf büyüklüğü sayılmaz; kelimeler
 * aynı sırada olmalıdır. Yalnız Arapça baştaki bağ harfi, uzun kelimede tek harf (OCR hatası) ve bir yerde atlanmış kısa bölüm
 * hoş görülür; atlanan yerde olumsuzluk ya da istisna varsa parça geçmemiş sayılır.
 * Ekranda her zaman kitabın kendi yazısı gösterilir.
 */
object Alinti {
    /** Parçanın [sayfa]'daki yeri; geçmiyorsa null. "..." ile kısaltılmış parçanın her bölümü ayrı aranır, en uzununun yeri döner. */
    fun yer(sayfa: AramaNormu.Esli, parca: String): IntRange? {
        val l = parca.split(KISALTMA).map(AramaNormu::normallestir).filter { it.isNotEmpty() }
        if (l.sumOf { it.length } < EN_AZ_HARF) return null
        val r = l.map { p -> bul(sayfa.metin, p)?.let { it until it + p.length } ?: yakin(sayfa.metin, p) ?: return null }.maxBy { it.last - it.first }
        return sayfa.bas[r.first] until sayfa.son[r.last]
    }

    /** Kelime kelime karşılaştırır; en az [EN_AZ_KELIME] kelimede, her beş kelimeden en çok biri [benzer] olabilir. */
    private fun yakin(m: String, p: String): IntRange? {
        val k = p.split(' ')
        if (k.size < EN_AZ_KELIME) return null
        val s = ArrayList<IntRange>()
        var a = 0
        while (a < m.length) {
            val z = m.indexOf(' ', a).let { if (it < 0) m.length else it }
            if (z > a) s += a until z
            a = z + 1
        }
        val w = s.map { m.substring(it) }
        /** k[j..], sayfada w[i]'den başlıyor mu; bittiği kelime ya da -1. */
        fun son(i: Int, j: Int, fark: Int, atla: Boolean): Int {
            var a = i
            var b = j
            var f = fark
            while (b < k.size) {
                val esit = a < w.size && w[a] == k[b]
                if (!esit && a < w.size && f < maxOf(1, k.size / 5) && benzer(w[a], k[b])) f++
                else if (!esit) {
                    if (!atla || b < 2 || k.size - b < 2) return -1
                    for (n in 1..EN_COK_ATLANAN) {
                        if (a + n > w.size || olumsuz(w[a + n - 1])) return -1
                        son(a + n, b, f, false).let { if (it >= 0) return it }
                    }
                    return -1
                }
                a++
                b++
            }
            return a - 1
        }
        for (i in 0..s.size - k.size) son(i, 0, 0, k.size >= EN_AZ_ATLAMALI).let { if (it >= 0) return s[i].first..s[it].last }
        return null
    }

    private fun olumsuz(w: String) = w in OLUMSUZ || w.endsWith("maz") || w.endsWith("mez") || "madik" in w || "medik" in w

    private fun benzer(a: String, b: String): Boolean {
        val (kisa, uzun) = if (a.length <= b.length) a to b else b to a
        if (uzun.length == kisa.length + 1 && uzun[0] in "وفكبل" && uzun.endsWith(kisa)) return true
        // "ın" ile "m", taranmış ve metinli PDF'lerde birbirine karışır: kılınan / kılman.
        if (kisa.length >= EN_AZ_UZUN && a.replace("in", "m") == b.replace("in", "m")) return true
        if (kisa.length < EN_AZ_UZUN || uzun.length - kisa.length > 1) return false
        val bas = kisa.commonPrefixWith(uzun).length
        val son = if (kisa.length == uzun.length) bas + 1 else bas
        return kisa.regionMatches(son, uzun, bas + 1, kisa.length - son)
    }

    /** Kelime sınırında başlayan ve biten ilk geçiş. */
    private fun bul(m: String, p: String): Int? {
        var i = m.indexOf(p)
        while (i >= 0) {
            val z = i + p.length
            if ((i == 0 || m[i - 1] == ' ') && (z == m.length || m[z] == ' ')) return i
            i = m.indexOf(p, i + 1)
        }
        return null
    }

    private val KISALTMA = Regex("\\.{2,}|…|\\[\\.*]")
    private const val EN_AZ_HARF = 8
    private val OLUMSUZ = "degil degildir yok yoktur haric mustesna ancak لا ولا فلا لم ولم فلم لن ولن ليس وليس ليست غير الا ما بلا دون".split(' ').toSet()
    private const val EN_AZ_KELIME = 4
    private const val EN_AZ_ATLAMALI = 6
    private const val EN_COK_ATLANAN = 6
    private const val EN_AZ_UZUN = 6
}
