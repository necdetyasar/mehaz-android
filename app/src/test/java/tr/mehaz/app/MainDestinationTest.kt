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
        // Eski "ara" ve K42 ile kalkan "hifz" yolu Araştır'a düşer.
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("ara"))
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("hifz"))
        // K60: Müzakere Araştır oldu, Menü yerini Ayarlar'a bıraktı.
        assertEquals(MainDestination.ARASTIR, MainDestination.fromRoute("mim"))
        assertEquals(MainDestination.AYARLAR, MainDestination.fromRoute("menu"))
        assertEquals(MainDestination.DEFTERIM, MainDestination.fromRoute("defterim"))
    }

    /** 0.5.3'te alt çubuk 3 sekmeyi reddettiği için uygulama açılışta çöktü; bu test aynı hatayı yakalar. */
    @Test
    fun dockAcceptsVisibleTabCount() {
        assertTrue(MainDestination.visible.size in MehazDock.SUPPORTED_TAB_COUNTS)
    }
}
