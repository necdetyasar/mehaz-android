package tr.mehaz.app.dizin

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.kutuphane.DizinDurumu

class DizinlerTest {
    @Test
    fun kelimeDiziniIlerlemesiBildirimdeGorunur() {
        val (m, h, t) = Dizinler.ozet(DizinDurumu.Hazirlaniyor(1200, 10644))
        assertEquals("Arama dizini: 1.200 / 10.644 sayfa", m)
        assertEquals(1200, h)
        assertEquals(10644, t)
    }

    @Test
    fun hazirlanmiyorsaGenelMetin() {
        val (m, h, t) = Dizinler.ozet(DizinDurumu.Bilinmiyor)
        assertEquals("Dizin hazırlanıyor…", m)
        assertEquals(0, h)
        assertEquals(0, t)
    }
}
