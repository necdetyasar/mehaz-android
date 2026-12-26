package tr.mehaz.app.model

import tr.mehaz.app.core.database.anlam.AnlamDizini

/**
 * Sor'un kararı (3.7.0, K94): adayları anlam ve kelime araması bulur, Eleyici her birini soruyla birlikte okuyup 0–1 puan verir.
 * Sınırı geçen yoksa "bulunamadı" denir. Sınırlar modele göre değişir, tarifte yazar ([ModelTarifi.esik]).
 */
internal object EleyiciKurali {
    /** [baslik]: sayfa, başlığında sorunun kelimesi geçtiği için aday oldu. [puan] null: daha okunmadı. */
    data class Aday(val yer: AnlamDizini.Yer, val baslik: Boolean, val puan: Double?)

    /** Kısa başlıklı sayfanın (dua, salavat) metni soruyu tekrar etmez, puanı düşük kalır; bu kadarı yeter. */
    private const val BASLIK_ADEDI = 3

    /**
     * Gösterilecek yerler, en uygunu önce; her sayfa bir kez. Başlığı tutan sayfa düşük puanla da gösterilir, ama yalnız sorunun
     * başka yerde kesin cevabı varsa: konu dışı soruda başlık benzerliği sonuç sayılmaz.
     */
    fun sec(adaylar: List<Aday>, esik: Double, baslikEsik: Double): List<AnlamDizini.Yer> {
        val sirali = sayfaBasina(adaylar)
        val kesin = sirali.filter { it.puan!! >= esik }
        if (kesin.isEmpty()) return emptyList()
        return (kesin + sirali.filter { it.baslik && it.puan!! < esik && it.puan >= baslikEsik }.take(BASLIK_ADEDI)).map(::yaz)
    }

    /** Eleme yok, yalnız sıra: kelimesi geçen kısa arama ve "Yine de göster". */
    fun sirala(adaylar: List<Aday>): List<AnlamDizini.Yer> = sayfaBasina(adaylar).map(::yaz)

    private fun yaz(a: Aday) = a.yer.copy(puan = a.puan)

    private fun sayfaBasina(l: List<Aday>) = l.filter { it.puan != null }.groupBy { it.yer.bulgu.kitap to it.yer.bulgu.sira }
        .map { (_, g) -> g.maxBy { it.puan!! }.copy(baslik = g.any { it.baslik }) }.sortedByDescending { it.puan }
}
