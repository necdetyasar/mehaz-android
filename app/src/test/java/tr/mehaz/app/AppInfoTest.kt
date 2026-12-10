package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AppInfoTest {
    @Test
    fun appNameIsMehaz() {
        assertEquals("Me'haz", AppInfo.NAME)
    }

    @Test
    fun versionTextShowsNameAndCode() {
        assertEquals("Sürüm 0.1.0 (1)", AppInfo.versionText("0.1.0", 1))
    }
}
