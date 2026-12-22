package tr.mehaz.app.core.database.anlam

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizArama

/**
 * Sor'un kapısı (3.2.1, K83): sorunun kelimeleri kitaplarda geçiyor mu? Kararı model değil kod, kitapların kelime
 * dizininden verir; geçmiyorsa anlam aramasının "en yakın" yerleri hiç gösterilmez. Kelimeler ekleriyle tanınır
 * ("oruç" = "orucun"); Arapçası için sorunun çevirisine bakılır, sözlük kullanılmaz.
 */
class KelimeKapisi(private val vt: Veritabani) {
    /** [kisa]: en çok iki anlamlı kelime; o zaman her sonuçta kelime aranır. [eksik]: kitaplarda geçmeyen Türkçe kelimeler. */
    data class Karar(val gecti: Boolean, val kisa: Boolean, val kelimeler: List<String>, val eksik: List<String>)

    /**
     * Kısa yazıda kelimelerin hepsi, uzun soruda en az yarısı (çeviride yarıdan çoğu) geçmeli; soru ya da
     * [arapca] çevirisi, biri yeter.
     * Kelime dizini bitmemişse ya da soruda anlamlı kelime yoksa null: "bulunamadı" denemez.
     */
    fun bak(soru: String, arapca: String?, kitaplar: Collection<String>?): Karar? {
        val s = KelimeEsi.kelimeler(soru)
        if (s.isEmpty() || !dizinHazir(kitaplar)) return null
        val a = arapca?.let(KelimeEsi::kelimeler).orEmpty()
        val kisa = s.size <= 2
        val var1 = s.filter { gecer(it, kitaplar) }
        val var2 = a.filter { gecer(it, kitaplar) }
        val gecti = if (kisa) var1.size == s.size || (a.isNotEmpty() && var2.size == a.size) else var1.size * 2 >= s.size || var2.size * 2 > a.size
        return Karar(gecti, kisa, s + a, s - var1.toSet())
    }

    /** Kelime, ekli hâliyle de olsa, arşivde olmayan bir kitapta geçiyor mu. */
    fun gecer(kelime: String, kitaplar: Collection<String>?): Boolean {
        val (kapsam, degerler) = LafizArama.kapsam(kitaplar)
        return KelimeEsi.adaylar(kelime).any { a ->
            // Dizin alt dizi bulur; kelimenin kendisi bulunan sayfaların metninde denetlenir.
            val kosul = when (a.yer) {
                KelimeEsi.Yer.BASTA -> " AND (' ' || f.text) LIKE '% ${a.metin}%'"
                KelimeEsi.Yer.TAM -> " AND (' ' || f.text || ' ') LIKE '% ${a.metin} %'"
                KelimeEsi.Yer.ICTE -> ""
            }
            val sayfalar = vt.sorgu(
                "SELECT f.rowid FROM page_fts f JOIN page p ON p.id=f.rowid WHERE page_fts MATCH ?$kosul$kapsam LIMIT $EN_COK_SAYFA",
                "\"${a.metin}\"", *degerler.toTypedArray(),
            ) { it.long(0) }
            if (a.yer == KelimeEsi.Yer.TAM) return@any sayfalar.isNotEmpty()
            // Sınıra dayanan sık parça "var" sayılır: yanlışlıkla "bulunamadı" demektense aranır.
            sayfalar.size == EN_COK_SAYFA || sayfalar.any { id ->
                vt.tek("SELECT text FROM page_fts WHERE rowid=?", id) { it.metin(0) }.orEmpty()
                    .split(' ').any { a.metin in it && KelimeEsi.ayni(kelime, it) }
            }
        }
    }

