package tr.mehaz.app.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeTest {
    @Test
    fun systemFollowsAndroid() {
        assertEquals(ResolvedTheme.LIGHT, AppTheme.SYSTEM.resolve(systemDark = false))
        assertEquals(ResolvedTheme.DARK, AppTheme.SYSTEM.resolve(systemDark = true))
    }

    @Test
    fun explicitThemesIgnoreSystem() {
        for (dark in listOf(false, true)) {
            assertEquals(ResolvedTheme.LIGHT, AppTheme.LIGHT.resolve(dark))
            assertEquals(ResolvedTheme.DARK, AppTheme.DARK.resolve(dark))
            assertEquals(ResolvedTheme.SEPIA, AppTheme.SEPIA.resolve(dark))
        }
    }

    @Test
    fun onlyDarkIsDark() {
        assertTrue(ResolvedTheme.DARK.isDark)
        assertFalse(ResolvedTheme.LIGHT.isDark)
        assertFalse(ResolvedTheme.SEPIA.isDark)
    }

    @Test
    fun storageKeysRoundTripAndUnknownFallsBackToSystem() {
        AppTheme.entries.forEach { assertEquals(it, AppTheme.fromStorageKey(it.storageKey)) }
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStorageKey(null))
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStorageKey("bilinmeyen"))
    }
}
