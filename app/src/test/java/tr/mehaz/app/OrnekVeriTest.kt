package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrnekVeriTest {
    @Test
    fun everyReferenceResolves() {
        val ids = OrnekVeri.eserler.map { it.id }.toSet()
        assertEquals("kimlikler tekil", OrnekVeri.eserler.size, ids.size)
        OrnekVeri.eserler.forEach { IlimDallari.byId(it.branchId) }
        assertTrue(OrnekVeri.devam.eserId in ids)
        OrnekVeri.sonuclar.forEach { assertTrue(it.eserId in ids) }
        OrnekVeri.notlar.forEach { assertTrue(it.eserId in ids) }
    }

    @Test
    fun passagesContainTheirMatch() {
        OrnekVeri.sonuclar.flatMap { it.passages }.forEach { assertTrue(it.text, it.matchStart >= 0) }
        OrnekVeri.sonuclar.forEach { assertTrue(it.totalMatches >= it.passages.size) }
    }

    @Test
    fun shelvesFollowTaxonomyOrder() {
        val order = OrnekVeri.raflar(OrnekVeri.eserler).map { it.first.id }
        assertEquals(listOf("cat-02", "cat-03", "cat-05", "cat-08", "cat-10"), order)
    }
}
