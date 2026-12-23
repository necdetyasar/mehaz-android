package tr.mehaz.app.ders

/**
 * Hazır ders dizisi (3.5.0, K92): yeni dil eklemek yeni bir dizi yazmaktır. [on]: soru kimliğinin ilk harfi, [anahtar]: kayıtlı
 * yerin öneki; ikisi de kullanıcının kayıtlarında durduğu için değiştirilmez.
 */
abstract class DersDizisi(val dil: String, val ad: String, val on: Char, val anahtar: String) {
    abstract val hepsi: List<HazirDersler.Ders>

    fun kimlik(ders: Int, adim: Int) = "$on$ders.${adim + 1}"

    /** Kaydedilmiş soru kimliğinden soru; ders değişip o adım kalktıysa null. */
    fun soru(kimlik: String): HazirDersler.Soru? = Regex("^$on(\\d+)\\.(\\d+)$").find(kimlik)?.let { m ->
        hepsi.firstOrNull { it.no == m.groupValues[1].toIntOrNull() }?.adimlar?.getOrNull((m.groupValues[2].toIntOrNull() ?: 0) - 1)?.soru
    }

    fun denetle(cevap: String, dogrular: List<String>): DersKurali.Sonuc = if (dil == "ar") DersKurali.denetle(cevap, dogrular) else IngilizceKurali.denetle(cevap, dogrular)

    companion object {
        val hepsi: List<DersDizisi> get() = listOf(HazirDersler, IngilizceDersleri)
    }
}
