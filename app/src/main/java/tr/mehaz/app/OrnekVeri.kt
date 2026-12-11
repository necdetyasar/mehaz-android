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
    /** Birincil alt dal (cat-NN-MM); ana dal ve kapak rengi buradan gelir. */
    val altDalId: String,
    val arabicTitle: Boolean = false,
    /** Kütüphaneye eklenme sırası (sıralama için). */
    val added: Int,
) {
    val branchId: String get() = altDalId.substring(0, 6)
}

data class OrnekDevam(val eserId: String, val volume: Int, val page: Int, val percent: Int)

data class OrnekPasaj(val text: String, val match: String, val volume: Int?, val page: Int) {
    val matchStart: Int get() = text.indexOf(match)
}

/** Tek arama bulgusu: bir eserden bir pasaj. */
data class OrnekBulgu(val eserId: String, val pasaj: OrnekPasaj)

/** Defterim kayıtları. [gun] sıralama içindir (yyyyMMdd), [tarih] gösterim içindir. */
data class OrnekNot(val eserId: String, val page: Int, val alinti: String, val text: String, val gun: Int, val tarih: String)
data class OrnekVurgu(val eserId: String, val page: Int, val text: String, val renk: VurguRengi, val gun: Int, val tarih: String)
data class OrnekYerImi(val eserId: String, val volume: Int?, val page: Int, val baslik: String, val gun: Int, val tarih: String)
data class OrnekKayitliPasaj(val eserId: String, val volume: Int?, val page: Int, val text: String, val gun: Int, val tarih: String)

enum class VurguRengi { ALTIN, YESIL }

object OrnekVeri {
    val eserler = listOf(
        OrnekEser("e01", "Tefsir Dersleri", "Mehmed Sâlih Kâtib", 4, "cat-02-02", added = 3),
        OrnekEser("e02", "Âyetler Üzerine Notlar", "Ali Rıza Hoca", 1, "cat-02-01", added = 8),
        OrnekEser("e03", "رسالة في المثال", "Abdullah Nâsıh", 1, "cat-02-05", arabicTitle = true, added = 11),
        OrnekEser("e04", "Hadis Metinleri Seçkisi", "Hasan Fehmi", 2, "cat-03-04", added = 1),
        OrnekEser("e05", "Kırk Hadis Şerhi Denemesi", "Ömer Ziyâ", 1, "cat-03-03", added = 6),
        OrnekEser("e06", "Râvîler ve Rivayetler", "Yusuf Kemal", 3, "cat-03-05", added = 9),
        OrnekEser("e07", "Fıkıh Meseleleri", "Ahmed Nûri", 6, "cat-04-01", added = 2),
        OrnekEser("e08", "İbadetler Bahsi", "Mustafa Hilmi", 1, "cat-04-07", added = 7),
        OrnekEser("e09", "Muâmelât Notları", "Halil İbrahim Efendi", 2, "cat-04-02", added = 12),
        OrnekEser("e10", "Siyer Sohbetleri", "Ali Rıza Hoca", 2, "cat-06-01", added = 4),
        OrnekEser("e11", "Ahlak Risâlesi", "Abdullah Nâsıh", 1, "cat-08-02", added = 5),
        OrnekEser("e12", "Kalbin Hâlleri Üzerine", "Ömer Ziyâ", 1, "cat-08-01", added = 10),
        OrnekEser("e13", "Kur’an Meali Denemesi", "Hüseyin Avni", 1, "cat-01-02", added = 13),
        OrnekEser("e14", "Kur’an İlimlerine Giriş", "Mehmed Sâlih Kâtib", 2, "cat-01-03", added = 14),
    )

    val devam = OrnekDevam(eserId = "e07", volume = 1, page = 213, percent = 62)

    fun eser(id: String): OrnekEser = eserler.first { it.id == id }

    /** Kütüphane rafları: eserlerin geçtiği ana dallar, taksonomi sırasıyla. */
    fun raflar(eserler: List<OrnekEser>): List<Pair<IlimDali, List<OrnekEser>>> =
        IlimDallari.all.mapNotNull { dal ->
            eserler.filter { it.branchId == dal.id }.takeIf { it.isNotEmpty() }?.let { dal to it }
        }

    private fun b(eserId: String, text: String, volume: Int?, page: Int) = OrnekBulgu(eserId, OrnekPasaj(text, "ilim", volume, page))

