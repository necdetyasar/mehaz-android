package tr.mehaz.app.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Kullanıcının seçtiği uygulama teması. Android dinamik rengi kullanılmaz. */
enum class AppTheme(val storageKey: String) {
    SYSTEM("sistem"), LIGHT("acik"), DARK("koyu"), SEPIA("sepya");

    companion object {
        fun fromStorageKey(key: String?): AppTheme = entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

/** Sistem teması çözülmüş hâli. */
enum class ResolvedTheme(val tokens: ThemeTokens, val isDark: Boolean, val glassTintAlpha: Float) {
    LIGHT(MehazTokens.light, false, MehazTokens.Glass.TINT_ALPHA_LIGHT),
    DARK(MehazTokens.dark, true, MehazTokens.Glass.TINT_ALPHA_DARK),
    SEPIA(MehazTokens.sepia, false, MehazTokens.Glass.TINT_ALPHA_SEPIA),
}

fun AppTheme.resolve(systemDark: Boolean): ResolvedTheme = when (this) {
    AppTheme.LIGHT -> ResolvedTheme.LIGHT
    AppTheme.DARK -> ResolvedTheme.DARK
    AppTheme.SEPIA -> ResolvedTheme.SEPIA
    AppTheme.SYSTEM -> if (systemDark) ResolvedTheme.DARK else ResolvedTheme.LIGHT
}

internal fun Long.toColor(): Color = Color(0xFF000000L or this)

/** Material renk şemasında karşılığı olmayan Me'haz renkleri. */
@Immutable
data class MehazExtraColors(
    val accent: Color,
    val onAccent: Color,
    val border: Color,
    val selected: Color,
    val success: Color,
    val warning: Color,
    val glassTint: Color,
    /** Cam renk örtüsünün saydamlığı ([MehazTokens.Glass]). */
    val glassTintAlpha: Float,
    /** Camın ve kartın ince kenarı, satır ayraçları. */
    val hairline: Color,
    val isDark: Boolean,
) {
    /** Altın renkli yazı: açık zeminlerde [accent] okunmaz, koyu altın kullanılır (TASARIM.md 2). */
    val altinYazi: Color get() = if (isDark) accent else warning
}

val LocalMehazColors = staticCompositionLocalOf {
    MehazTokens.light.toExtraColors(isDark = false, glassTintAlpha = MehazTokens.Glass.TINT_ALPHA_LIGHT)
}

internal fun ThemeTokens.toExtraColors(isDark: Boolean, glassTintAlpha: Float) = MehazExtraColors(
    accent = accent.toColor(), onAccent = onAccent.toColor(), border = border.toColor(),
    selected = selected.toColor(), success = success.toColor(), warning = warning.toColor(),
    glassTint = glassTint.toColor(), glassTintAlpha = glassTintAlpha, isDark = isDark,
    hairline = if (isDark) Color.White.copy(alpha = MehazTokens.Glass.STROKE_ALPHA_DARK) else text.toColor().copy(alpha = MehazTokens.Glass.STROKE_ALPHA_LIGHT),
)

internal fun ThemeTokens.toColorScheme(isDark: Boolean): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    val c = { v: Long -> v.toColor() }
    return base.copy(
        primary = c(primary), onPrimary = c(onPrimary),
        primaryContainer = c(selected), onPrimaryContainer = c(text),
        secondary = c(primary), onSecondary = c(onPrimary),
        secondaryContainer = c(selected), onSecondaryContainer = c(text),
        tertiary = c(accent), onTertiary = c(onAccent),
        background = c(background), onBackground = c(text),
        surface = c(surface), onSurface = c(text),
        surfaceVariant = c(surfaceRaised), onSurfaceVariant = c(secondary),
        surfaceTint = c(primary),
        surfaceBright = c(surface), surfaceDim = c(surfaceDeep),
        surfaceContainerLowest = c(surface), surfaceContainerLow = c(surface),
        surfaceContainer = c(surfaceRaised), surfaceContainerHigh = c(surfaceRaised),
        surfaceContainerHighest = c(surfaceDeep),
        outline = c(border), outlineVariant = c(border),
        error = c(error), onError = c(onPrimary),
    )
}

@Composable
fun MehazTheme(theme: ResolvedTheme, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMehazColors provides theme.tokens.toExtraColors(theme.isDark, theme.glassTintAlpha)) {
        MaterialTheme(
            colorScheme = theme.tokens.toColorScheme(theme.isDark),
            typography = MehazTypography,
            content = content,
        )
    }
}
