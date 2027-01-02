package tr.mehaz.app.core.designsystem

/**
 * docs/02_TASARIM/DESIGN_TOKENS.json değerleri. Renkler 0xRRGGBB.
 * Belgeyle eşliği birim test denetler (MehazTokensParityTest); değiştirirken ikisini birlikte değiştirin.
 */
data class ThemeTokens(
    val background: Long,
    val surface: Long,
    val surfaceRaised: Long,
    val surfaceDeep: Long,
    val text: Long,
    val secondary: Long,
    val primary: Long,
    val onPrimary: Long,
    val accent: Long,
    val onAccent: Long,
    val border: Long,
    val selected: Long,
    val success: Long,
    val warning: Long,
    val error: Long,
    val glassTint: Long,
) {
    /** JSON'daki adlarla aynı sırada; eşlik testi için. */
    fun asMap(): Map<String, Long> = linkedMapOf(
        "background" to background, "surface" to surface, "surfaceRaised" to surfaceRaised,
        "surfaceDeep" to surfaceDeep, "text" to text, "secondary" to secondary,
        "primary" to primary, "onPrimary" to onPrimary, "accent" to accent,
        "onAccent" to onAccent, "border" to border, "selected" to selected,
        "success" to success, "warning" to warning, "error" to error, "glassTint" to glassTint,
    )
}

object MehazTokens {
    val light = ThemeTokens(
        background = 0xF1F1ED, surface = 0xFFFFFF, surfaceRaised = 0xEEF2EB, surfaceDeep = 0xE1E9DF,
        text = 0x202820, secondary = 0x526359, primary = 0x1B4332, onPrimary = 0xFFFFFF,
        accent = 0xB89B5E, onAccent = 0x202820, border = 0xD9E0D6, selected = 0xDFEADB,
        success = 0x236344, warning = 0x875714, error = 0xB3383A, glassTint = 0xFAFBF8,
    )
    val dark = ThemeTokens(
        background = 0x0B2017, surface = 0x142C20, surfaceRaised = 0x1E382A, surfaceDeep = 0x10271D,
        text = 0xF1F3EF, secondary = 0xB1C6B7, primary = 0x81B29A, onPrimary = 0x10271D,
        accent = 0xD4B978, onAccent = 0x142C20, border = 0x40584A, selected = 0x2A3F2C,
        success = 0x81B29A, warning = 0xE4B775, error = 0xFF7B78, glassTint = 0x11241B,
    )
    val sepia = ThemeTokens(
        background = 0xF2E7D5, surface = 0xF6ECD9, surfaceRaised = 0xE9DCC5, surfaceDeep = 0xE3D4B8,
        text = 0x493827, secondary = 0x725A41, primary = 0x5A5131, onPrimary = 0xFFFFFF,
        accent = 0xA48244, onAccent = 0x302418, border = 0xD1BE9F, selected = 0xE6D7BA,
        success = 0x385F37, warning = 0x855418, error = 0x963A35, glassTint = 0xFBF4E6,
    )

    object Space {
        const val XS = 4; const val S = 8; const val M = 12; const val L = 16
        const val XL = 20; const val XXL = 24; const val XXXL = 32
    }

    object Radius {
        const val FIELD = 16; const val CARD = 22; const val MENU = 26
        const val SHEET = 28; const val COVER = 6
    }

    object TypeSp {
        const val BRAND = 34; const val SCREEN_TITLE = 24; const val SECTION_TITLE = 18
        const val BODY = 16; const val LABEL = 14; const val CAPTION = 12; const val NAV = 12
    }

    object Layout {
        const val SCREEN_EDGE = 16; const val CARD_GAP = 12; const val TOUCH_MIN = 48
        const val NAV_HEIGHT = 56; const val NAV_OUTER_HORIZONTAL = 12; const val NAV_BOTTOM_MARGIN = 8
        const val NAV_INNER_PADDING = 4; const val NAV_ICON = 24
    }

    /** Cam (TASARIM.md 5, DESIGN_TOKENS.json "glass"). */
    object Glass {
        const val BLUR_RADIUS_DP = 22
        const val TINT_ALPHA_LIGHT = 0.56f
        const val TINT_ALPHA_DARK = 0.56f
        const val TINT_ALPHA_SEPIA = 0.60f
        /** Uzun yazı taşıyan cam (panel, pencere): arkası yazıya karışmasın. */
        const val TINT_ALPHA_DENSE = 0.84f
        /** Arkadaki renkler canlı kalsın diye doygunluk çarpanı. */
        const val SATURATION = 1.7f
        /** İnce kenar ve ayraç: yazı renginin (koyuda beyazın) saydamlığı. */
        const val STROKE_ALPHA_LIGHT = 0.13f
        const val STROKE_ALPHA_DARK = 0.15f
        const val STROKE_DP = 1
        const val SHADOW_DP = 6
    }

    /** Kapak (TASARIM.md 7, DESIGN_TOKENS.json "categoryCovers", "coverText", "coverBorder"). */
    object Cover {
        const val TEXT = 0xF5E9C9L
        const val BORDER = 0xD4B978L

        /** İlim dalı kimliği → cilt rengi (taxonomy.json coverColor ile aynı). */
        val categoryColors: Map<String, Long> = linkedMapOf(
            "cat-01" to 0x173D2AL, "cat-02" to 0x174D4BL, "cat-03" to 0x213B59L, "cat-04" to 0x652E35L,
            "cat-05" to 0x453653L, "cat-06" to 0x79602DL, "cat-07" to 0x59493BL, "cat-08" to 0x455B38L,
            "cat-09" to 0x3C465FL, "cat-10" to 0x354D49L, "cat-11" to 0x514039L, "cat-12" to 0x3A3D40L,
            "cat-13" to 0x2F5A4AL,
        )
    }

    object MotionMs {
        const val MICRO = 180; const val SCREEN = 260; const val SHEET = 280; const val INDICATOR = 200
    }
}
