package tr.mehaz.app

import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.designsystem.MehazTokens

/** Kütüphane sıralama seçenekleri. */
enum class KutuphaneSirasi(val label: String) {
    EKLENME("Eklenme sırası"),
    AD("Ada göre"),
    MUELLIF("Müellife göre"),
}

/** Kütüphane rafı: bir ana ilim dalı veya "dalı belirlenmemiş" kitaplar ([dal] null). */
data class Raf(val dal: IlimDali?, val kitaplar: List<KitapKaydi>) {
    val baslik: String get() = dal?.title ?: KutuphaneListesi.DALSIZ
    /** "Tümünü gör" için kimlik; dalsız raf için [KutuphaneListesi.DALSIZ_ID]. */
    val id: String get() = dal?.id ?: KutuphaneListesi.DALSIZ_ID
}

/** Rafta tek kapakla görünen eser (K97): bir kitap ya da aynı eserin ciltleri, cilt sırasıyla. */
class Eser(val anahtar: String, val ciltler: List<KitapKaydi>) {
    val ilk: KitapKaydi get() = ciltler.first()
    val tek: Boolean get() = ciltler.size == 1
    /** Son okunan cilt. */
    val okunan: KitapKaydi? get() = ciltler.filter { it.konumZamani != null }.maxByOrNull { it.konumZamani!! }
}

/** Kütüphane rafları, arama, süzme ve sıralama (gerçek kitaplar, Görev 2.3). */
object KutuphaneListesi {
    const val DALSIZ = "Dalı belirlenmemiş"
    const val DALSIZ_ID = "dalsiz"

    private val tr = java.util.Locale.forLanguageTag("tr")
    private val collator = java.text.Collator.getInstance(tr).apply { strength = java.text.Collator.PRIMARY }

    /** Kitabın ana dalı (cat-NN); dalı yoksa veya bilinmiyorsa null. */
    fun anaDal(k: KitapKaydi): IlimDali? = k.dal?.let { d -> IlimDallari.all.firstOrNull { it.id == d.take(6) } }

    /** Kitabın alt dalı; yalnız ana dal seçilmişse null. */
    fun altDal(k: KitapKaydi): AltDal? = k.dal?.takeIf { it.length > 6 }?.let { d -> anaDal(k)?.children?.firstOrNull { it.id == d } }

    /** Kapak rengi: ana dalın rengi; dalı belirlenmemiş kitap "Diğer" dalının nötr rengini taşır. */
    fun kapakRengi(k: KitapKaydi): Long = MehazTokens.Cover.categoryColors.getValue(anaDal(k)?.id ?: "cat-12")

    /**
     * Okuyucunun kitap kapağı (K28) yalnız renk tonu (HSL hue, 0–359) alır; ilim dalı seçiliyse dalın
     * kapak renginin tonu verilir. Dal yoksa null: içe aktarılan dosyadaki ton kalır.
     */
    fun okuyucuTonu(dal: String?): Int? {
        val ana = dal?.take(6) ?: return null
        val renk = MehazTokens.Cover.categoryColors[ana] ?: return null
        val r = ((renk shr 16) and 0xFF) / 255.0
        val g = ((renk shr 8) and 0xFF) / 255.0
        val b = (renk and 0xFF) / 255.0
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        if (d == 0.0) return 0
        val h = when (max) {
            r -> 60 * (((g - b) / d) % 6)
            g -> 60 * ((b - r) / d + 2)
            else -> 60 * ((r - g) / d + 4)
        }
        return ((Math.round(h).toInt() % 360) + 360) % 360
    }

    /** "Fıkıh · Şâfiî" veya "Fıkıh" veya "Dalı belirlenmemiş". */
    fun dalAdi(k: KitapKaydi): String {
        val ana = anaDal(k) ?: return DALSIZ
        return listOfNotNull(ana.title, altDal(k)?.title).joinToString(" · ")
    }

