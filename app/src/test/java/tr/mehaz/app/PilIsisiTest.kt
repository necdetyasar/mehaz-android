package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pil ısısının derecesi ve rengi (3.3.1, K86). */
class PilIsisiTest {
    @Test fun derece_onda_birden_yuvarlanir() {
        assertEquals(34, PilIsisi.derece(340))
        assertEquals(35, PilIsisi.derece(345))
        assertEquals(34, PilIsisi.derece(344))
    }

    @Test fun olculemeyen_deger_gosterilmez() {
        assertNull(PilIsisi.derece(0))
        assertNull(PilIsisi.derece(Int.MIN_VALUE))
        assertNull(PilIsisi.derece(5000))
    }

    @Test fun renk_sinirlari() {
        assertEquals(IsiDurumu.SERIN, IsiDurumu.of(38))
        assertEquals(IsiDurumu.ILIK, IsiDurumu.of(39))
        assertEquals(IsiDurumu.ILIK, IsiDurumu.of(42))
        assertEquals(IsiDurumu.SICAK, IsiDurumu.of(43))
    }
}
