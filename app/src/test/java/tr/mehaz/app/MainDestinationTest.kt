package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.designsystem.MehazDock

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
    fun hifzSekmesiAcik() {
        assertTrue(MainDestination.HIFZ_ACIK)
    }

    @Test
    fun appStartsOnArastirAndUnknownRouteFallsBackToArastir() {
        assertEquals(MainDestination.ARASTIR, MainDestination.START)
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("yok"))
        // Eski "ara" yolu (birleşmeden önce kaydedilmiş durum) Araştır'a düşer.
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("ara"))
        assertEquals(MainDestination.MENU, MainDestination.fromRoute("menu"))
    }

    /** 0.5.3'te alt çubuk 3 sekmeyi reddettiği için uygulama açılışta çöktü; bu test aynı hatayı yakalar. */
    @Test
    fun dockAcceptsEveryVisibleTabCount() {
        for (hifz in listOf(false, true)) {
            val count = MainDestination.visible(hifzEnabled = hifz).size
            assertTrue("hifz=$hifz, $count sekme", count in MehazDock.SUPPORTED_TAB_COUNTS)
        }
    }
}
