package tr.mehaz.app.domain.hifz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MushafBilgisiTest {
    @Test fun toplamlar() {
        assertEquals(114, MushafBilgisi.sureler.size)
        assertEquals(6236, MushafBilgisi.sureler.sumOf { it.ayetSayisi })
        assertEquals((1..6236).toList(), (1..30).flatMap { MushafBilgisi.cuzAraligi(it).toList() })
        assertEquals((1..6236).toList(), (1..604).flatMap { MushafBilgisi.sayfaAraligi(it).toList() })
        assertEquals((1..6236).toList(), (1..114).flatMap { MushafBilgisi.sureAraligi(it).toList() })
        assertEquals(28, MushafBilgisi.sureler.count { it.medeni })
    }

    @Test fun siraVeKonumBirebir() {
        for (i in 1..6236) {
            val (s, a) = MushafBilgisi.konum(i)
            assertEquals(i, MushafBilgisi.sira(s, a))
        }
        assertEquals(1, MushafBilgisi.sira(1, 1))
        assertEquals(8, MushafBilgisi.sira(2, 1))
        assertEquals(262, MushafBilgisi.sira(2, 255))
        assertEquals(6236, MushafBilgisi.sira(114, 6))
        assertFalse(MushafBilgisi.gecerliMi(2, 287))
        assertFalse(MushafBilgisi.gecerliMi(115, 1))
        assertTrue(MushafBilgisi.gecerliMi(9, 129))
    }

    /** Bilinen başlangıçlar (Medine Mushafı, 604 sayfa). */
    @Test fun bilinenCuzVeSayfalar() {
        assertEquals(MushafBilgisi.sira(2, 142), MushafBilgisi.cuzAraligi(2).first)
        assertEquals(MushafBilgisi.sira(2, 253), MushafBilgisi.cuzAraligi(3).first)
        assertEquals(MushafBilgisi.sira(78, 1), MushafBilgisi.cuzAraligi(30).first)
        assertEquals(1..7, MushafBilgisi.sayfaAraligi(1))
        assertEquals(MushafBilgisi.sira(2, 1)..MushafBilgisi.sira(2, 5), MushafBilgisi.sayfaAraligi(2))
        assertEquals(42, MushafBilgisi.sayfasi(MushafBilgisi.sira(2, 255)))
        assertEquals(3, MushafBilgisi.cuzu(MushafBilgisi.sira(2, 255)))
        assertEquals(MushafBilgisi.sira(112, 1)..6236, MushafBilgisi.sayfaAraligi(604))
        assertEquals(1, MushafBilgisi.cuzu(1))
        assertEquals(30, MushafBilgisi.cuzu(6236))
    }

    @Test fun adlar() {
        assertEquals("Fâtiha", MushafBilgisi.sure(1).turkceAd)
        assertEquals("Bakara", MushafBilgisi.sure(2).turkceAd)
        assertEquals("البقرة", MushafBilgisi.sure(2).arapcaAd)
        assertEquals("Nâs", MushafBilgisi.sure(114).turkceAd)
        assertTrue(MushafBilgisi.sure(2).medeni)
        assertFalse(MushafBilgisi.sure(1).medeni)
        assertEquals(286, MushafBilgisi.sure(2).ayetSayisi)
    }
}
