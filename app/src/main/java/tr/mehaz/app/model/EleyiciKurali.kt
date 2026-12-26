package tr.mehaz.app.model

import tr.mehaz.app.core.database.anlam.AnlamDizini

/**
 * Sor'un kararı (3.7.0, K94; K98): adayları anlam, kelime ve başlık araması bulur, Eleyici her birini soruyla birlikte okuyup 0–1 puan
 * verir. Sınırı geçen yoksa "bulunamadı" denir. Sıra, anlam sırası ile Eleyici sırasının birleşimidir: ikisi ayrı ayrı yanılır,
 * birlikte belirgin daha iyi çıktı (docs/07_KALITE/SOR_SINAVI.md). Sınırlar modele göre değişir, tarifte yazar ([ModelTarifi.esik]).
 */
internal object EleyiciKurali {
    /** [uzaklik]: soruya anlam uzaklığı; bilinmiyorsa null. [puan] null: daha okunmadı. */
    data class Aday(val yer: AnlamDizini.Yer, val uzaklik: Double?, val puan: Double?)

    /** Sıra birleştirmede ilk sıraların ağırlığını yumuşatan sabit. */
    private const val PAY = 10.0

    /** Gösterilecek yerler, en uygunu önce; her sayfa bir kez. */
    fun sec(adaylar: List<Aday>, esik: Double, altEsik: Double): List<AnlamDizini.Yer> {
        val l = sayfaBasina(adaylar)
        return if (l.none { it.puan!! >= esik }) emptyList() else birlestir(l).filter { it.puan!! >= altEsik }.map(::yaz)
    }

    /** Eleme yok, yalnız sıra: kelimesi geçen kısa arama ve "Yine de göster". */
    fun sirala(adaylar: List<Aday>): List<AnlamDizini.Yer> = birlestir(sayfaBasina(adaylar)).map(::yaz)

    private fun birlestir(l: List<Aday>): List<Aday> {
        val toplam = DoubleArray(l.size)
        l.indices.sortedByDescending { l[it].puan }.forEachIndexed { s, i -> toplam[i] += 1 / (PAY + s) }
        l.indices.filter { l[it].uzaklik != null }.sortedBy { l[it].uzaklik }.forEachIndexed { s, i -> toplam[i] += 1 / (PAY + s) }
        return l.indices.sortedByDescending { toplam[it] }.map { l[it] }
    }

    private fun yaz(a: Aday) = a.yer.copy(puan = a.puan)

    /** Sayfanın en yüksek puanlı parçası, sayfanın en yakın uzaklığıyla. */
    private fun sayfaBasina(l: List<Aday>) = l.filter { it.puan != null }.groupBy { it.yer.bulgu.kitap to it.yer.bulgu.sira }
        .map { (_, g) -> g.maxBy { it.puan!! }.copy(uzaklik = g.mapNotNull { it.uzaklik }.minOrNull()) }
}
