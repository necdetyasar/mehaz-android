package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GlassPolicyTest {
    private val none = 0 // THERMAL_STATUS_NONE
    private val light = 1 // THERMAL_STATUS_LIGHT
    private val moderate = 2 // THERMAL_STATUS_MODERATE

    @Test
    fun glassOnWhenNothingBlocks() {
        assertEquals(GlassBlocker.NONE, GlassPolicy.blocker(true, false, none))
        assertEquals(GlassBlocker.NONE, GlassPolicy.blocker(true, false, light))
    }

    @Test
    fun userChoiceWins() {
        assertEquals(GlassBlocker.USER_OFF, GlassPolicy.blocker(false, true, moderate))
        assertNull(GlassPolicy.explanation(GlassBlocker.USER_OFF))
    }

    @Test
    fun powerSaveAndHeatTurnGlassOff() {
        assertEquals(GlassBlocker.POWER_SAVE, GlassPolicy.blocker(true, true, none))
        assertEquals(GlassBlocker.THERMAL, GlassPolicy.blocker(true, false, moderate))
        assertNotNull(GlassPolicy.explanation(GlassBlocker.POWER_SAVE))
        assertNotNull(GlassPolicy.explanation(GlassBlocker.THERMAL))
    }
}
