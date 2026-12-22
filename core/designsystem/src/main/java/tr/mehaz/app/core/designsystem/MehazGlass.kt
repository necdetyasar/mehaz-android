package tr.mehaz.app.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * Cam durumu: bulanıklaştırılacak arka plan (Haze) ve camın açık olup olmadığı.
 * Kapalıyken cam yüzeyler aynı yerleşimle opak çizilir (TASARIM.md 5).
 */
@Immutable
class MehazGlassState internal constructor(
    internal val haze: HazeState,
    val enabled: Boolean,
)

/** Bulanıklık kaynağı kalıcıdır; açık/kapalı değişince yalnız durum nesnesi yenilenir. */
@Composable
fun rememberMehazGlassState(enabled: Boolean): MehazGlassState {
    val haze = remember { HazeState(initialBlurEnabled = true) }
    return remember(enabled) { MehazGlassState(haze, enabled) }
}

/** Cam yüzeylerin okuduğu durum; yoksa her şey opaktır. */
val LocalMehazGlass = staticCompositionLocalOf<MehazGlassState?> { null }

/** Sistem "animasyonları kapat" açıksa true: geçişler anında olur (TASARIM.md 6). */
val LocalMehazReducedMotion = staticCompositionLocalOf { false }

/**
 * Camın arkasında bulanıklaşacak içerik bu değiştiriciyi taşır. Cam yüzeyler bunun dışında olmalıdır.
 * Cam kapalıyken içerik ayrı katmana çizilmez (maliyet yok).
 */
fun Modifier.mehazGlassSource(state: MehazGlassState): Modifier =
    if (state.enabled) hazeSource(state.haze) else this

/** Hareket süresi; azaltılmış harekette anında. */
@Composable
fun <T> mehazTween(durationMs: Int): FiniteAnimationSpec<T> =
    if (LocalMehazReducedMotion.current) snap() else tween(durationMs, easing = FastOutSlowInEasing)

/**
 * Yüzen cam yüzey: gerçek arka plan bulanıklığı + tema renginde örtü + 1dp kenar + 6dp gölge.
 * Cam kapalıysa (kullanıcı, pil tasarrufu, ısınma) aynı ölçülerde opak yüzey.
 * Üzerindeki yazı ve simgeler ana metin rengini kullanır.
 */
@Composable
fun MehazGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    border: BorderStroke = BorderStroke(MehazTokens.Glass.STROKE_DP.dp, LocalMehazColors.current.border),
    shadowElevation: Dp = MehazTokens.Glass.SHADOW_DP.dp,
    content: @Composable () -> Unit,
) {
    val glass = LocalMehazGlass.current
    val glassOn = glass != null && glass.enabled
    val extra = LocalMehazColors.current
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier,
        shape = shape,
        color = if (glassOn) Color.Transparent else colors.surface,
        contentColor = colors.onSurface,
        border = border,
        shadowElevation = shadowElevation,
    ) {
        Box(
            modifier = if (glassOn) {
                Modifier.hazeEffect(
                    state = glass!!.haze,
                    style = HazeStyle(
                        backgroundColor = colors.background,
                        tint = HazeTint(extra.glassTint.copy(alpha = extra.glassTintAlpha)),
                        blurRadius = MehazTokens.Glass.BLUR_RADIUS_DP.dp,
                        noiseFactor = 0f,
                        // Bulanıklık sistemce yapılamazsa opak yüzeye düş.
                        fallbackTint = HazeTint(colors.surface),
                    ),
                )
            } else {
                Modifier
            },
            propagateMinConstraints = true,
        ) {
            content()
        }
    }
}
