package tr.mehaz.app.kutuphane

import tr.mehaz.app.IlimDallari
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.kitap.BelgeMetni

/**
 * Kullanıcının kendi kitap deposundaki bir dosya (4.3.0, K106): `Kitaplarim/<Dal>/<Alt dal>/<Ad> - <Müellif>.<tür>`. Klasör dalı,
 * dosya adı künyeyi verir; yeni klasör açılınca kendiliğinden görünür.
 */
data class DepoKitabi(val yol: String, val boyut: Long) {
    private val parcalar = yol.split('/')
    private val dosya = parcalar.last()
    val uzanti: String = dosya.substringAfterLast('.').lowercase(java.util.Locale.ROOT)
    private val kunye = dosya.substringBeforeLast('.').trim()
    val ad: String = kunye.substringBeforeLast(AYRAC).trim()
    val muellif: String? = if (AYRAC in kunye) kunye.substringAfterLast(AYRAC).trim().ifEmpty { null } else null
    /** Ana klasör; dosya doğrudan kökteyse boş. */
    val klasor: String = parcalar.getOrNull(1)?.takeIf { parcalar.size > 2 }.orEmpty()
    val altKlasor: String? = parcalar.getOrNull(2)?.takeIf { parcalar.size > 3 }
    private val ana = IlimDallari.all.firstOrNull { ayni(it.title, klasor) }
    /** Klasöre karşılık gelen ilim dalı; uygulamada böyle dal yoksa null. */
    val dal: String? = ana?.let { a -> a.children.firstOrNull { it.title == altKlasor || ayni(it.title, altKlasor.orEmpty()) }?.id ?: a.id }
    /** Dosya inmeden bilinen dil: "ku", "ar" ya da "tr". */
    val dil: String = if (ana?.id == KURTCE) "ku" else if (kunye.any(BelgeMetni::arapcaHarf)) "ar" else "tr"

    /** Arama: ad, müellif ve klasör adları. */
    fun uyar(sorgu: String): Boolean = AramaNormu.normallestir(sorgu).split(' ').all { it in aranan }
    private val aranan by lazy { AramaNormu.normallestir("$kunye $klasor ${altKlasor.orEmpty()}") }

    companion object {
        const val KOK = "Kitaplarim"
        private const val AYRAC = " - "
        private const val KURTCE = "cat-13"
        /** Eklenebilen türler; öteki dosyalar listede görünmez. */
        private val TURLER = setOf("pdf", "epub", "docx", "txt", "md", "html", "htm", "jsonl")

        private fun ayni(a: String, b: String) = a == b || AramaNormu.normallestir(a) == AramaNormu.normallestir(b)

        /** Depo listesinin bir sayfası: kitaplar ve (boş olanlar dahil) ana klasörler. */
        fun oku(json: String): Pair<List<DepoKitabi>, List<String>> {
            val l = (MiniJson.oku(json) as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
            val kitaplar = l.filter { it["type"] == "file" }.mapNotNull { m -> (m["path"] as? String)?.let { DepoKitabi(it, (m["size"] as? Number)?.toLong() ?: 0) } }
                .filter { it.yol.startsWith("$KOK/") && it.yol.split('/').none { p -> p.startsWith('.') } && it.uzanti in TURLER }
            val klasorler = l.filter { it["type"] == "directory" }.mapNotNull { it["path"] as? String }.filter { it.startsWith("$KOK/") && it.count { c -> c == '/' } == 1 }.map { it.substringAfter('/') }
            return kitaplar to klasorler.filterNot { it.startsWith('.') }
        }

        /** Klasörler uygulamadaki dal sırasıyla, ötekiler adına göre en sonda. */
        fun sirala(klasorler: Collection<String>): List<String> {
            val sira = IlimDallari.all.map { AramaNormu.normallestir(it.title) }
            return klasorler.distinct().sortedWith(compareBy<String> { k -> sira.indexOf(AramaNormu.normallestir(k)).let { if (it < 0) Int.MAX_VALUE else it } }.thenBy(java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr"))) { it })
        }
    }
}
