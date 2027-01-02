package tr.mehaz.app.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Kotlin tokenları docs/02_TASARIM/DESIGN_TOKENS.json ile birebir aynı mı? */
class MehazTokensParityTest {

    private val json: String by lazy {
        val path = System.getProperty("mehaz.tokens") ?: error("mehaz.tokens tanımlı değil")
        File(path).readText()
    }

    /** "themes" içindeki bir temanın { ... } bloğundaki "ad": "#RRGGBB" çiftleri. */
    private fun themeColors(name: String): Map<String, Long> {
        val start = json.indexOf("\"$name\": {", json.indexOf("\"themes\""))
        assertTrue("JSON'da tema yok: $name", start >= 0)
        val block = json.substring(start, json.indexOf('}', start))
        return Regex("\"(\\w+)\":\\s*\"#([0-9A-Fa-f]{6})\"").findAll(block)
            .associate { it.groupValues[1] to it.groupValues[2].toLong(16) }
    }

    private fun check(name: String, tokens: ThemeTokens) {
        val expected = themeColors(name)
        assertEquals("$name: renk adları", expected.keys, tokens.asMap().keys)
        expected.forEach { (key, value) ->
            assertEquals("$name.$key", value, tokens.asMap().getValue(key))
        }
    }

    @Test fun light() = check("light", MehazTokens.light)
    @Test fun dark() = check("dark", MehazTokens.dark)
    @Test fun sepia() = check("sepia", MehazTokens.sepia)

    @Test
    fun layoutValues() {
        fun int(key: String) = Regex("\"$key\":\\s*(\\d+)").find(json)!!.groupValues[1].toInt()
        assertEquals(int("navigationHeightDp"), MehazTokens.Layout.NAV_HEIGHT)
        assertEquals(int("navOuterHorizontalDp"), MehazTokens.Layout.NAV_OUTER_HORIZONTAL)
        assertEquals(int("navBottomMarginDp"), MehazTokens.Layout.NAV_BOTTOM_MARGIN)
        assertEquals(int("navInnerPaddingDp"), MehazTokens.Layout.NAV_INNER_PADDING)
        assertEquals(int("touchMinDp"), MehazTokens.Layout.TOUCH_MIN)
        assertEquals(int("screenTitle"), MehazTokens.TypeSp.SCREEN_TITLE)
        assertEquals(int("sectionTitle"), MehazTokens.TypeSp.SECTION_TITLE)
        assertEquals(int("body"), MehazTokens.TypeSp.BODY)
        assertEquals(int("caption"), MehazTokens.TypeSp.CAPTION)
        assertEquals(int("card"), MehazTokens.Radius.CARD)
        assertEquals(int("menu"), MehazTokens.Radius.MENU)
        assertEquals(int("sheet"), MehazTokens.Radius.SHEET)
    }

    @Test
    fun coverValues() {
        val start = json.indexOf("\"categoryCovers\"")
        val block = json.substring(start, json.indexOf('}', start))
        val expected = Regex("\"(cat-\\d+)\":\\s*\"#([0-9A-Fa-f]{6})\"").findAll(block)
            .associate { it.groupValues[1] to it.groupValues[2].toLong(16) }
        assertEquals(13, expected.size)
        assertEquals(expected, MehazTokens.Cover.categoryColors)
        fun hex(key: String) = Regex("\"$key\":\\s*\"#([0-9A-Fa-f]{6})\"").find(json)!!.groupValues[1].toLong(16)
        assertEquals(hex("coverText"), MehazTokens.Cover.TEXT)
        assertEquals(hex("coverBorder"), MehazTokens.Cover.BORDER)
    }

    @Test
    fun glassValues() {
        fun num(key: String) = Regex("\"$key\":\\s*([0-9.]+)").find(json)!!.groupValues[1].toFloat()
        assertEquals(num("blurRadiusDp"), MehazTokens.Glass.BLUR_RADIUS_DP.toFloat(), 0f)
        assertEquals(num("tintAlphaLight"), MehazTokens.Glass.TINT_ALPHA_LIGHT, 0f)
        assertEquals(num("tintAlphaDark"), MehazTokens.Glass.TINT_ALPHA_DARK, 0f)
        assertEquals(num("tintAlphaSepia"), MehazTokens.Glass.TINT_ALPHA_SEPIA, 0f)
        assertEquals(num("tintAlphaDense"), MehazTokens.Glass.TINT_ALPHA_DENSE, 0f)
        assertEquals(num("saturation"), MehazTokens.Glass.SATURATION, 0f)
        assertEquals(num("strokeAlphaLight"), MehazTokens.Glass.STROKE_ALPHA_LIGHT, 0f)
        assertEquals(num("strokeAlphaDark"), MehazTokens.Glass.STROKE_ALPHA_DARK, 0f)
        assertEquals(num("strokeDp"), MehazTokens.Glass.STROKE_DP.toFloat(), 0f)
        assertEquals(num("shadowElevationDp"), MehazTokens.Glass.SHADOW_DP.toFloat(), 0f)
        assertEquals(MehazTokens.Glass.TINT_ALPHA_LIGHT, ResolvedTheme.LIGHT.glassTintAlpha, 0f)
        assertEquals(MehazTokens.Glass.TINT_ALPHA_DARK, ResolvedTheme.DARK.glassTintAlpha, 0f)
        assertEquals(MehazTokens.Glass.TINT_ALPHA_SEPIA, ResolvedTheme.SEPIA.glassTintAlpha, 0f)
    }

    @Test
    fun motionValues() {
        // Yalnız "motionMs" bloğunda ara ("sheet" radiiDp'de de geçiyor).
        val block = json.substring(json.indexOf("\"motionMs\""))
        fun int(key: String) = Regex("\"$key\":\\s*(\\d+)").find(block)!!.groupValues[1].toInt()
        assertEquals(int("micro"), MehazTokens.MotionMs.MICRO)
        assertEquals(int("screen"), MehazTokens.MotionMs.SCREEN)
        assertEquals(int("sheet"), MehazTokens.MotionMs.SHEET)
        assertEquals(int("indicator"), MehazTokens.MotionMs.INDICATOR)
    }
}
