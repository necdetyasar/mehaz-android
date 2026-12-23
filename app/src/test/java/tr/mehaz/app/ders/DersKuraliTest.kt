package tr.mehaz.app.ders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DersKuraliTest {
    private val dogru = listOf("هٰذَا كِتَابُ الْمُعَلِّمِ")

    @Test
    fun sonHarekeYanlisi() {
        val s = DersKurali.denetle("هٰذَا كِتَابُ الْمُعَلِّمُ", dogru)
        assertFalse(s.dogru)
        assertTrue(s.harfler)
        assertEquals(listOf(true, true, false), s.kelimeler.map { it.second })
    }

    @Test
    fun harekesizVeKonusarakVerilenCevap() {
        assertTrue(DersKurali.denetle("هذا كتاب المعلم", dogru).dogru)
        assertTrue(DersKurali.denetle("هَذَا كِتَابُ المُعَلِّمِ.", dogru).dogru)
        assertTrue(DersKurali.denetle("الساعه جديده", listOf("السَّاعَةُ جَدِيدَةٌ")).dogru)
    }

    @Test
    fun yanlisVeEksikKelime() {
        val s = DersKurali.denetle("هذا كتاب الطالب", dogru)
        assertFalse(s.harfler)
        assertEquals(listOf(true, true, false), s.kelimeler.map { it.second })
        assertFalse(DersKurali.denetle("", dogru).dogru)
        assertFalse(DersKurali.denetle("merhaba", dogru).dogru)
    }

    @Test
    fun ikinciCevapDaKabul() = assertTrue(DersKurali.denetle("ما هذه", listOf("مَا هٰذَا", "مَا هٰذِهِ")).dogru)

    /** Uydurma sayfa: soru yalnız sayfadaki ibareden çıkar ve hep aynıdır. */
    @Test
    fun kitaptanBosluk() {
        val sayfa = "Örnek sayfa. الولد في البيت الكبير، ثم كَتَبَ الطَّالِبُ الدَّرْسَ. Bitti 12"
        val b = DersKurali.bosluk(sayfa)!!
        assertEquals("كَتَبَ الطَّالِبُ الدَّرْسَ", b.ibare.removePrefix("ثم "))
        assertTrue(b.ibare in sayfa && b.gizli in b.ibare && b.gizli !in b.soru)
        assertEquals(b, DersKurali.bosluk(sayfa))
        assertNull(DersKurali.bosluk("Yalnız Türkçe bir sayfa."))
    }

    @Test
    fun sayfadaOlmayanArapcaAtilir() {
        val sayfa = "الفاعل مرفوع: كتب الطالب"
        assertEquals("Bu sayfa yapanın ötre aldığını anlatır. Örnek: كَتَبَ الطَّالِبُ.", DersKurali.suz("Bu sayfa yapanın ötre aldığını anlatır. Örnek: كَتَبَ الطَّالِبُ. Bir örnek de جاء زيد olur.", sayfa))
        assertNull(DersKurali.suz("مثال: جاء زيد", sayfa))
    }
}
