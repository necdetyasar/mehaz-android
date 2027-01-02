package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisIstekTest {
    @Test fun secilenYaziTekSatirOlur() {
        assertEquals(DisIstek(DisIstek.Tur.BUL, "ameller niyetlere göredir"), DisIstek.coz("BUL", "  ameller\n\tniyetlere  göredir "))
        assertEquals(200, DisIstek.coz("BUL", "a".repeat(5000))!!.metin.length)
        assertEquals("", DisIstek.coz("BUL", null)!!.metin)
    }

    /** Dışa açık ekrana başka uygulama da istek gönderebilir. */
    @Test fun baskaUygulamaSoruSoramaz() {
        assertEquals(DisIstek(DisIstek.Tur.SOR, ""), DisIstek.coz("SOR", "gönderilmesin"))
        assertNull(DisIstek.coz("SIL", "x"))
        assertNull(DisIstek.coz(null, null))
    }
}
