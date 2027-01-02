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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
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

/** Cam yüzeyin arkasında ne var: neyin bulanıklaşacağını belirler. */
sealed interface MehazKatman {
    /** Bütün ekranın üstünde (alt çubuk, panel, menü, pencere): arkasında [LocalMehazGlass] kaynağı. */
    data object Pencere : MehazKatman

    /** Sabit başlık: arkasında yalnız kayan içerik. */
    data class Baslik(val cam: MehazGlassState) : MehazKatman

    /** İçeriğin kendisi ya da başka bir camın üstü: arkası zaten düz; örtü rengi yeter. */
    data object Icerik : MehazKatman
}

val LocalMehazKatman = staticCompositionLocalOf<MehazKatman> { MehazKatman.Pencere }

/** Camın arkasındaki renkler soluk kalmasın (TASARIM.md 5). */
private val DOYGUNLUK = android.graphics.RenderEffect.createColorFilterEffect(
    android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(MehazTokens.Glass.SATURATION) }),
).asComposeRenderEffect()

/** Camın yumuşak gölgesi; malzeme gölgesinden açık. */
fun Modifier.camGolgesi(sekil: Shape, yukseklik: Dp): Modifier =
    if (yukseklik.value <= 0f) this
    else shadow(yukseklik, sekil, clip = false, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.16f))

/**
 * Cam yüzey: gerçek arka plan bulanıklığı + renk örtüsü + ince kenar + yumuşak gölge.
 * Cam kapalıysa (kullanıcı, pil tasarrufu, ısınma) aynı ölçülerde opak yüzey.
 * Üzerindeki yazı ve simgeler ana metin rengini kullanır.
 */
@Composable
fun MehazGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    border: BorderStroke? = BorderStroke(MehazTokens.Glass.STROKE_DP.dp, LocalMehazColors.current.hairline),
    shadowElevation: Dp = MehazTokens.Glass.SHADOW_DP.dp,
    /** Uzun yazı taşıyan panel ve pencerede örtü koyulaşır. */
    yogun: Boolean = false,
    content: @Composable () -> Unit,
) {
    val acik = LocalMehazGlass.current?.takeIf { it.enabled }
    val katman = LocalMehazKatman.current
    val kaynak = when {
        acik == null || katman == MehazKatman.Icerik -> null
        katman is MehazKatman.Baslik -> katman.cam.haze
        else -> acik.haze
    }
    val extra = LocalMehazColors.current
    val colors = MaterialTheme.colorScheme
    val ortu = extra.glassTint.copy(alpha = if (yogun) MehazTokens.Glass.TINT_ALPHA_DENSE else extra.glassTintAlpha)

    Surface(
        modifier = modifier.camGolgesi(shape, shadowElevation),
        shape = shape,
        color = if (kaynak != null) Color.Transparent else if (acik != null) ortu.compositeOver(colors.background) else colors.surface,
        contentColor = colors.onSurface,
        border = border,
    ) {
        Box(propagateMinConstraints = true) {
            if (kaynak != null) Box(
                Modifier.matchParentSize().graphicsLayer { renderEffect = DOYGUNLUK }.hazeEffect(
                    state = kaynak,
                    style = HazeStyle(
                        backgroundColor = colors.background,
                        tint = HazeTint(ortu),
                        blurRadius = MehazTokens.Glass.BLUR_RADIUS_DP.dp,
                        noiseFactor = 0f,
                        // Bulanıklık sistemce yapılamazsa opak yüzeye düş.
                        fallbackTint = HazeTint(colors.surface),
                    ),
                ),
            )
            // Camın üstündeki cam yeniden bulanıklaştırılmaz.
            CompositionLocalProvider(LocalMehazKatman provides MehazKatman.Icerik, content = content)
        }
    }
}
