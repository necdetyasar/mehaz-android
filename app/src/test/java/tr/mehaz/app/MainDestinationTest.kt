package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MainDestinationTest {
    @Test
    fun v1HasThreeTabsInOrder() {
        assertEquals(
            listOf("Araştır", "Kütüphane", "Menü"),
            MainDestination.visible(hifzEnabled = false).map { it.label },
        )
    }

    @Test
    fun hifzEnabledGivesFourTabsInOrder() {
        assertEquals(
            listOf("Araştır", "Hıfz", "Kütüphane", "Menü"),
            MainDestination.visible(hifzEnabled = true).map { it.label },
        )
    }

    @Test
    fun appStartsOnArastirAndUnknownRouteFallsBackToArastir() {
        assertEquals(MainDestination.ARASTIR, MainDestination.START)
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("yok"))
        // Eski "ara" yolu (birleşmeden önce kaydedilmiş durum) Araştır'a düşer.
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("ara"))
        assertEquals(MainDestination.MENU, MainDestination.fromRoute("menu"))
    }
}
