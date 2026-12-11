package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrnekVeriTest {
    @Test
    fun everyReferenceResolves() {
        val ids = OrnekVeri.eserler.map { it.id }.toSet()
        assertEquals("kimlikler tekil", OrnekVeri.eserler.size, ids.size)
        OrnekVeri.eserler.forEach { IlimDallari.altDal(it.altDalId) }
        assertTrue(OrnekVeri.devam.eserId in ids)
        OrnekVeri.bulgular.forEach { assertTrue(it.eserId in ids) }
        OrnekVeri.notlar.forEach { assertTrue(it.eserId in ids) }
        OrnekVeri.vurgular.forEach { assertTrue(it.eserId in ids) }
        OrnekVeri.yerImleri.forEach { assertTrue(it.eserId in ids) }
        OrnekVeri.kayitliPasajlar.forEach { assertTrue(it.eserId in ids) }
    }

    @Test
    fun passagesContainTheirMatch() {
        OrnekVeri.bulgular.forEach { assertTrue(it.pasaj.text, it.pasaj.matchStart >= 0) }
    }

    @Test
    fun shelvesFollowTaxonomyOrder() {
        val order = OrnekVeri.raflar(OrnekVeri.eserler).map { it.first.id }
        assertEquals(listOf("cat-01", "cat-02", "cat-03", "cat-04", "cat-06", "cat-08"), order)
    }
}
