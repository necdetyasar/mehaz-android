package tr.mehaz.app

import tr.mehaz.app.core.database.kitap.Defter

/** Defterim bölümleri (URUN.md Adlandırma). Araştırmalar v2.0'da eklenir. */
enum class DefterBolumu(val label: String) { NOTLAR("Notlar"), VURGULAR("Vurgular"), YER_IMLERI("Yer İmleri"), PASAJLAR("Pasajlar") }

enum class DefterSirasi(val label: String) { ESERE_GORE("Esere göre"), EN_YENI("En yeni") }

/** Defterim tarih süzgeci: hazır aralıklar ve elle seçilen aralık. */
enum class DefterTarihi(val label: String, val gun: Int?) {
    TUMU("Tüm zamanlar", null), BUGUN("Bugün", 1), HAFTA("Son 7 gün", 7), AY("Son 30 gün", 30), YIL("Son 1 yıl", 365), ARALIK("Aralık", null)
}

/**
 * Defterim süzgeci (Görev 4.4): eser, tarih aralığı, vurgu rengi, etiket ([etiketler]: anahtar; seçilenlerden biri yeter). Arama ve sıralamayla birlikte çalışır.
 * [bas] ve [son] yalnız [tarih] = ARALIK iken kullanılır (epoch ms, ikisi de dahil).
 * Renk yalnız vurgu ve notlarda anlamlıdır; yer imi ve pasaj bölümlerinde yok sayılır.
 */
data class DefterSuzgeci(
    val eserler: Set<String> = emptySet(),
    val tarih: DefterTarihi = DefterTarihi.TUMU,
    val bas: Long? = null,
    val son: Long? = null,
    val renkler: Set<Int> = emptySet(),
    val etiketler: Set<String> = emptySet(),
) {
    fun bos(renkVar: Boolean): Boolean = eserler.isEmpty() && etiketler.isEmpty() && tarih == DefterTarihi.TUMU && (!renkVar || renkler.isEmpty())

    /** [simdi] ve [zamanDilimi]: "Bugün" yerel günün başından itibaren sayılır. */
    fun uygula(
        kayitlar: List<Defter.Kayit>,
        renkVar: Boolean,
        simdi: Long = System.currentTimeMillis(),
        zamanDilimi: java.util.TimeZone = java.util.TimeZone.getDefault(),
    ): List<Defter.Kayit> {
        val aralik: LongRange? = when (tarih) {
            DefterTarihi.TUMU -> null
            DefterTarihi.ARALIK -> if (bas != null && son != null) bas..son else null
            else -> {
                val c = java.util.Calendar.getInstance(zamanDilimi).apply {
                    timeInMillis = simdi
                    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                    add(java.util.Calendar.DAY_OF_MONTH, -(tarih.gun!! - 1))
                }
                c.timeInMillis..Long.MAX_VALUE
            }
        }
        return kayitlar.filter { k ->
            (eserler.isEmpty() || k.kitapId in eserler) &&
                (aralik == null || k.zaman in aralik) &&
                (!renkVar || renkler.isEmpty() || k.renk in renkler) &&
                (etiketler.isEmpty() || k.etiketler.any { Defter.etiketAnahtari(it) in etiketler })
        }
    }
}

/** Defterim'de arama, sıralama ve eser başlıkları (gerçek kayıtlar). */
object DefterListesi {
    private val tr = java.util.Locale.forLanguageTag("tr")

    /** Kitap kütüphaneden kaldırıldıysa gösterilen ad. */
    const val KITAP_YOK = "Kütüphanede olmayan kitap"

    fun kitapAdi(k: Defter.Kayit): String = k.kitapAdi?.takeIf { it.isNotBlank() } ?: KITAP_YOK

    /** Kullanılan etiketler ve kayıt sayıları, ada göre; anahtar → (ad, sayı). */
    fun etiketler(kayitlar: List<Defter.Kayit>): List<Triple<String, String, Int>> =
        kayitlar.flatMap { it.etiketler }.groupBy { Defter.etiketAnahtari(it) }.map { (k, l) -> Triple(k, l.first(), l.size) }
            .sortedWith(compareBy(java.text.Collator.getInstance(tr)) { it.second })

    /** Arama: alıntı, not, etiket, bölüm adı ve kitap adında; Türkçe büyük/küçük harf duyarsız. */
    fun ara(kayitlar: List<Defter.Kayit>, sorgu: String): List<Defter.Kayit> {
        val q = sorgu.trim().removePrefix("#").lowercase(tr)
        if (q.isEmpty()) return kayitlar
        return kayitlar.filter { k ->
            (listOf(k.alinti, k.not, k.bolum.orEmpty(), kitapAdi(k), k.muellif.orEmpty()) + k.etiketler).any { q in it.lowercase(tr) }
        }
    }

    /**
     * Bütün bölümlerde arama (3.5.0, K92). Notlu vurgu yalnız Notlar'da çıkar, iki kez görünmez; boş bölüm dönmez.
     */
    fun heryerde(vurgular: List<Defter.Kayit>, yerImleri: List<Defter.Kayit>, pasajlar: List<Defter.Kayit>, sorgu: String): List<Pair<DefterBolumu, List<Defter.Kayit>>> {
        val (notlu, notsuz) = vurgular.partition { it.not.isNotBlank() }
        return listOf(DefterBolumu.NOTLAR to notlu, DefterBolumu.VURGULAR to notsuz, DefterBolumu.YER_IMLERI to yerImleri, DefterBolumu.PASAJLAR to pasajlar)
            .map { (b, l) -> b to ara(l, sorgu) }.filter { it.second.isNotEmpty() }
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
