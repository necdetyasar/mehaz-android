package tr.mehaz.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PilTasarrufuTest {
    @Test fun tasarruftaAzCekirdekVeKisaSure() {
        assertEquals(6, PilTasarrufu.cekirdek(ModelRolu.DIL, 8, tasarruf = false))
        assertEquals(3, PilTasarrufu.cekirdek(ModelRolu.DIL, 8, tasarruf = true))
        assertEquals(4, PilTasarrufu.cekirdek(ModelRolu.ANLAM, 8, tasarruf = false))
        assertEquals(2, PilTasarrufu.cekirdek(ModelRolu.ANLAM, 8, tasarruf = true))
        assertEquals(2, PilTasarrufu.cekirdek(ModelRolu.DIL, 1, tasarruf = false))
        assertTrue(PilTasarrufu.bosSure(true) < PilTasarrufu.bosSure(false))
    }

    @Test fun harcananPil() {
        assertEquals(12L, PilOlcumu.fark(4_000_000, 3_988_200))
        assertEquals(0L, PilOlcumu.fark(4_000_000, 4_000_000))
        // İş sürerken şarja takılmış ya da telefon sayaç vermiyor.
        assertNull(PilOlcumu.fark(3_000_000, 3_100_000))
        assertNull(PilOlcumu.fark(null, 3_000_000))
        assertNull(PilOlcumu.fark(3_000_000, null))
    }
}
