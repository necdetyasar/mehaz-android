package tr.mehaz.app

/**
 * Isınma kuralı (3.3.2, K87): uzun süren arka plan işleri (kitap taraması, OCR) pil 38 dereceye gelince kısa aralar
 * verir, 40'ta durur, 37'ye inince sürer. Sor, Mim ve Mana kısa sürdüğü için durdurulmaz.
 */
enum class IsiHizi {
    TAM, YAVAS, BEKLE;

    companion object {
        const val YAVASLA = 38
        const val DUR = 40
        const val SURDUR = 37

        /** Derece bilinmiyorsa iş tam hızda sürer; Android'in kendi ısı uyarısı ayrıca dinlenir. */
        fun sonraki(once: IsiHizi, derece: Int?): IsiHizi = when {
            derece == null -> TAM
            derece >= DUR || (once == BEKLE && derece > SURDUR) -> BEKLE
            derece >= YAVASLA -> YAVAS
            else -> TAM
        }

        fun yazi(derece: Int?): String = "Soğuyor" + (derece?.let { " · $it°" } ?: "")

        /** Yavaşken ara: yapılan iş kadar, en çok 5 saniye. */
        fun ara(isMs: Long): Long = isMs.coerceIn(0, 5_000)
    }
}

/** Sıradaki parçadan önce çağrılır; iş parçacığını bekletir. [oku]: şimdiki derece. */
class IsiBekcisi(private val oku: () -> Int?, private val uyu: (Long) -> Unit = { Thread.sleep(it) }) {
    private var hiz = IsiHizi.TAM

    /**
     * [isMs]: bir önceki parçanın süresi. Beklerken [bildir] "Soğuyor · 41°" yazısını, bitince null alır.
     * Dönen: yavaşlatmak için verilen ara (soğuma beklemesi sayılmaz; kalan süre tahmini bozulmasın).
     */
    fun nefes(isMs: Long, iptalMi: () -> Boolean = { false }, bildir: (String?) -> Unit = {}): Long {
        var derece = oku()
        hiz = IsiHizi.sonraki(hiz, derece)
        if (hiz == IsiHizi.BEKLE) {
            while (hiz == IsiHizi.BEKLE && !iptalMi()) {
                bildir(IsiHizi.yazi(derece))
                repeat(5) { if (!iptalMi()) uyu(1_000) }
                derece = oku()
                hiz = IsiHizi.sonraki(hiz, derece)
            }
            bildir(null)
            return 0
        }
        if (hiz != IsiHizi.YAVAS) return 0
        return IsiHizi.ara(isMs).also { if (it > 0) uyu(it) }
    }
}
