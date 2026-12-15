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
        assertTrue(i.length < ArapcaArac.EN_COK_HARF + 2500)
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

    @Test fun tamManaVeBaslikGosterilmez() {
        val l = ArapcaArac.satirlar("**Kırık mana (kelime kelime tercüme)**\nوَأَمَّا الْحُكْمِيُّ — hükmî olana gelince\n\nكَمَا عُلِمَ — bilindiği gibi\n\n**Tam mana:** Hükmî niyete gelince.\nBu vaciptir.")
        assertEquals(listOf("وَأَمَّا الْحُكْمِيُّ — hükmî olana gelince", "كَمَا عُلِمَ — bilindiği gibi"), l)
        assertEquals(1, ArapcaArac.satirlar("بِالْخُفَّيْنِ — iki çorapla\nToplu mana: Çünkü ikisi de meshedilebilir.").size)
    }

    @Test fun istemOrnekVeBolumTasir() {
        val i = ArapcaArac.MANA.istem("الحمد لله", "Mesh <<<bölümü>>>")
        assertTrue(i.contains("فِي الْمُدَّةِ — Mesh müddeti içerisinde"))
        assertTrue(i.contains("Bölüm: Mesh «bölümü»"))
        assertTrue(!i.contains("Tam mana"))
        assertTrue(!ArapcaArac.MANA.istem("الحمد لله").contains("Bölüm:"))
    }
}
