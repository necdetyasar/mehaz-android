package tr.mehaz.app.domain.hifz

/**
 * Sure, cüz ve sayfa bilgisi (Görev 5.1). Ayetin sırası (`ordinal`) 1..6236'dır; `sure:ayet` ile birebir eşlenir.
 * Sayfa, Medine Mushafı'nın 604 sayfalık baskısına göredir (Tanzil meta verisi). Kur'an metni burada yoktur;
 * yalnız sayılar ve adlar.
 */
object MushafBilgisi {
    const val SURE_SAYISI = 114
    const val AYET_SAYISI = 6236
    const val CUZ_SAYISI = 30
    const val SAYFA_SAYISI = 604

    data class Sure(val no: Int, val ayetSayisi: Int, val turkceAd: String, val arapcaAd: String, val medeni: Boolean)

    val sureler: List<Sure> = (1..SURE_SAYISI).map {
        Sure(it, MushafVerisi.AYET_SAYILARI[it - 1], MushafVerisi.TURKCE_ADLAR[it - 1], MushafVerisi.ARAPCA_ADLAR[it - 1], it in MushafVerisi.MEDENI)
    }

    /** sureBasi[s-1] = s. surenin ilk ayetinin sırası. */
    private val sureBasi = IntArray(SURE_SAYISI).also { b ->
        var n = 1
        for (i in 0 until SURE_SAYISI) { b[i] = n; n += MushafVerisi.AYET_SAYILARI[i] }
        check(n - 1 == AYET_SAYISI) { "Ayet sayıları toplamı ${n - 1}" }
    }

    private fun baslar(ciftler: IntArray, adet: Int): IntArray {
        check(ciftler.size == adet * 2)
        return IntArray(adet) { sira(ciftler[it * 2], ciftler[it * 2 + 1]) }.also { b ->
            check(b[0] == 1 && (1 until adet).all { b[it] > b[it - 1] }) { "Başlangıçlar artan değil" }
        }
    }

    private val cuzBasi = baslar(MushafVerisi.CUZ_BASLARI, CUZ_SAYISI)
    private val sayfaBasi = baslar(MushafVerisi.SAYFA_BASLARI, SAYFA_SAYISI)

    fun sure(no: Int): Sure {
        require(no in 1..SURE_SAYISI) { "Sure $no yok" }
        return sureler[no - 1]
    }

    /** `sure:ayet` → sıra (1..6236). Geçersizse hata. */
    fun sira(sure: Int, ayet: Int): Int {
        require(sure in 1..SURE_SAYISI) { "Sure $sure yok" }
        require(ayet in 1..MushafVerisi.AYET_SAYILARI[sure - 1]) { "$sure. surede $ayet. ayet yok" }
        return sureBasi[sure - 1] + ayet - 1
    }

    fun gecerliMi(sure: Int, ayet: Int): Boolean =
        sure in 1..SURE_SAYISI && ayet in 1..MushafVerisi.AYET_SAYILARI[sure - 1]

    /** Sıra → (sure, ayet). */
    fun konum(sira: Int): Pair<Int, Int> {
        val s = bul(sureBasi, sira)
        return s to (sira - sureBasi[s - 1] + 1)
    }

    fun cuzu(sira: Int): Int = bul(cuzBasi, sira)
    fun sayfasi(sira: Int): Int = bul(sayfaBasi, sira)

    fun sureAraligi(no: Int): IntRange = aralik(sureBasi, no)
    fun cuzAraligi(no: Int): IntRange = aralik(cuzBasi, no)
    fun sayfaAraligi(no: Int): IntRange = aralik(sayfaBasi, no)

    private fun aralik(baslar: IntArray, no: Int): IntRange {
        require(no in 1..baslar.size) { "$no aralık dışında" }
        val son = if (no == baslar.size) AYET_SAYISI else baslar[no] - 1
        return baslar[no - 1]..son
    }

    /** Başlangıcı [sira]'dan küçük-eşit olan son bölümün numarası (1'den). */
    private fun bul(baslar: IntArray, sira: Int): Int {
        require(sira in 1..AYET_SAYISI) { "Sıra $sira aralık dışında" }
        var lo = 0
        var hi = baslar.size - 1
        while (lo < hi) {
            val m = (lo + hi + 1) ushr 1
            if (baslar[m] <= sira) lo = m else hi = m - 1
        }
        return lo + 1
    }
}
