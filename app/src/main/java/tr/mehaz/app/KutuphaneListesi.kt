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

/** Kütüphane ekranının arama, süzme ve sıralamadan sonraki hâli; on binlerce ciltte ekran iş parçacığında hesaplanmaz (4.3.0). */
class KutuphaneGorunumu(val raflar: List<Raf>, val eserSayisi: Int, val sayfaSayisi: Long, val devam: KitapKaydi?) {
    companion object {
        fun hazirla(hepsi: List<KitapKaydi>, sorgu: String, dallar: Set<String>, sira: KutuphaneSirasi) = KutuphaneGorunumu(
            raflar = KutuphaneListesi.raflar(KutuphaneListesi.sirala(KutuphaneListesi.dalaGore(KutuphaneListesi.ara(hepsi, sorgu), dallar), sira)),
            eserSayisi = hepsi.mapTo(HashSet(), KutuphaneListesi::eserAnahtari).size,
            sayfaSayisi = hepsi.sumOf { it.sayfaSayisi.toLong() },
            devam = if (sorgu.isBlank() && dallar.isEmpty()) KutuphaneListesi.devam(hepsi) else null,
        )
    }
}

/** Kütüphane rafları, arama, süzme ve sıralama (gerçek kitaplar, Görev 2.3). */
object KutuphaneListesi {
    const val DALSIZ = "Dalı belirlenmemiş"
    const val DALSIZ_ID = "dalsiz"

    private val tr = java.util.Locale.forLanguageTag("tr")
    /** Her sıralama kendi nesnesini kullanır: karşılaştırıcı iş parçacıkları arasında paylaşılmaz. */
    private fun collator() = java.text.Collator.getInstance(tr).apply { strength = java.text.Collator.PRIMARY }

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
        KutuphaneSirasi.AD -> kitaplar.sortedWith(compareBy(collator()) { it.baslik })
        KutuphaneSirasi.MUELLIF -> kitaplar.sortedWith(compareBy(collator()) { it.muellif ?: "￿" })
    }

    /** Raflar taksonomi sırasıyla; kitabı olmayan dal gösterilmez; dalı belirlenmemişler en sonda. */
    fun raflar(kitaplar: List<KitapKaydi>): List<Raf> {
        val g = kitaplar.groupBy { anaDal(it)?.id }
        val dallar = IlimDallari.all.mapNotNull { dal -> g[dal.id]?.let { Raf(dal, it) } }
        return g[null]?.let { dallar + Raf(null, it) } ?: dallar
    }

    /** Ciltleri tek eserde toplar; sıra, eserin listedeki ilk cildinin yeridir. */
    fun eserler(kitaplar: List<KitapKaydi>): List<Eser> = kitaplar.groupBy(::eserAnahtari).map { (a, l) -> Eser(a, if (l.size == 1) l else l.sortedBy(::ciltSirasi)) }

    fun eserAnahtari(k: KitapKaydi): String = when {
        k.cilt == null -> k.id
        k.samile != null -> "s${k.samile}"
        else -> "c${k.baslik.trim().lowercase(tr)}|${k.muellif?.trim()?.lowercase(tr)}"
    }

    /** Kopyalanan künye: "Müellif, Eser, 2. cilt, baskı". */
    fun kunye(k: KitapKaydi): String = listOfNotNull(k.muellif, k.baslik, k.cilt, k.baski).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")

    /** "2. cilt" → 2; "Mukaddime" gibi numarasızlar başta. */
    private fun ciltSirasi(k: KitapKaydi): Int = Regex("\\d+").find(k.cilt ?: "")?.value?.toIntOrNull() ?: 0

    /** "Kaldığın yerden devam et": en son okunan kitap; hiç okunmadıysa null. */
    fun devam(kitaplar: List<KitapKaydi>): KitapKaydi? =
        kitaplar.filter { it.konum != null && it.konumZamani != null }.maxByOrNull { it.konumZamani!! }

    /** Süzme panelindeki kitap sayıları: ana ve alt dal kimliği → sayı. */
    fun dalSayilari(kitaplar: List<KitapKaydi>): Map<String, Int> = HashMap<String, Int>().also { m ->
        for (k in kitaplar) {
            val ana = anaDal(k)?.id ?: continue
            m.merge(ana, 1, Int::plus)
            if (k.dal != ana) m.merge(k.dal!!, 1, Int::plus)
        }
    }
}