    private fun dizinHazir(kitaplar: Collection<String>?): Boolean = vt.tek(
        """SELECT 1 FROM book b LEFT JOIN search_index s ON s.book_id=b.id
           WHERE NOT coalesce(s.done=1 AND s.text_revision=b.text_revision AND s.norm_version=?, 0)
             AND EXISTS(SELECT 1 FROM page p WHERE p.book_id=b.id AND p.searchable=1) AND b.archived_at IS NULL
             ${if (kitaplar == null) "" else "AND b.id IN (${kitaplar.joinToString(",") { "?" }})"} LIMIT 1""",
        AramaNormu.SURUM, *(kitaplar?.toTypedArray() ?: emptyArray()),
    ) { 1 } == null

    private companion object {
        const val EN_COK_SAYFA = 500
    }
}

/** İki yazılış aynı kelime mi (normalize metinde). Türkçede ekler, Arapçada bitişen harf ve zamirler tanınır. */
object KelimeEsi {
    internal enum class Yer { BASTA, TAM, ICTE }
    internal data class Aday(val metin: String, val yer: Yer)

    /** Sorunun anlam taşıyan kelimeleri; modelin çeviriye eklediği "معنى، مصطلح" gibi kelimeler de atılır. */
    fun kelimeler(metin: String): List<String> {
        val l = AramaNormu.normallestir(metin).split(' ')
            .filter { it.isNotEmpty() && !Ilgililik.durak(it) && Ilgililik.yalin(it).length >= 3 }.distinct()
        return l.filter { it !in CEVIRI_DOLGUSU && Ilgililik.yalin(it) !in CEVIRI_DOLGUSU }.ifEmpty { l }
    }

    fun ayni(k: String, m: String): Boolean = when {
        k == m -> true
        k.isEmpty() || m.isEmpty() || Ilgililik.arapca(k) != Ilgililik.arapca(m) -> false
        Ilgililik.arapca(k) -> govdeler(k).let { g -> govdeler(m).any { it in g } }
        else -> ekli(k, m) || (kokOlabilir(m, k) && ekli(m, k))
    }

    /** [metin]'de [kelimeler]'den birinin geçtiği yerler (özgün metinde, son dahil). */
    fun yerler(kelimeler: List<String>, metin: String): List<IntRange> = KELIME.findAll(metin).filter { m ->
        AramaNormu.normallestir(m.value).split(' ').any { n -> n.isNotEmpty() && kelimeler.any { ayni(it, n) } }
    }.map { it.range }.toList()

    /** Kelimeyi dizinde aramak için parçalar; hepsi [ayni]'nın kabul edeceği yazılışları kapsar. */
    internal fun adaylar(k: String): List<Aday> {
        if (Ilgililik.arapca(k)) return govdeler(k).sortedByDescending { it.length }.map { Aday(it, Yer.ICTE) }
        val l = arrayListOf(Aday(k, Yer.BASTA))
        yumusak(k)?.let { l += Aday(it, Yer.BASTA) }
        // Soruda ekli, kitapta yalın: "namazın" → "namaz"; "kitabı" → "kitap".
        for (n in k.length - 1 downTo 3) {
            val m = k.substring(0, n)
            for (x in listOfNotNull(m, SERT[m.last()]?.let { m.dropLast(1) + it })) if (kokOlabilir(x, k) && ekli(x, k)) l += Aday(x, Yer.TAM)
        }
        return l
    }

    /** [w], [t]'nin kendisi ya da ek almış hâli. */
    private fun ekli(t: String, w: String): Boolean {
        if (t.length < 3) return false
        if (w.startsWith(t)) return ek(w.substring(t.length))
        val y = yumusak(t) ?: return false
        return w.length > y.length && w.startsWith(y) && ek(w.substring(y.length))
    }

    private fun kokOlabilir(kok: String, k: String) = if (kok.length > 3) kok.length * 10 >= k.length * 6 else k.length - kok.length <= 2
    private fun ek(s: String) = s.length <= 12 && EKLER.matches(s)
    private fun yumusak(t: String): String? = if (t.length < 4) null else YUMUSAK[t.last()]?.let { t.dropLast(1) + it }

