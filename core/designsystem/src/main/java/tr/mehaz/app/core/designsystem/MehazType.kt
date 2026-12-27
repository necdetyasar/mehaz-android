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
    @OptIn(ExperimentalTextApi::class)
    private fun sansFlex(weight: FontWeight) = Font(
        resId = R.font.google_sans_flex,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
    )

    /** Arayüz (Latin). Değişken yazı tipi; kalınlık ekseni ağırlığa göre ayarlanır. */
    val sans: FontFamily = FontFamily(
        sansFlex(FontWeight.Normal),
        sansFlex(FontWeight.Medium),
        sansFlex(FontWeight.SemiBold),
        sansFlex(FontWeight.Bold),
    )

    /**
     * Sabit kalın dosyalar (4.2.1, K105): HyperOS değişken yazı tipinin kalınlık eksenini uygulamıyor, [sans] orada hep ince çıkıyor.
     * Kalın görünmesi şart olan yerlerde [kalin] ile kullanılır.
     */
    val sansKalin: FontFamily = FontFamily(
        Font(R.font.google_sans_flex_semibold, FontWeight.SemiBold),
        Font(R.font.google_sans_flex_bold, FontWeight.Bold),
    )

    /** Arapça metin. */
    val arabic: FontFamily = FontFamily(
        Font(R.font.amiri_regular, FontWeight.Normal),
        Font(R.font.amiri_bold, FontWeight.Bold),
    )

    /** Kur'an ve Arapça kitaplar. */
    val quran: FontFamily = FontFamily(Font(R.font.amiri_quran, FontWeight.Normal))
}

/** Her telefonda gerçekten kalın yazı ([MehazFonts.sansKalin]); kullanıcı sistem yazısını seçtiyse o korunur. */
fun TextStyle.kalin(agirlik: FontWeight = FontWeight.Bold): TextStyle =
    copy(fontFamily = if (fontFamily == MehazFonts.sans) MehazFonts.sansKalin else fontFamily, fontWeight = agirlik)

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

/** Başlık 24, bölüm 18, gövde 16, etiket 14, açıklama 12 (TASARIM.md 2). Her metin kalın değildir. */
val MehazTypography = Typography(
    displaySmall = style(T.BRAND, FontWeight.Medium, 42),
    headlineLarge = style(30, FontWeight.Medium, 38),
    headlineMedium = style(26, FontWeight.Medium, 34),
    headlineSmall = style(T.SCREEN_TITLE, FontWeight.SemiBold, 32),
    titleLarge = style(T.SCREEN_TITLE, FontWeight.SemiBold, 32),
    titleMedium = style(T.SECTION_TITLE, FontWeight.Medium, 26),
    titleSmall = style(T.LABEL, FontWeight.Medium, 20),
    bodyLarge = style(T.BODY, FontWeight.Normal, 24),
    bodyMedium = style(T.LABEL, FontWeight.Normal, 20),
    bodySmall = style(T.CAPTION, FontWeight.Normal, 16),
    labelLarge = style(T.LABEL, FontWeight.Medium, 20),
    labelMedium = style(T.NAV, FontWeight.Medium, 16),
    labelSmall = style(T.CAPTION, FontWeight.Normal, 16),
)
