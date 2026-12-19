package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.mim.AramaOlcumu.Beklenen
import tr.mehaz.app.mim.AramaOlcumu.Soru
import tr.mehaz.app.mim.AramaOlcumu.Yontem

/** Uydurma kitap ve sayfalarla (gerçek kitap yok). */
class AramaOlcumuTest {
    private fun k(kitap: String, sayfa: Int, no: Int, dil: String = "tr") =
        Tahkik.Kaynak(no, kitap, sayfa, "Eser", null, null, "alıntı metni burada yazar", null, emptyList(), elendi = no == 0, kitapDili = dil)

    @Test fun sayfaYazisi() {
        assertEquals(setOf(10), AramaOlcumu.sayfalar("10"))
        assertEquals(setOf(111, 112), AramaOlcumu.sayfalar("111-112"))
        assertEquals(setOf(73, 75), AramaOlcumu.sayfalar("73, 75"))
        assertEquals(setOf(10, 11, 12), AramaOlcumu.sayfalar(" 10–12 "))
        assertNull(AramaOlcumu.sayfalar("s.10"))
        assertNull(AramaOlcumu.sayfalar("12-10"))
        assertNull(AramaOlcumu.sayfalar(""))
        assertEquals("10–12, 15", AramaOlcumu.sayfaYazisi(setOf(15, 10, 11, 12)))
    }

    @Test fun siraVeKayip() {
        val s = Soru("Mesh müddeti?", listOf(Beklenen("kitapA", setOf(12)), Beklenen("kitapB", setOf(85))))
        val sirali = listOf(k("x", 1, 1), k("kitapB", 85, 2, "ar"), k("y", 2, 3), k("kitapA", 12, 0))
        val r = AramaOlcumu.degerlendir(s, sirali, sirali)
        assertEquals(2, r.sira)
        assertTrue(r.ilkBeste)
        assertEquals(1, r.arapca)
        assertTrue(r.kayip(false).startsWith("İlk 5"))
        val geride = (1..3).map { k("z$it", it, it) } + (1..4).map { k("w$it", it, 0) } + k("kitapA", 12, 0)
        val r2 = AramaOlcumu.degerlendir(s, geride, geride)
        assertEquals(8, r2.sira)
        assertTrue(r2.kayip(false).startsWith("Adaylarda var"))
        val r3 = AramaOlcumu.degerlendir(s, listOf(k("z", 1, 1)), listOf(k("z", 1, 1)))
        assertNull(r3.sira)
        assertTrue(r3.kayip(false).startsWith("Aday listesinde yok"))
        // Kontrol sorusu: kart seçilmemeli.
        val kontrol = Soru("Kütüphanede olmayan konu", emptyList())
        assertTrue(AramaOlcumu.degerlendir(kontrol, emptyList(), emptyList()).kayip(true).contains("doğru"))
    }

    @Test fun ozetVeEnIyi() {
        val sorular = listOf(Soru("a", listOf(Beklenen("k", setOf(1)))), Soru("b", listOf(Beklenen("k", setOf(2)))), Soru("c", emptyList()))
        val eski = listOf(AramaOlcumu.Sonuc(1, 3, 0, true), AramaOlcumu.Sonuc(null, 3, 0, false), AramaOlcumu.Sonuc(null, 2, 0, false))
        val yeni = listOf(AramaOlcumu.Sonuc(1, 3, 1, true), AramaOlcumu.Sonuc(4, 3, 1, true), AramaOlcumu.Sonuc(null, 0, 0, false))
        val oe = AramaOlcumu.ozet(sorular, eski)
        val oy = AramaOlcumu.ozet(sorular, yeni)
        assertEquals(AramaOlcumu.Ozet(1, 2, 0, 0, 1), oe)
        assertEquals(AramaOlcumu.Ozet(2, 2, 2, 1, 1), oy)
        assertEquals(Yontem.YENI, AramaOlcumu.enIyi(mapOf(Yontem.ESKI to oe, Yontem.YENI to oy)))
        // Eşitlikte eski yöntem (az değişiklik).
        assertEquals(Yontem.ESKI, AramaOlcumu.enIyi(mapOf(Yontem.SOZLUK to oe, Yontem.ESKI to oe)))
        assertNull(AramaOlcumu.enIyi(emptyMap()))
    }

    @Test fun kayitGidipGelir() {
        val l = listOf(Soru("Abdestin farzları?", listOf(Beklenen("k1", setOf(10)), Beklenen("k2", setOf(84, 85)))), Soru("kontrol", emptyList()))
        assertEquals(l, AramaOlcumu.oku(AramaOlcumu.yaz(l)))
        assertTrue(AramaOlcumu.oku("bozuk").isEmpty())
        assertTrue(AramaOlcumu.oku(null).isEmpty())
    }
}
