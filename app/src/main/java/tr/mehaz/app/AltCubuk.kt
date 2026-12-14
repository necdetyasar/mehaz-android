package tr.mehaz.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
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
val ALT_CUBUK: Dp = 64.dp

/** Seçili sekmenin hapı (1.23.1: Claude ölçüsü, en/boy ≈ 1,45). */
private val HAP_EN = 64.dp
private val HAP_BOY = 44.dp

/**
 * Düz alt çubuk (K60; 1.23.1 K65): ekran boyu, üst çizgisiz, etiketsiz yalnız simgeler; yapı Claude'unki gibi, renkler
 * Me'haz temasından. Dört simge ekranın 1/5, 2/5, 3/5, 4/5 noktalarında (kenarlarda yarım sekme boşluk). Seçili sekmenin
 * arkasında gölgesiz dolgun hap ve dolu simge; diğerleri ince çizgi. Dokunma dalgası (dikdörtgen gölge) yok.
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
            Spacer(Modifier.weight(0.5f))
            sekmeler.forEach { d ->
                val etkin = d == secili
                val zemin by animateColorAsState(
                    if (etkin) ekstra.selected else Color.Transparent,
                    animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                    label = "hap",
                )
                val dokunma = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(selected = etkin, interactionSource = dokunma, indication = null, role = Role.Tab, onClick = { onSec(d) })
                        .semantics { contentDescription = d.label },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = HAP_EN, height = HAP_BOY)
                            .clip(RoundedCornerShape(50))
                            .background(zemin),
                    ) {
                        Icon(
                            painterResource(if (etkin) d.doluIcon else d.icon),
                            contentDescription = null,
                            tint = if (etkin) renkler.onSurface else renkler.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.weight(0.5f))
        }
    }
}
