package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MainDestinationTest {
    @Test
    fun dortSekmeSirasiyla() {
        assertEquals(listOf("Araştır", "Kütüphane", "Defterim", "Ayarlar"), MainDestination.visible.map { it.label })
    }

    @Test
    fun appStartsOnArastirAndUnknownRouteFallsBackToArastir() {
        assertEquals(MainDestination.ARASTIR, MainDestination.START)
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("yok"))
        // Bilinmeyen yol Araştır'a düşer.
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("ara"))
        // K60: Menü yerini Ayarlar'a bıraktı.
        assertEquals(MainDestination.AYARLAR, MainDestination.fromRoute("menu"))
        assertEquals(MainDestination.DEFTERIM, MainDestination.fromRoute("defterim"))
    }
}
