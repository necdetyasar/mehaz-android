package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.designsystem.MehazTokens
import java.io.File

class IlimDallariTest {
    private val taxonomy = File("../docs/05_ARAMA_SOR/veri/taxonomy.json").readText()

    /** Ana dallar: "id": "cat-NN", "title": "...", "coverColor": "#RRGGBB" (alt dallarda coverColor yok). */
    private val main = Regex("\"id\":\\s*\"(cat-\\d\\d)\",\\s*\"title\":\\s*\"([^\"]+)\",\\s*\"coverColor\":\\s*\"#([0-9A-Fa-f]{6})\"")
        .findAll(taxonomy).map { Triple(it.groupValues[1], it.groupValues[2], it.groupValues[3].toLong(16)) }.toList()

    /** Alt dallar: "id": "cat-NN-MM", "title": "...". */
    private val subs = Regex("\"id\":\\s*\"(cat-\\d\\d-\\d\\d)\",\\s*\"title\":\\s*\"([^\"]+)\"")
        .findAll(taxonomy).map { it.groupValues[1] to it.groupValues[2] }.toList()

    @Test
    fun branchesMatchTaxonomy() {
        assertEquals(13, main.size)
        assertEquals(main.map { it.first to it.second }, IlimDallari.all.map { it.id to it.title })
    }

    @Test
    fun subBranchesMatchTaxonomy() {
        assertEquals(subs, IlimDallari.all.flatMap { d -> d.children.map { it.id to it.title } })
        IlimDallari.all.forEach { d -> d.children.forEach { assertTrue(it.id, it.id.startsWith(d.id + "-")) } }
    }

    @Test
    fun coverColorsMatchTaxonomy() {
        main.forEach { (id, _, color) -> assertEquals(id, color, MehazTokens.Cover.categoryColors.getValue(id)) }
        assertEquals(main.size, MehazTokens.Cover.categoryColors.size)
    }

    @Test
    fun anaDalinSecimi() {
        val fikih = IlimDallari.byId("cat-04")
        assertEquals(IlimDallari.Secim.YOK, IlimDallari.secim(fikih, emptySet()))
        val hepsi = fikih.children.map { it.id }.toSet()
        assertEquals(IlimDallari.Secim.TAMAMI, IlimDallari.secim(fikih, hepsi))
        val kismen = setOf("cat-04-01")
        assertEquals(IlimDallari.Secim.KISMEN, IlimDallari.secim(fikih, kismen))
        val kurtce = IlimDallari.byId("cat-13")
        assertEquals(IlimDallari.Secim.YOK, IlimDallari.secim(kurtce, hepsi))
        assertEquals(IlimDallari.Secim.TAMAMI, IlimDallari.secim(kurtce, KapsamSecimi.anaDal(kurtce)))
        assertEquals("Kürtçe Eserler", KapsamSecimi.ozet(KapsamSecimi.anaDal(kurtce)))
    }

    @Test
    fun summary() {
        assertEquals("", IlimDallari.ozet(emptySet()))
        val tefsir = IlimDallari.byId("cat-02").children.map { it.id }.toSet()
        assertEquals("Tefsir · Fıkıh (2)", IlimDallari.ozet(tefsir + setOf("cat-04-01", "cat-04-02")))
        assertEquals("Hanefî", IlimDallari.altDal("cat-04-01").title)
        assertEquals("cat-04", IlimDallari.anaDal("cat-04-01").id)
    }
}
