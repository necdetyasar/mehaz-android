package tr.mehaz.app.core.database.anlam

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * "Yeterince yakın mı?" (3.2.0, K82). Anlam araması her zaman en yakın yerleri verir; sorunun konusu kitaplarda yoksa
 * onlar da alakasızdır. Sınır modele göre değişir ve kodda yazmaz: konu dışı örnek sorular ([sonda]) kullanıcının kendi
 * dizininde aranır, onların bile ulaşabildiği yakınlık sınır olur. Sorunun kelimesi yerde geçiyorsa gevşek, geçmiyorsa
 * sıkı sınır; bir iki kelimelik yazının sınırı ayrıdır.
 */
object Ilgililik {
    /** Sorunun aranışı: yalnız Türkçesi, yalnız Arapçası ya da ikisinin toplamı. */
    enum class Bicim { TR, AR, IKISI }

    /** Uzaklık sınırları (küçük = yakın): bu kadar ya da daha yakın yer gösterilir. */
    data class Sinir(val sikiKisa: Double, val sikiUzun: Double, val gevsek: Double)

    /** [uzakliklar]: her sondanın en yakın yere uzaklığı; [kisa]: o sonda bir iki kelime mi. Ölçülemezse null. */
    fun sinir(uzakliklar: List<Double>, kisa: List<Boolean>): Sinir? {
        require(uzakliklar.size == kisa.size)
        val (k, u) = uzakliklar.zip(kisa).partition { it.second }
        // En yakın sonda atlanır: konusu rastlantıyla kitaplarda geçiyor olabilir.
        fun ikinci(l: List<Pair<Double, Boolean>>) = l.map { it.first }.sorted().getOrNull(1)
        val hepsi = uzakliklar.sorted()
        return Sinir(ikinci(k) ?: return null, ikinci(u) ?: return null, hepsi[(hepsi.size * 6 / 10).coerceAtMost(hepsi.size - 1)])
    }

    fun kisaMi(soru: String): Boolean = AramaNormu.normallestir(soru).split(' ').count { it.isNotEmpty() } <= 2

    fun uygun(uzaklik: Double, kelimeGeciyor: Boolean, kisa: Boolean, s: Sinir): Boolean =
        uzaklik <= (if (kisa) s.sikiKisa else s.sikiUzun) || (kelimeGeciyor && uzaklik <= s.gevsek)

    /** Sorunun anlam taşıyan kelimeleri (soru ve bağ kelimeleri atılır). */
    fun kelimeler(metin: String): List<String> = ayir(metin).filter { it !in DURAK }.map(::yalin).filter { it.length >= 3 }.distinct()

    /** Kelimelerden biri, ek almış hâliyle de olsa, [metin]'de geçiyor mu. */
    fun geciyor(kelimeler: List<String>, metin: String): Boolean {
        if (kelimeler.isEmpty()) return false
        val m = ayir(metin).mapTo(HashSet(), ::yalin)
        return kelimeler.any { k -> m.any { ayniKok(k, it) } }
    }

    private fun ayniKok(k: String, m: String): Boolean {
        if (k == m) return true
        if (k.length <= 3) return false
        val ortak = k.commonPrefixWith(m).length
        return ortak >= (if (arapca(k)) 3 else 4) && ortak * 10 >= k.length * 7
    }

    private fun ayir(metin: String) = AramaNormu.normallestir(metin).split(' ').filter { it.isNotEmpty() }

    /** Arapça kelimenin başındaki "ال" ve ona bitişen harf atılır. */
    internal fun yalin(k: String): String = if (!arapca(k)) k else ON_EK.replace(k, "").ifEmpty { k }

    internal fun arapca(k: String) = Character.UnicodeScript.of(k[0].code) == Character.UnicodeScript.ARABIC

    internal fun durak(k: String) = k in DURAK

    private val ON_EK = Regex("^(وال|فال|بال|كال|ولل|لل|ال)")

    private val DURAK: Set<String> = (
        "nedir ne neler nelerdir nasıl nasıldır kaç kaçtır hangi hangisi hangileri neden niçin niye kim kimdir kime kimlere midir mıdır mudur müdür mi mı mu mü " +
            "var yok için ile olan olur olmalı ise gibi bir bu şu ve veya demek denir hakkında " +
            "ما ماذا هو هي هل كم كيف متى أين لماذا من على في عن إلى الذي التي أي"
        ).split(' ').flatMapTo(HashSet()) { AramaNormu.normallestir(it).split(' ') }
}
