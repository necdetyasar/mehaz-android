package tr.mehaz.app

import tr.mehaz.app.core.database.kitap.Defter

/** Defterim bölümleri (URUN.md Adlandırma). Araştırmalar v2.0'da eklenir. */
enum class DefterBolumu(val label: String) { NOTLAR("Notlar"), VURGULAR("Vurgular"), YER_IMLERI("Yer İmleri"), PASAJLAR("Pasajlar") }

enum class DefterSirasi(val label: String) { ESERE_GORE("Esere göre"), EN_YENI("En yeni") }

/** Defterim'de arama, sıralama ve eser başlıkları (gerçek kayıtlar). */
object DefterListesi {
    private val tr = java.util.Locale.forLanguageTag("tr")

    /** Kitap kütüphaneden kaldırıldıysa gösterilen ad. */
    const val KITAP_YOK = "Kütüphanede olmayan kitap"

    fun kitapAdi(k: Defter.Kayit): String = k.kitapAdi?.takeIf { it.isNotBlank() } ?: KITAP_YOK

    /** Arama: alıntı, not, bölüm adı ve kitap adında; Türkçe büyük/küçük harf duyarsız. */
    fun ara(kayitlar: List<Defter.Kayit>, sorgu: String): List<Defter.Kayit> {
        val q = sorgu.trim().lowercase(tr)
        if (q.isEmpty()) return kayitlar
        return kayitlar.filter { k ->
            listOf(k.alinti, k.not, k.bolum.orEmpty(), kitapAdi(k), k.muellif.orEmpty()).any { q in it.lowercase(tr) }
        }
    }

    /** En yeni önce. */
    fun enYeni(kayitlar: List<Defter.Kayit>): List<Defter.Kayit> = kayitlar.sortedWith(compareByDescending<Defter.Kayit> { it.zaman }.thenBy { it.id })

    /**
     * Esere göre: her kitap bir grup; gruplar en son kayda göre, grup içi sayfa sırasına göre.
     */
    fun esereGore(kayitlar: List<Defter.Kayit>): List<Pair<String, List<Defter.Kayit>>> =
        kayitlar.groupBy { it.kitapId }
            .map { (id, l) -> id to l.sortedWith(compareBy<Defter.Kayit> { it.sayfa }.thenBy { it.zaman }) }
            .sortedByDescending { (_, l) -> l.maxOf { it.zaman } }

    /**
     * Araştır pasajının Defterim'e kaydedilen biçimi (Görev 4.1): kesikse başında/sonunda "… "; boyalı yerler
     * bu metne göre kaydırılır. Ekranda görünen kesitle aynıdır.
     */
    fun pasajAlintisi(p: tr.mehaz.app.core.database.arama.Pasaj): Pair<String, List<IntRange>> {
        val on = if (p.basKesik) "… " else ""
        val metin = on + p.metin + if (p.sonKesik) " …" else ""
        return metin to p.vurgular.map { (it.first + on.length)..(it.last + on.length) }
    }

    /** Bu kesit Defterim'de kayıtlıysa kaydın kimliği. */
    fun kayitliPasaj(pasajlar: List<Defter.Kayit>, kitapId: String, sayfa: Int, alinti: String): String? =
        pasajlar.firstOrNull { it.kitapId == kitapId && it.sayfa == sayfa && it.alinti == alinti }?.id

    /** Kartın altındaki konum ve tarih: "s. 12 · 3 Ara 2026". */
    fun altSatir(k: Defter.Kayit, eserAdiyla: Boolean, zamanDilimi: java.util.TimeZone = java.util.TimeZone.getDefault()): String {
        val f = java.text.SimpleDateFormat("d MMM yyyy", tr).apply { timeZone = zamanDilimi }
        return listOfNotNull(if (eserAdiyla) kitapAdi(k) else null, "s. ${k.sayfa}", f.format(java.util.Date(k.zaman)))
            .joinToString(" · ")
    }
}
