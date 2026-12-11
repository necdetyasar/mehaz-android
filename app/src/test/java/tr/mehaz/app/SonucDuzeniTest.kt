package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SonucDuzeniTest {
    private val gruplar = SonucDuzeni.grupla(OrnekVeri.bulgular, OrnekVeri::eser)

    @Test
    fun mainBranchesInTaxonomyOrderQuranFirst() {
        assertEquals(listOf("cat-01", "cat-02", "cat-03", "cat-04", "cat-08"), gruplar.map { it.dal.id })
    }

    @Test
    fun subBranchesInTaxonomyOrderAtMostThreeShown() {
        val fikih = gruplar.first { it.dal.id == "cat-04" }
        assertEquals(listOf("Hanefî", "Şâfiî"), fikih.altGruplar.map { it.altDal.title })
        val hanefi = fikih.altGruplar.first()
        assertEquals(4, hanefi.bulgular.size)
        assertEquals(3, hanefi.ilk.size)
        assertEquals(1, hanefi.kalan)
        gruplar.flatMap { it.altGruplar }.forEach { assertTrue(it.ilk.size <= SonucDuzeni.ILK) }
    }

    @Test
    fun everyHitAppearsExactlyOnce() {
        val hepsi = gruplar.flatMap { g -> g.altGruplar.flatMap { it.bulgular } }
        assertEquals(OrnekVeri.bulgular.size, hepsi.size)
        assertEquals(OrnekVeri.bulgular.toSet(), hepsi.toSet())
        assertEquals(OrnekVeri.bulgular.size, gruplar.sumOf { it.toplam })
    }

    @Test
    fun filterBySubBranch() {
        val yalniz = SonucDuzeni.grupla(OrnekVeri.bulgular, OrnekVeri::eser, setOf("cat-04-02"))
        assertEquals(listOf("cat-04"), yalniz.map { it.dal.id })
        assertEquals(listOf("cat-04-02"), yalniz.single().altGruplar.map { it.altDal.id })
        assertEquals(emptyList<SonucDuzeni.AnaGrup>(), SonucDuzeni.grupla(OrnekVeri.bulgular, OrnekVeri::eser, setOf("cat-12-01")))
    }
}
