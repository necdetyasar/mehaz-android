package tr.mehaz.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.mehazTween

/** Düz alt çubuğun yüksekliği (gezinme çubuğu hariç). */
val ALT_CUBUK: Dp = 72.dp

/**
 * Düz alt çubuk (K60; 1.23.0, K64): ekran boyu, üst çizgisiz, etiketsiz yalnız simgeler. Seçili sekmenin arkasında
 * dolgun hap; hafif gölgesi kenarında yumuşak bir hale bırakır.
 * Simgeler Me'haz'ın kendi çizimleridir. Sekme adı ekran okuyucuya söylenir.
 */
@Composable
fun AltCubuk(
    sekmeler: List<MainDestination>,
    secili: MainDestination,
    onSec: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val renkler = MaterialTheme.colorScheme
    val ekstra = LocalMehazColors.current
    Box(
        modifier
            .fillMaxWidth()
            .background(renkler.background)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(Modifier.fillMaxWidth().height(ALT_CUBUK).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            sekmeler.forEach { d ->
                val etkin = d == secili
                val zemin by animateColorAsState(
                    if (etkin) ekstra.selected else Color.Transparent,
                    animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                    label = "hap",
                )
                val golge by animateDpAsState(
                    if (etkin) 6.dp else 0.dp,
                    animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                    label = "hapGolgesi",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(selected = etkin, role = Role.Tab, onClick = { onSec(d) })
                        .semantics { contentDescription = d.label },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 76.dp, height = 48.dp)
                            .yumusakGolge(RoundedCornerShape(50), golge, koyuluk = 0.14f)
                            .clip(RoundedCornerShape(50))
                            .background(zemin),
                    ) {
                        Icon(
                            painterResource(d.icon),
                            contentDescription = null,
                            tint = if (etkin) renkler.onSurface else renkler.onSurfaceVariant,
                            modifier = Modifier.size(if (etkin) 26.dp else 24.dp),
                        )
                    }
                }
            }
        }
    }
}
