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
        assertEquals(int("sheet"), MehazTokens.Radius.SHEET)
    }
}