    /** Arama sorgusu ne olursa olsun aynı örnek bulgular; eşleşme kelimesi sabittir. */
    val bulgular = listOf(
        b("e13", "Kur’an, ilim ehlinin üzerinde düşünmesi için indirilmiş bir kitaptır.", null, 4),
        b("e13", "Meal, metnin yerine geçmez; ilim yolcusu için bir anahtardır.", null, 118),
        b("e14", "Nüzul sebepleri ilmi, âyetlerin anlaşılmasına ilim cihetinden katkı sağlar.", 1, 37),
        b("e01", "Müfessir bu âyeti açıklarken ilim ehlinin görüşlerini sırasıyla nakleder ve kendi tercihini sona bırakır.", 1, 42),
        b("e01", "Kelimenin sözlük anlamı verildikten sonra ilim ıstılahındaki karşılığına geçilir.", 2, 118),
        b("e01", "Bu bahiste zikredilen rivayetler, ilim talebesinin dikkat etmesi gereken farkları gösterir.", 3, 7),
        b("e01", "Âyetin siyakı, ilim meclislerinde ayrıca tartışılmıştır.", 4, 260),
        b("e02", "Sahabeden nakledilen tefsirler, ilim halkalarında ezberlenirdi.", null, 15),
        b("e05", "Hadisteki ilim kelimesi burada amelle birlikte zikredilmiştir.", null, 22),
        b("e05", "Şârih, ilim ve hilmin birbirini tamamladığını söyler.", null, 61),
        b("e07", "Mesele, ilim ehli arasında ihtilaflıdır; her görüşün delili ayrı ayrı zikredilmiştir.", 1, 213),
        b("e07", "Müellif, bu hükmün ilim meclislerinde nasıl tartışıldığını kısaca anlatır.", 4, 56),
        b("e07", "Fetva verecek kimsenin ilim ve takva şartlarını taşıması gerekir.", 5, 12),
        b("e07", "Bu fer’î mesele, ilim kitaplarında ‘tenbih’ başlığıyla geçer.", 6, 88),
        b("e09", "Alışverişte ilim, haram ile helali ayırt etmek içindir.", 1, 30),
        b("e09", "Müellif, ticaret ehlinin ilim öğrenmesini farz sayar.", 2, 144),
        b("e11", "Edep, ilim ile amelin birleştiği yerde kendini gösterir.", null, 12),
    )

    val notlar = listOf(
        OrnekNot("e07", 213, "Mesele, ilim ehli arasında ihtilaflıdır.", "Bu meselede iki görüş var; delilleri karşılaştır.", 20261209, "9 Ara 2026"),
        OrnekNot("e01", 42, "Müfessir bu âyeti açıklarken ilim ehlinin görüşlerini nakleder.", "Âyetin nüzul sebebiyle ilgili rivayete bak.", 20261207, "7 Ara 2026"),
        OrnekNot("e11", 12, "Edep, ilim ile amelin birleştiği yerde kendini gösterir.", "Edep tarifi güzel; derste kullan.", 20261202, "2 Ara 2026"),
        OrnekNot("e07", 56, "Bu hükmün ilim meclislerinde nasıl tartışıldığı.", "Hanefî ve Şâfiî görüşlerini tabloya dök.", 20261201, "1 Ara 2026"),
    )

    val vurgular = listOf(
        OrnekVurgu("e01", 118, "Kelimenin sözlük anlamı verildikten sonra ıstılahî karşılığına geçilir.", VurguRengi.ALTIN, 20261208, "8 Ara 2026"),
        OrnekVurgu("e11", 30, "Edep, ilim ile amelin birleştiği yerde kendini gösterir.", VurguRengi.YESIL, 20261203, "3 Ara 2026"),
    )

    val yerImleri = listOf(
        OrnekYerImi("e07", 1, 213, "Taharet bahsi", 20261209, "9 Ara 2026"),
        OrnekYerImi("e10", 1, 77, "Hicret", 20261205, "5 Ara 2026"),
    )

    val kayitliPasajlar = listOf(
        OrnekKayitliPasaj("e05", null, 22, "Hadisteki ilim kelimesi burada amelle birlikte zikredilmiştir.", 20261206, "6 Ara 2026"),
    )
}

/** Ara sonuç düzeni: ana dal → alt dal → en fazla [ILK] bulgu (ARAMA.md 5, K25). */
object SonucDuzeni {
    const val ILK = 3

    data class AltGrup(val altDal: AltDal, val bulgular: List<OrnekBulgu>) {
        val ilk: List<OrnekBulgu> get() = bulgular.take(ILK)
        val kalan: Int get() = (bulgular.size - ILK).coerceAtLeast(0)
    }

    data class AnaGrup(val dal: IlimDali, val altGruplar: List<AltGrup>) {
        val toplam: Int get() = altGruplar.sumOf { it.bulgular.size }
    }

    /**
     * Bulgular eserin birincil alt dalına göre gruplanır (aynı bulgu iki kez görünmez).
     * Sıra taksonomi sırasıdır; bulgusu olmayan dal gösterilmez. [secili] boşsa süzme yok.
     */
    fun grupla(bulgular: List<OrnekBulgu>, eser: (String) -> OrnekEser, secili: Set<String> = emptySet()): List<AnaGrup> {
        val altaGore = bulgular
            .filter { secili.isEmpty() || eser(it.eserId).altDalId in secili }
            .groupBy { eser(it.eserId).altDalId }
        return IlimDallari.all.mapNotNull { dal ->
            dal.children
                .mapNotNull { alt -> altaGore[alt.id]?.let { AltGrup(alt, it) } }
                .takeIf { it.isNotEmpty() }
                ?.let { AnaGrup(dal, it) }
        }
    }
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

    /** [altDallar]: seçili alt dal kimlikleri; boşsa süzme yok. */
    fun dalaGore(eserler: List<OrnekEser>, altDallar: Set<String>): List<OrnekEser> =
        if (altDallar.isEmpty()) eserler else eserler.filter { it.altDalId in altDallar }

    fun sirala(eserler: List<OrnekEser>, sira: KutuphaneSirasi): List<OrnekEser> = when (sira) {
        KutuphaneSirasi.EKLENME -> eserler.sortedBy { it.added }
        KutuphaneSirasi.AD -> eserler.sortedWith(compareBy(collator) { it.title })
        KutuphaneSirasi.MUELLIF -> eserler.sortedWith(compareBy(collator) { it.author })
    }
}
