package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class OrnekSorularTest {
    @Test fun herDaldaUcSoru() {
        // Kürtçe Eserler'in kendi konusu yok; örnek sorusu da yok.
        assertEquals(IlimDallari.all.map { it.id }.toSet() - "cat-13", OrnekSorular.SORULAR.keys)
        assertEquals(36, OrnekSorular.SORULAR.values.onEach { assertEquals(3, it.size) }.flatten().distinct().size)
    }

    @Test fun ucAyriDaldanUcSoru() {
        val dallar = setOf("cat-02", "cat-04", "cat-05", "cat-09")
        for (n in 0 until 200) {
            val l = OrnekSorular.sec(dallar, Random(n))
            val d = l.map { s -> OrnekSorular.SORULAR.entries.first { s in it.value }.key }
            assertEquals(3, d.toSet().size)
            assertEquals(true, dallar.containsAll(d))
        }
        assertEquals(true, (0 until 50).map { OrnekSorular.sec(dallar, Random(it)) }.distinct().size > 10)
    }

    @Test fun azDaldaOKadarSoru() {
        assertEquals(1, OrnekSorular.sec(setOf("cat-04"), Random(1)).size)
        assertEquals(0, OrnekSorular.sec(emptySet(), Random(1)).size)
    }
}
