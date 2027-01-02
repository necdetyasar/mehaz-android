package tr.mehaz.app.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Yazı tipleri: resmî tam dosyalar (google/fonts), OFL; lisans metinleri assets/lisanslar. */
object MehazFonts {
    /**
     * Arayüz (Latin). Kalınlar ayrı sabit dosyadır (4.2.1, K105): HyperOS değişken yazı tipinin kalınlık eksenini uygulamaz,
     * tek dosyayla her yazı ince çıkardı. Orta ağırlık 4.3.1'de eklendi (K107).
     */
    @OptIn(ExperimentalTextApi::class)
    val sans: FontFamily = FontFamily(
        Font(R.font.google_sans_flex, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Normal.weight))),
        Font(R.font.google_sans_flex_medium, FontWeight.Medium),
        Font(R.font.google_sans_flex_semibold, FontWeight.SemiBold),
        Font(R.font.google_sans_flex_bold, FontWeight.Bold),
    )

    /** Arapça metin. */
    val arabic: FontFamily = FontFamily(
        Font(R.font.amiri_regular, FontWeight.Normal),
        Font(R.font.amiri_bold, FontWeight.Bold),
    )
}

fun TextStyle.kalin(agirlik: FontWeight = FontWeight.Medium): TextStyle = copy(fontWeight = agirlik)

/**
 * 2.0.0 (K69, kullanıcı: "yazılar Claude'daki gibi daha okunaklı"): bütün arayüz yazıları tasarım ölçüsünün
 * ~%12 büyüğü (gövde 16 → 18, etiket 14 → 15,7). Tokenlar (DESIGN_TOKENS.json) değişmedi; oran tek yerde.
 */
const val YAZI_OLCEGI = 1.12f

private fun style(sizeSp: Int, weight: FontWeight, lineHeightSp: Int) = TextStyle(
    fontFamily = MehazFonts.sans,
    fontWeight = weight,
    fontSize = (sizeSp * YAZI_OLCEGI).sp,
    lineHeight = (lineHeightSp * YAZI_OLCEGI).sp,
)

private val T = MehazTokens.TypeSp

/** Başlık 24, bölüm 18, gövde 16, etiket 14, açıklama 12 (TASARIM.md 2). Başlık ve etiketler orta, gövde ince (K107). */
val MehazTypography = Typography(
    displaySmall = style(T.BRAND, FontWeight.SemiBold, 42),
    headlineLarge = style(30, FontWeight.Medium, 38),
    headlineMedium = style(26, FontWeight.Medium, 34),
    headlineSmall = style(T.SCREEN_TITLE, FontWeight.Medium, 32),
    titleLarge = style(T.SCREEN_TITLE, FontWeight.Medium, 32),
    titleMedium = style(T.SECTION_TITLE, FontWeight.Medium, 26),
    titleSmall = style(T.LABEL, FontWeight.Normal, 20),
    bodyLarge = style(T.BODY, FontWeight.Normal, 24),
    bodyMedium = style(T.LABEL, FontWeight.Normal, 20),
    bodySmall = style(T.CAPTION, FontWeight.Normal, 16),
    labelLarge = style(T.LABEL, FontWeight.Medium, 20),
    labelMedium = style(T.NAV, FontWeight.Medium, 16),
    labelSmall = style(T.CAPTION, FontWeight.Normal, 16),
)
