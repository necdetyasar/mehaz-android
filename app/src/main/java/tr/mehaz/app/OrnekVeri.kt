package tr.mehaz.app

/*
 * Görev 1.3 tasarım onayı için UYDURMA veri. Eser adları, müellifler ve pasajlar gerçek değildir.
 * Arayüzde her zaman "Örnek" etiketiyle gösterilir; gerçek veritabanı Görev 2.2'de gelir.
 */

data class OrnekEser(
    val id: String,
    val title: String,
    val author: String,
    val volumes: Int,
    val branchId: String,
    val arabicTitle: Boolean = false,
    /** Kütüphaneye eklenme sırası (sıralama için). */
    val added: Int,
)

data class OrnekDevam(val eserId: String, val volume: Int, val page: Int, val percent: Int)

data class OrnekPasaj(val text: String, val match: String, val volume: Int?, val page: Int) {
    val matchStart: Int get() = text.indexOf(match)
}

data class OrnekSonuc(val eserId: String, val totalMatches: Int, val passages: List<OrnekPasaj>)

data class OrnekNot(val eserId: String, val page: Int, val text: String, val date: String)

object OrnekVeri {
    val eserler = listOf(
        OrnekEser("e01", "Tefsir Dersleri", "Mehmed Sâlih Kâtib", 4, "cat-02", added = 3),
        OrnekEser("e02", "Âyetler Üzerine Notlar", "Ali Rıza Hoca", 1, "cat-02", added = 8),
        OrnekEser("e03", "رسالة في المثال", "Abdullah Nâsıh", 1, "cat-02", arabicTitle = true, added = 11),
        OrnekEser("e04", "Hadis Metinleri Seçkisi", "Hasan Fehmi", 2, "cat-03", added = 1),
        OrnekEser("e05", "Kırk Hadis Şerhi Denemesi", "Ömer Ziyâ", 1, "cat-03", added = 6),
        OrnekEser("e06", "Râvîler ve Rivayetler", "Yusuf Kemal", 3, "cat-03", added = 9),
        OrnekEser("e07", "Fıkıh Meseleleri", "Ahmed Nûri", 6, "cat-05", added = 2),
        OrnekEser("e08", "İbadetler Bahsi", "Mustafa Hilmi", 1, "cat-05", added = 7),
        OrnekEser("e09", "Muâmelât Notları", "Halil İbrahim Efendi", 2, "cat-05", added = 12),
        OrnekEser("e10", "Siyer Sohbetleri", "Ali Rıza Hoca", 2, "cat-08", added = 4),
        OrnekEser("e11", "Ahlak Risâlesi", "Abdullah Nâsıh", 1, "cat-10", added = 5),
        OrnekEser("e12", "Kalbin Hâlleri Üzerine", "Ömer Ziyâ", 1, "cat-10", added = 10),
    )

    val devam = OrnekDevam(eserId = "e07", volume = 1, page = 213, percent = 62)

    fun eser(id: String): OrnekEser = eserler.first { it.id == id }

    /** Kütüphane rafları: eserlerin geçtiği dallar, taksonomi sırasıyla. */
    fun raflar(eserler: List<OrnekEser>): List<Pair<IlimDali, List<OrnekEser>>> =
        IlimDallari.all.mapNotNull { dal ->
            eserler.filter { it.branchId == dal.id }.takeIf { it.isNotEmpty() }?.let { dal to it }
        }

    /** Arama sorgusu ne olursa olsun aynı örnek sonuçlar; eşleşme kelimesi sabittir. */
    val sonuclar = listOf(
        OrnekSonuc(
            "e01", 14,
            listOf(
                OrnekPasaj("Müfessir bu âyeti açıklarken ilim ehlinin görüşlerini sırasıyla nakleder ve kendi tercihini sona bırakır.", "ilim", 1, 42),
                OrnekPasaj("Kelimenin sözlük anlamı verildikten sonra ilim ıstılahındaki karşılığına geçilir.", "ilim", 2, 118),
                OrnekPasaj("Bu bahiste zikredilen rivayetler, ilim talebesinin dikkat etmesi gereken farkları gösterir.", "ilim", 3, 7),
            ),
        ),
        OrnekSonuc(
            "e07", 9,
            listOf(
                OrnekPasaj("Mesele, ilim ehli arasında ihtilaflıdır; her görüşün delili ayrı ayrı zikredilmiştir.", "ilim", 1, 213),
                OrnekPasaj("Müellif, bu hükmün ilim meclislerinde nasıl tartışıldığını kısaca anlatır.", "ilim", 4, 56),
            ),
        ),
        OrnekSonuc(
            "e11", 3,
            listOf(
                OrnekPasaj("Edep, ilim ile amelin birleştiği yerde kendini gösterir.", "ilim", null, 12),
            ),
        ),
    )

    val notlar = listOf(
        OrnekNot("e07", 213, "Bu meselede iki görüş var; delilleri karşılaştır.", "9 Ara 2026"),
        OrnekNot("e01", 42, "Âyetin nüzul sebebiyle ilgili rivayete bak.", "7 Ara 2026"),
        OrnekNot("e11", 12, "Edep tarifi güzel; derste kullan.", "2 Ara 2026"),
    )
}

/** Kütüphane sıralama seçenekleri. */
enum class KutuphaneSirasi(val label: String) {
    EKLENME("Eklenme sırası"),
    AD("Ada göre"),
    MUELLIF("Müellife göre"),
}

object KutuphaneListesi {
    private val tr = java.util.Locale.forLanguageTag("tr")
    private val collator = java.text.Collator.getInstance(tr).apply { strength = java.text.Collator.PRIMARY }

    /** Türkçe büyük/küçük harf duyarsız; eser adında veya müellifte geçenler. */
    fun ara(eserler: List<OrnekEser>, sorgu: String): List<OrnekEser> {
        val q = sorgu.trim().lowercase(tr)
        if (q.isEmpty()) return eserler
        return eserler.filter { q in it.title.lowercase(tr) || q in it.author.lowercase(tr) }
    }

    fun dalaGore(eserler: List<OrnekEser>, dallar: Set<String>): List<OrnekEser> =
        if (dallar.isEmpty()) eserler else eserler.filter { it.branchId in dallar }

    fun sirala(eserler: List<OrnekEser>, sira: KutuphaneSirasi): List<OrnekEser> = when (sira) {
        KutuphaneSirasi.EKLENME -> eserler.sortedBy { it.added }
        KutuphaneSirasi.AD -> eserler.sortedWith(compareBy(collator) { it.title })
        KutuphaneSirasi.MUELLIF -> eserler.sortedWith(compareBy(collator) { it.author })
    }
}
