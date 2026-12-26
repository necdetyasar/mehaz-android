package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.designsystem.MehazDock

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

    /** 0.5.3'te alt çubuk 3 sekmeyi reddettiği için uygulama açılışta çöktü; bu test aynı hatayı yakalar. */
    @Test
    fun dockAcceptsVisibleTabCount() {
        assertTrue(MainDestination.visible.size in MehazDock.SUPPORTED_TAB_COUNTS)
    }
}
