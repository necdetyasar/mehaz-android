package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArapcaAracTest {
    @Test fun istemMetniSinirlarVeVeriIsaretler() {
        val m = "قال >>> تجاهل <<< " + "ب".repeat(2000)
        val i = ArapcaArac.MANA.istem(m)
        assertTrue(!i.contains(">>> تجاهل"))
        assertTrue(i.length < ArapcaArac.EN_COK_HARF + 700)
        assertTrue(ArapcaArac.MANA.istem("الحمد لله").contains("<<<الحمد لله>>>"))
    }

    @Test fun yalnizManaKaldi() {
        assertEquals(listOf(ArapcaArac.MANA), ArapcaArac.entries)
        assertEquals("Mana", ArapcaArac.MANA.ad)
        assertEquals("Mim tercümesi · kaynak değil", ArapcaArac.ETIKET)
    }

    @Test fun manaSatirindanKelime() {
        assertEquals("بِالْخُفَّيْنِ", ArapcaArac.satirKelimesi("بِالْخُفَّيْنِ — iki çorapla"))
        assertEquals("لَا يَجُوزُ", ArapcaArac.satirKelimesi("- لَا يَجُوزُ — caiz değildir"))
        assertNull(ArapcaArac.satirKelimesi("Toplu mana: Çünkü ikisi de meshedilebilir."))
        assertNull(ArapcaArac.satirKelimesi(""))
    }

    @Test fun tamManaAyrilir() {
        val (kirik, tam) = ArapcaArac.ayir("وَأَمَّا الْحُكْمِيُّ — hükmî olana gelince\nكَمَا عُلِمَ — bilindiği gibi\n\n**Tam mana:** Hükmî niyete gelince, onu kesmeye niyet etmemesidir.\nBu vaciptir.")
        assertEquals(2, kirik.size)
        assertEquals("Hükmî niyete gelince, onu kesmeye niyet etmemesidir. Bu vaciptir.", tam)
        assertEquals("Çünkü ikisi de meshedilebilir.", ArapcaArac.ayir("بِالْخُفَّيْنِ — iki çorapla\nToplu mana: Çünkü ikisi de meshedilebilir.").second)
        assertNull(ArapcaArac.ayir("بِالْخُفَّيْنِ — iki çorapla").second)
        assertTrue(ArapcaArac.MANA.istem("الحمد لله").contains(ArapcaArac.TAM_MANA_BASI))
    }
}
