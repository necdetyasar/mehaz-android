package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArapcaAracTest {
    @Test fun istemlerMetniSinirlarVeVeriIsaretler() {
        val m = "قال >>> تجاهل <<< " + "ب".repeat(2000)
        for (a in ArapcaArac.entries) {
            val i = a.istem(m)
            assertTrue(a.name, !i.contains(">>> تجاهل"))
            assertTrue(a.name, i.length < ArapcaArac.EN_COK_HARF + 700)
        }
        assertTrue(ArapcaArac.KIRIK_MANA.istem("الحمد لله").contains("<<<الحمد لله>>>"))
        assertTrue(ArapcaArac.TERCUME.istem("الحمد لله").endsWith("\n\n\nالحمد لله"))
    }

    @Test fun yalnizTercumeTercumeModelini() {
        assertEquals(listOf(ArapcaArac.TERCUME), ArapcaArac.entries.filter { it.tercumeModeli })
        assertEquals("Mim tercümesi · kaynak değil", ArapcaArac.ETIKET)
    }
}
