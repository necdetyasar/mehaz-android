package tr.mehaz.app.dizin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.anlam.AnlamDurumu
import tr.mehaz.app.kutuphane.DizinDurumu

class DizinlerTest {
    @Test fun once_lafizDiziniGosterilir() {
        val (m, h, t) = Dizinler.ozet(DizinDurumu.Hazirlaniyor(1200, 10644), AnlamDurumu.Hazirlaniyor(10, 10644))
        assertEquals("Arama dizini: 1.200 / 10.644 sayfa", m)
        assertEquals(1200, h)
        assertEquals(10644, t)
    }

    @Test fun anlamDiziniHizlaGosterilir() {
        val (m, h, _) = Dizinler.ozet(DizinDurumu.Hazir(10644), AnlamDurumu.Hazirlaniyor(574, 10644, dakikada = 35.0))
        assertEquals(574, h)
        assertTrue(m, m.startsWith("Anlam dizini: 574 / 10.644 sayfa · dakikada 35 sayfa · ~4 sa"))
    }

    @Test fun bekleyenSebebiyle() {
        val (m, _, _) = Dizinler.ozet(DizinDurumu.Hazir(10), AnlamDurumu.Bekliyor("telefon ısındı, soğuyunca sürer", 3, 10))
        assertEquals("Anlam dizini bekliyor: telefon ısındı, soğuyunca sürer (3 / 10)", m)
    }

    /** 1.23.0: uzun sayfada sayfa içi ilerleme bildirimde de görünür (donmuş sanılmasın). */
    @Test fun sayfaIciIlerlemeGorunur() {
        val (m, _, _) = Dizinler.ozet(DizinDurumu.Hazir(115), AnlamDurumu.Hazirlaniyor(103, 115, sayfaIci = "bu sayfa 14/40 parça"))
        assertEquals("Anlam dizini: 103 / 115 sayfa · bu sayfa 14/40 parça", m)
    }

    /** 1.23.0 (K64): "Başlat" beklenirken kelime dizini çalışıyor sayılmaz; anlam tarafı sebebini gösterir. */
    @Test fun baslatBeklenirkenSebepGorunur() {
        val (m, h, t) = Dizinler.ozet(DizinDurumu.BaslatBekliyor(0, 50), AnlamDurumu.Bekliyor(tr.mehaz.app.anlam.AnlamDizinleyici.BASLAT_BEKLIYOR, 0, 50, kalici = true))
        assertEquals("Anlam dizini bekliyor: Başlat'a basınca hazırlanır (0 / 50)", m)
        assertEquals(0, h)
        assertEquals(50, t)
    }

    @Test fun hizMetni() {
        assertNull(AnlamDurumu.Hazirlaniyor(1, 10).hizMetni())
        assertEquals("dakikada 20 sayfa · ~30 dk kaldı", AnlamDurumu.Hazirlaniyor(400, 1000, 20.0).hizMetni())
        assertEquals("dakikada 20 sayfa · 1 dk'dan az kaldı", AnlamDurumu.Hazirlaniyor(995, 1000, 20.0).hizMetni())
        assertEquals("dakikada 22 sayfa · ~7 sa 46 dk kaldı", AnlamDurumu.Hazirlaniyor(574, 10644, 21.6).hizMetni())
    }
}
