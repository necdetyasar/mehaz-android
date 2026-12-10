package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MainDestinationTest {
    @Test
    fun v1HasFourTabsInOrder() {
        assertEquals(
            listOf("Ara", "Araştır", "Kütüphane", "Menü"),
            MainDestination.visible(hifzEnabled = false).map { it.label },
        )
    }

    @Test
    fun hifzEnabledGivesFiveTabsInOrder() {
        assertEquals(
            listOf("Ara", "Araştır", "Hıfz", "Kütüphane", "Menü"),
            MainDestination.visible(hifzEnabled = true).map { it.label },
        )
    }

    @Test
    fun appStartsOnAraAndUnknownRouteFallsBackToAra() {
        assertEquals(MainDestination.ARA, MainDestination.START)
        assertEquals(MainDestination.ARA, MainDestination.fromRoute("yok"))
        assertEquals(MainDestination.MENU, MainDestination.fromRoute("menu"))
    }
}
