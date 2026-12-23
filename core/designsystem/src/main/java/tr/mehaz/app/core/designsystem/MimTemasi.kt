package tr.mehaz.app.core.designsystem

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/**
 * Mim'in kendi odası (3.3.2, K87): uygulamanın teması ne olursa olsun koyu yeşil zemin ve hafif altın ışık. Yazı tipi
 * dışarıdan gelir. Kartlar yarı saydamdır; açılan pencerelerin zemini opaktır.
 */
object MimRenkleri {
    val yazi = Color(0xFFEEF0EA)
    val ikincil = Color(0xFFA9BFB0)
    val vurgu = Color(0xFFD4B978)
    val ana = Color(0xFF8FC3A9)
    val anaUstu = Color(0xFF0F261B)
    val kart = Color.White.copy(alpha = 0.07f)
    val kenar = Color.White.copy(alpha = 0.14f)
    val ust = Color(0xFF0A1D15)
    val orta = Color(0xFF123325)
    val alt = Color(0xFF0C231A)
    val sohbetAlt = Color(0xFF102B1F)
    val pencere = Color(0xFF17392A)
}

@Composable
fun MimTemasi(content: @Composable () -> Unit) {
    val r = MimRenkleri
    val sema = MehazTokens.dark.toColorScheme(isDark = true).copy(
        primary = r.ana, onPrimary = r.anaUstu, secondary = r.ana, onSecondary = r.anaUstu, tertiary = r.vurgu, onTertiary = r.anaUstu,
        background = r.ust, onBackground = r.yazi, surface = r.kart, onSurface = r.yazi, surfaceVariant = r.kart, onSurfaceVariant = r.ikincil,
        surfaceContainerLowest = r.pencere, surfaceContainerLow = r.pencere, surfaceContainer = r.pencere, surfaceContainerHigh = r.pencere, surfaceContainerHighest = r.pencere,
        outline = r.kenar, outlineVariant = r.kenar,
    )
    val ek = MehazTokens.dark.toExtraColors(isDark = true, glassTintAlpha = MehazTokens.Glass.TINT_ALPHA_DARK).copy(accent = r.vurgu, onAccent = r.anaUstu, border = r.kenar)
    MaterialTheme(colorScheme = sema, typography = MaterialTheme.typography) {
        CompositionLocalProvider(LocalMehazColors provides ek, LocalContentColor provides r.yazi, content = content)
    }
}
