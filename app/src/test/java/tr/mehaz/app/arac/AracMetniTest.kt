package tr.mehaz.app.arac

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.kitap.KitapKaydi

class AracMetniTest {
    private fun b(ad: String) = Ezber.Bolum(ad, ad, null, null, null, null, null, null, 10, null, "")
    private fun k(id: String, konum: Int?, zaman: Long?, arsiv: Long? = null) =
        KitapKaydi(id, "Kitap $id", null, null, "tr", null, null, null, 200, 1, 200, 1, konum, konum?.minus(1), zaman, arsivlenme = arsiv)

    @Test fun ezberSatiri() {
        assertNull(AracMetni.ezber(Ezber.Gun(emptyList(), emptyList(), 0), true, 10))
        assertEquals("Bugün iş yok", AracMetni.ezber(Ezber.Gun(emptyList(), emptyList(), 0), false, 10)!!.baslik)
        val s = AracMetni.ezber(Ezber.Gun(listOf(b("Örnek 1"), b("Örnek 2")), emptyList(), 0), false, 10)!!
        assertEquals("Örnek 1 +1", s.baslik)
        assertEquals(true, s.alt!!.startsWith("Yeni ders · yaklaşık"))
    }

    @Test fun sonAcilanKitap() {
        assertNull(AracMetni.kitap(listOf(k("a", null, null))))
        val (id, s) = AracMetni.kitap(listOf(k("a", 20, 5), k("b", 100, 9), k("c", 3, 20, arsiv = 21)))!!
        assertEquals("b", id)
        assertEquals("Kitap b", s.baslik)
        assertEquals(true, s.alt!!.startsWith("s. 100 · %"))
    }
}
