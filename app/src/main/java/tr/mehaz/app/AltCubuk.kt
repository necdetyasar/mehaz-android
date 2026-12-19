package tr.mehaz.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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

/** Alt çubuğun kapladığı yükseklik (gezinme çubuğu hariç; yüzen hap + alt boşluk). */
val ALT_CUBUK: Dp = 84.dp

/** 2.0.0 (K69): yüzen hap kabın yüksekliği ve seçili sekmenin iç hapı. */
private val KAP_BOY = 68.dp
private val HAP_EN = 76.dp
private val HAP_BOY = 52.dp

/**
 * Yüzen hap alt çubuk (2.0.0, K69; kullanıcının verdiği Claude Duet örneği): dört sekme ekran kenarlarından içeride,
 * yuvarlak uçlu tek bir kabın içinde; kabın çevresinde yumuşak gölge, ince açık çerçeve. Seçili sekmenin arkasında
 * dolgun iç hap ve dolu, parlak simge; diğerleri ince çizgi ve soluk. Etiketsiz; sekme adı ekran okuyucuya söylenir.
 * Klavye açıkken [MehazApp] çubuğu gizler.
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
    val kapSekli = RoundedCornerShape(50)
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
    ) {
        Surface(
            shape = kapSekli,
            color = renkler.surface,
            border = BorderStroke(0.5.dp, ekstra.border.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().yumusakGolge(kapSekli, yukseklik = 8.dp, koyuluk = 0.10f),
        ) {
            Row(
                Modifier.fillMaxWidth().height(KAP_BOY).padding(horizontal = 8.dp).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                sekmeler.forEach { d ->
                    val etkin = d == secili
                    val zemin by animateColorAsState(
                        if (etkin) ekstra.selected else Color.Transparent,
                        animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                        label = "hap",
                    )
                    val simgeRengi by animateColorAsState(
                        if (etkin) renkler.onSurface else renkler.onSurfaceVariant.copy(alpha = 0.75f),
                        animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                        label = "simge",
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
                                tint = simgeRengi,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