    fun arapcaMi(s: String): Boolean = s.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' || it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFC' }

    /** Türkçe büyük/küçük harf duyarsız; eser adında (Arapça ad dahil) veya müellifte geçenler. */
    fun ara(kitaplar: List<KitapKaydi>, sorgu: String): List<KitapKaydi> {
        val q = sorgu.trim().lowercase(tr)
        if (q.isEmpty()) return kitaplar
        return kitaplar.filter {
            q in it.baslik.lowercase(tr) || q in (it.muellif ?: "").lowercase(tr) || q in (it.arapcaBaslik ?: "").lowercase(tr)
        }
    }

    /**
     * [altDallar]: seçili alt dal kimlikleri; boşsa süzme yok. Yalnız ana dalı seçilmiş kitap, o dalın
     * bütün alt dalları seçiliyse görünür. Dalı belirlenmemiş kitap süzme varken görünmez.
     */
    fun dalaGore(kitaplar: List<KitapKaydi>, altDallar: Set<String>): List<KitapKaydi> {
        if (altDallar.isEmpty()) return kitaplar
        return kitaplar.filter { k ->
            val d = k.dal ?: return@filter false
            if (d in altDallar) return@filter true
            val ana = anaDal(k)
            d.length == 6 && ana != null && IlimDallari.secim(ana, altDallar) == IlimDallari.Secim.TAMAMI
        }
    }

    fun sirala(kitaplar: List<KitapKaydi>, sira: KutuphaneSirasi): List<KitapKaydi> = when (sira) {
        KutuphaneSirasi.EKLENME -> kitaplar.sortedBy { it.eklenme }
        KutuphaneSirasi.AD -> kitaplar.sortedWith(compareBy(collator) { it.baslik })
        KutuphaneSirasi.MUELLIF -> kitaplar.sortedWith(compareBy(collator) { it.muellif ?: "￿" })
    }

    /** Raflar taksonomi sırasıyla; kitabı olmayan dal gösterilmez; dalı belirlenmemişler en sonda. */
    fun raflar(kitaplar: List<KitapKaydi>): List<Raf> {
        val dallar = IlimDallari.all.mapNotNull { dal ->
            kitaplar.filter { anaDal(it)?.id == dal.id }.takeIf { it.isNotEmpty() }?.let { Raf(dal, it) }
        }
        val dalsiz = kitaplar.filter { anaDal(it) == null }
        return if (dalsiz.isEmpty()) dallar else dallar + Raf(null, dalsiz)
    }

    /** Ciltleri tek eserde toplar; sıra, eserin listedeki ilk cildinin yeridir. */
    fun eserler(kitaplar: List<KitapKaydi>): List<Eser> = kitaplar.groupBy(::eserAnahtari).map { (a, l) -> Eser(a, if (l.size == 1) l else l.sortedBy(::ciltSirasi)) }

    fun eserAnahtari(k: KitapKaydi): String = when {
        k.cilt == null -> k.id
        k.samile != null -> "s${k.samile}"
        else -> "c${k.baslik.trim().lowercase(tr)}|${k.muellif?.trim()?.lowercase(tr)}"
    }

    /** "2. cilt" → 2; "Mukaddime" gibi numarasızlar başta. */
    private fun ciltSirasi(k: KitapKaydi): Int = Regex("\\d+").find(k.cilt ?: "")?.value?.toIntOrNull() ?: 0

    /** "Kaldığın yerden devam et": en son okunan kitap; hiç okunmadıysa null. */
    fun devam(kitaplar: List<KitapKaydi>): KitapKaydi? =
        kitaplar.filter { it.konum != null && it.konumZamani != null }.maxByOrNull { it.konumZamani!! }

    /** Süzme panelinde ana dal satırındaki kitap sayısı. */
    fun dalSayisi(kitaplar: List<KitapKaydi>, anaDalId: String): Int = kitaplar.count { anaDal(it)?.id == anaDalId }
}
