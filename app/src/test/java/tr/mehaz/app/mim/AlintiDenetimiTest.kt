package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.mim.AlintiDenetimi.Durum

/** Alıntı denetimi (1.25.0): uydurma metinler. */
class AlintiDenetimiTest {
    private val kaynak = "قال أصحابنا: لا يجوز ذلك إلا بإذن الإمام، ويجوز البيع في السوق. وَالْمَسْحُ عَلَى الْخُفَّيْنِ جَائِزٌ."

    @Test fun durumlar() {
        assertEquals(Durum.BIREBIR, AlintiDenetimi.denetle("ويجوز البيع في السوق", kaynak).durum)
        // Hareke farkı: normalize aynı.
        assertEquals(Durum.NORMALIZE, AlintiDenetimi.denetle("والمسح على الخفين جائز", kaynak).durum)
        // Bir harf farkı: yaklaşık.
        val y = AlintiDenetimi.denetle("ويجوز البيع فى السوك", kaynak)
        assertEquals(Durum.YAKLASIK, y.durum)
        assertTrue(y.benzerlik >= AlintiDenetimi.YAKLASIK_ESIK)
        assertEquals(Durum.DOGRULANAMADI, AlintiDenetimi.denetle("الصلاة خير من النوم", kaynak).durum)
        assertEquals(Durum.DOGRULANAMADI, AlintiDenetimi.denetle("", kaynak).durum)
    }

    @Test fun kesikOlumsuzluk() {
        // "لا يجوز ذلك" içinden "يجوز ذلك": anlam tersine döner.
        val u = AlintiDenetimi.denetle("يجوز ذلك", kaynak).uyari
        assertTrue(u, u!!.contains("لا") && u.contains("olumsuzluk"))
        // Ardında istisna.
        assertTrue(AlintiDenetimi.kesikUyarisi("لا يجوز ذلك", kaynak)!!.contains("istisna"))
        // Temiz kesit: uyarı yok.
        assertNull(AlintiDenetimi.kesikUyarisi("ويجوز البيع في السوق", kaynak))
        // Bitişik و ile: "ولا يحل" içinden "يحل".
        assertTrue(AlintiDenetimi.kesikUyarisi("يحل له أن يأخذ", "قالوا ولا يحل له أن يأخذ شيئا")!!.contains("olumsuzluk"))
        // Türkçe: ardında "değildir".
        assertTrue(AlintiDenetimi.kesikUyarisi("Bu durumda abdest almak farz", "Bu durumda abdest almak farz değildir, sünnettir.")!!.contains("değildir"))
        assertNull(AlintiDenetimi.kesikUyarisi("x", null))
    }

    @Test fun benzerlikler() {
        assertEquals(1.0, AlintiDenetimi.harfBenzerligi("abc", "abc"), 0.0)
        assertEquals(2.0 / 3, AlintiDenetimi.harfBenzerligi("abc", "abd"), 1e-9)
        assertEquals(1.0, AlintiDenetimi.kelimeBenzerligi(listOf("a", "b"), listOf("a", "b")), 0.0)
        assertEquals(0.5, AlintiDenetimi.kelimeBenzerligi(listOf("a", "b"), listOf("a")), 1e-9)
        val (bas, oran) = AlintiDenetimi.enIyiPencere(listOf("c", "d"), listOf("a", "b", "c", "d", "e"))
        assertEquals(2, bas)
        assertEquals(1.0, oran, 0.0)
    }

    /** Alıntı paragrafta iki kez geçer; ikinci geçişin önündeki olumsuzluk da uyarılır (denetim 1.25.0). */
    @Test fun ikinciGecistekiOlumsuzluk() {
        val u = AlintiDenetimi.kesikUyarisi("يجوز ذلك", "يجوز ذلك في البيع ولا يجوز ذلك في الصرف")
        assertTrue(u.toString(), u != null && "ولا" in u)
    }
}

