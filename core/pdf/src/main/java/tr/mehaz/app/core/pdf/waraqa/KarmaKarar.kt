package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.OcrSatiri
import tr.mehaz.app.core.pdf.Yazi

/**
 * Karışık (Türkçe + Arapça) sayfada satır başına motor seçimi (3.0.0, K76). Waraqa'nın alfabesinde Türkçe harfler
 * (ç, ğ, ı, ş, İ) yoktur; Waraqa'nın Latin harfle okuduğu satır Türkçe sayılır ve Tesseract'a (Türkçe) verilir.
 */
object KarmaKarar {
    /** Satırdaki Arapça harf payı (Arapça + Latin harfler içinde); harf yoksa 0. */
    fun arapPayi(metin: String): Float {
        var arap = 0
        var latin = 0
        metin.codePoints().forEach { c -> if (Yazi.arapHarfMi(c)) arap++ else if (Yazi.latinHarfMi(c)) latin++ }
        return if (arap + latin == 0) 0f else arap.toFloat() / (arap + latin)
    }

    /** Waraqa'nın okuduğu satır Latin yazılı mı (Tesseract'a gidecek). */
    fun latinSatirMi(metin: String): Boolean {
        var latin = 0
        metin.codePoints().forEach { c -> if (Yazi.latinHarfMi(c)) latin++ }
        return latin >= 2 && arapPayi(metin) < 0.5f
    }

    /** Satırın tek yazılı bölümü: [arap] Arapça mı; [x0]–[x1] satır görüntüsündeki piksel aralığı. */
    data class Parca(val arap: Boolean, val x0: Int, val x1: Int)

    /**
     * İçinde hem Türkçe hem Arapça bulunan satırı bölümlere ayırır (3.0.3), soldan sağa. Bir yazı en az [EN_AZ_HARF]
     * harflik kesintisiz ve güvenli bir dizi hâlinde geçmiyorsa satır bölünmez (null): tek harflik okuma hatası satırı
     * bölmesin. Kesim yeri, iki dizinin arasındaki en geniş boş aralıktır; boş aralık yoksa satır bölünmez.
     */
    fun parcala(t: Waraqa.Tanima, g: GriGoruntu): List<Parca>? {
        class Dizi(val arap: Boolean, val bas: Int) { var son = bas; var harf = 0; var guven = 0f }
        val diziler = ArrayList<Dizi>()
        for ((i, c) in t.gorsel.withIndex()) {
            val arap = Yazi.arapHarfMi(c.code)
            if (!arap && !Yazi.latinHarfMi(c.code)) continue
            val d = diziler.lastOrNull()?.takeIf { it.arap == arap } ?: Dizi(arap, i).also { diziler += it }
            d.son = i; d.harf++; d.guven += t.harfGuven.getOrElse(i) { 0f }
        }
        // Kısa ya da güvensiz dizi komşusuna katılır; yan yana kalan aynı yazılar birleşir.
        val saglam = ArrayList<Dizi>()
        for (d in diziler) {
            if (d.harf < EN_AZ_HARF || d.guven / d.harf < 0.7f) continue
            val o = saglam.lastOrNull()
            if (o != null && o.arap == d.arap) o.son = d.son else saglam += d
        }
        if (saglam.size < 2) return null
        val w = g.genislik
        val bos = bosSutunlar(g)
        val kesim = saglam.zipWithNext().map { (a, b) -> enGenisBosluk(bos, (t.konum[a.son] * w).toInt(), (t.konum[b.bas] * w).toInt()) ?: return null }
        return saglam.mapIndexed { i, d -> Parca(d.arap, if (i == 0) 0 else kesim[i - 1], if (i == saglam.lastIndex) w else kesim[i]) }
    }

    private fun bosSutunlar(g: GriGoruntu): BooleanArray {
        val esik = GriIslem.yuzdelik(g.piksel, 90f) * 0.6f
        return BooleanArray(g.genislik) { x -> (0 until g.yukseklik).none { GriIslem.deger(g, it * g.genislik + x) < esik } }
    }

    /** [a]–[b] sütunları arasındaki en geniş boş aralığın ortası; boşluk yoksa null. */
    private fun enGenisBosluk(bos: BooleanArray, a: Int, b: Int): Int? {
        var enUzun = 0
        var yer: Int? = null
        var bas = -1
        for (x in a.coerceIn(0, bos.size - 1)..b.coerceIn(0, bos.size - 1) + 1) {
            val b0 = x <= b && x < bos.size && bos[x]
            if (b0 && bas < 0) bas = x
            if (!b0 && bas >= 0) { if (x - bas > enUzun) { enUzun = x - bas; yer = (x + bas) / 2 }; bas = -1 }
        }
        return yer
    }

    /** Satır madde işaretiyle (•) başlıyorsa işaret ile yazı arasındaki boşluğun sütunu; yoksa null. */
    fun maddeSonu(t: Waraqa.Tanima, g: GriGoruntu): Int? {
        if (t.gorsel.firstOrNull()?.let { it in MADDE } != true) return null
        val ilk = (1 until t.gorsel.length).firstOrNull { !t.gorsel[it].isWhitespace() } ?: return null
        return enGenisBosluk(bosSutunlar(g), (t.konum[0] * g.genislik).toInt(), (t.konum[ilk] * g.genislik).toInt())
    }

    private const val MADDE = ".•·●▪■○◦*"

    /**
     * Soldan sağa dizilmiş bölümlerin okuma sırası: satır iki ucunda da Arapça ise ya da ([turkceAkis] yokken) sağ ucu
     * Arapça ise sağdan sola, değilse soldan sağa okunur.
     */
    fun <T> okumaSirasi(parcalar: List<Pair<Parca, T>>, turkceAkis: Boolean): List<T> {
        val sagda = parcalar.last().first.arap
        val solda = parcalar.first().first.arap
        val sagdanSola = sagda && (solda || !turkceAkis)
        return (if (sagdanSola) parcalar.reversed() else parcalar).map { it.second }
    }

    private const val EN_AZ_HARF = 3

    /** Waraqa'nın bu güvenin (0–100) altında Arapça okuduğu satır, karışık sayfada yanlış okunmuş Türkçe olabilir. */
    const val GUVENLI_ARAPCA = 85f

    /** Sayfa yalnız Türkçe mi: Latin satırlar var, güvenilir (en az dört harfli) Arapça satır yok. */
    fun turkceSayfaMi(satirlar: List<OcrSatiri>): Boolean {
        if (satirlar.count { latinSatirMi(it.metin) } < 3) return false
        return satirlar.none { s ->
            !latinSatirMi(s.metin) && s.guven >= GUVENLI_ARAPCA && s.metin.codePoints().filter { Yazi.arapHarfMi(it) }.count() >= 4
        }
    }
}
