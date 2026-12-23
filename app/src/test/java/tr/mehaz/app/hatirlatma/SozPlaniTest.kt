package tr.mehaz.app.hatirlatma

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Söz bildirimi (3.4.0, K90): uydurma saatlerle. */
class SozPlaniTest {
    private val saat = 60 * 60_000L

    @Test
    fun ikiSaatOnceVeEnYakini() {
        assertEquals(18 * saat, SozPlani.sonraki(10 * saat, listOf(44 * saat to 0L, 20 * saat to 0L)))
        assertEquals(42 * saat, SozPlani.sonraki(18 * saat, listOf(44 * saat to 0L, 20 * saat to 0L)))
        assertNull(SozPlani.sonraki(43 * saat, listOf(44 * saat to 0L)))
    }

    @Test
    fun azOnceVerilenSozHatirlatilmaz() = assertNull(SozPlani.sonraki(17 * saat + 1, listOf(20 * saat to 17 * saat + 1)))

    @Test
    fun yapilanYaDaSilinenSozGosterilmez() {
        assertTrue(SozPlani.goster(18 * saat, 18 * saat + 5, listOf(20 * saat to 0L)))
        assertFalse(SozPlani.goster(18 * saat, 18 * saat + 5, emptyList()))
        assertFalse(SozPlani.goster(18 * saat, 21 * saat, listOf(20 * saat to 0L)))
    }
}
