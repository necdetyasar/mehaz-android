package tr.mehaz.app.kutuphane

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PilOlcumuTest {
    @Test fun harcananPil() {
        assertEquals(12L, PilOlcumu.fark(4_000_000, 3_988_200))
        assertEquals(0L, PilOlcumu.fark(4_000_000, 4_000_000))
        // İş sürerken şarja takılmış ya da telefon sayaç vermiyor.
        assertNull(PilOlcumu.fark(3_000_000, 3_100_000))
        assertNull(PilOlcumu.fark(null, 3_000_000))
        assertNull(PilOlcumu.fark(3_000_000, null))
    }
}