    /** Arapça kelimenin baştaki bitişik harfleri ve sondaki zamir/çoğul ekleri atılmış hâlleri. */
    private fun govdeler(w: String): Set<String> {
        val s = linkedSetOf(w)
        val x = Ilgililik.yalin(w)
        s += x
        if (x == w && w[0] in "وفبلك" && w.length >= 5) {
            s += w.substring(1)
            s += Ilgililik.yalin(w.substring(1))
        }
        for (y in s.toList()) SONEK.replace(y, "").let { if (it.length >= 3) s += it }
        return s.filterTo(LinkedHashSet()) { it.length >= 3 }
    }

    private val KELIME = Regex("[\\p{L}\\p{N}\\p{M}ـ'’‘]+")
    private val YUMUSAK = mapOf('p' to 'b', 't' to 'd', 'k' to 'g')
    private val SERT = mapOf('b' to 'p', 'd' to 't', 'g' to 'k')
    private val SONEK = Regex("(هما|كما|هم|هن|ها|كم|نا|ات|ون|ين|ان|ه|ي|ك|ا)$")

    /** Türkçe çekim ekleri, normalize yazılışla (ı=i, ü=u, ş=s); art arda gelebilir. */
    private val EKLER = Regex(
        ("lar ler i u a e in un im um si su yi yu ya ye na ne ni nu nin nun da de ta te dan den tan ten nda nde ndan nden la le yla yle " +
            "dir dur tir tur li lu lik luk lig lug siz suz ci cu ca ce ki miz muz imiz umuz niz nuz n m sin sun mak mek mag meg ma me may mey " +
            "di du ti tu mis mus yor iyor uyor ar er ir ur r an en yan yen acak ecek acag eceg ip up yip yup il ul us dik duk dig dug " +
            "tik tuk tig tug k g y sa se mali meli maz mez inca ince unca unce ken").split(' ').joinToString("|", "(?:", ")*"),
    )

    private val CEVIRI_DOLGUSU: Set<String> =
        "معنى تعريف مصطلح المصطلحات الاصطلاح الشرعي الإسلام الإسلامية اللغة العربية العربي الكلاسيكي الفصحى حكم".split(' ')
            .flatMapTo(HashSet()) { k -> AramaNormu.normallestir(k).let { listOf(it, Ilgililik.yalin(it)) } }
}

/** Aynı metnin başka kitaptaki kopyası (aynı eser birkaç biçimde ya da baskıda yüklü olabilir). */
object AyniMetin {
    private fun izler(metin: String): Set<String> =
        AramaNormu.normallestir(metin).split(' ').filter { it.isNotEmpty() }.zipWithNext { a, b -> "$a $b" }.toSet()

    /** Kısa olanın kelime ikililerinin çoğu ötekinde de var. */
    fun mi(a: String, b: String): Boolean = ayni(izler(a), izler(b))

    private fun ayni(a: Set<String>, b: Set<String>): Boolean {
        val (k, u) = if (a.size <= b.size) a to b else b to a
        return k.size >= EN_AZ && k.count { it in u } * 10 >= k.size * 6
    }

    /** Sıra korunur: her metnin ilki kalır, başka kitaplardaki kopyaları onun yanına yazılır. */
    fun birlestir(yerler: List<AnlamDizini.Yer>): List<Pair<AnlamDizini.Yer, List<AnlamDizini.Yer>>> {
        class Grup(val yer: AnlamDizini.Yer, val iz: Set<String>, val kopya: ArrayList<AnlamDizini.Yer> = ArrayList())
        val l = ArrayList<Grup>()
        for (y in yerler) {
            val iz = izler(y.metin)
            val g = l.firstOrNull { it.yer.dil == y.dil && it.yer.bulgu.kitap != y.bulgu.kitap && ayni(it.iz, iz) }
            if (g == null) l += Grup(y, iz) else if (g.kopya.none { it.bulgu.kitap == y.bulgu.kitap }) g.kopya += y
        }
        return l.map { it.yer to it.kopya }
    }

    private const val EN_AZ = 6
}
