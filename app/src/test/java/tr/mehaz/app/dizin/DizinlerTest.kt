package tr.mehaz.app.dizin

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.kutuphane.DizinDurumu
import tr.mehaz.app.model.TaramaDurumu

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

    @Test
    fun taramaKelimeDizinindenSonraGorunur() {
        val t = TaramaDurumu.Suruyor("model", 100, 2000, null)
        assertEquals("Arama dizini: 1 / 2 sayfa", Dizinler.ozet(DizinDurumu.Hazirlaniyor(1, 2), t).first)
        assertEquals(Triple("100 / 2.000 sayfa · %5", 100, 2000), Dizinler.ozet(DizinDurumu.Hazir(5), t))
        // Kelime dizini bitmişken süren iş "dizin" diye görünmez (3.2.1).
        assertEquals("Sor için kitaplar taranıyor", Dizinler.baslik(DizinDurumu.Hazir(5), t))
        assertEquals("Arama dizini hazırlanıyor", Dizinler.baslik(DizinDurumu.Hazirlaniyor(1, 2), t))
        assertEquals("Tarama bekliyor: Pil az", Dizinler.ozet(DizinDurumu.Hazir(5), TaramaDurumu.Bekliyor("Pil az", 1, 2)).first)
    }
}
