package tr.mehaz.app.kutuphane

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HaftalikYedekTest {
    private val gun = 24L * 60 * 60 * 1000
    private val simdi = 1000 * gun

    @Test fun haftadaBirVeGundeBirDeneme() {
        assertTrue(HaftalikYedek.vakti(simdi, 0, 0))
        assertFalse(HaftalikYedek.vakti(simdi, simdi - 6 * gun, simdi - 6 * gun))
        assertTrue(HaftalikYedek.vakti(simdi, simdi - 7 * gun, simdi - 7 * gun))
        assertFalse(HaftalikYedek.vakti(simdi, simdi - 9 * gun, simdi - gun / 2))
        // Telefonun saati geri alınmışsa yedek durmaz.
        assertTrue(HaftalikYedek.vakti(simdi, simdi + gun, simdi + gun))
    }

    @Test fun yalnizEskiHaftaliklarSilinir() {
        val l = listOf("Mehaz-haftalik-2026-12-01.zip", "Mehaz-haftalik-2026-12-29.zip", "Mehaz-haftalik-2026-12-08.zip", "aile.zip", "Mehaz-haftalik-2026-12-15.zip", "Mehaz-haftalik-2026-12-22.zip", "Mehaz-haftalik-2026-11-01.yarim", "Mehaz-2020-01-01.zip")
        assertEquals(listOf("Mehaz-haftalik-2026-12-01.zip"), HaftalikYedek.fazlalar(l.map { it to it }))
        assertTrue(HaftalikYedek.fazlalar(l.take(3).map { it to it }).isEmpty())
    }
}
