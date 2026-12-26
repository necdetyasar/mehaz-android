package tr.mehaz.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazGlassSurface
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.mehazTween

/** Alt çubuğun kapladığı yükseklik (gezinme çubuğu hariç; yüzen hap + alt boşluk). */
val ALT_CUBUK: Dp = 78.dp

/**
 * K72 (kullanıcının telefonunda ölçüldü: 32dp kenar boşluğu kısa kaldı): kap kenarlardan 16dp içeride, ekranın
 * neredeyse tamamı; 66dp. Seçili hap hücreyi doldurur, kapla arası 5dp; çerçeve 1dp, tema renginde.
 */
private val KAP_BOY = 66.dp
private val KAP_IC = 5.dp
private val KENAR = 16.dp

/**
 * Yüzen hap alt çubuk (K69, K70; kullanıcının verdiği Claude örneği): dört sekme ekran kenarlarından içeride,
 * yuvarlak uçlu tek bir kabın içinde; kabın çevresinde yumuşak gölge, ince açık çerçeve. Seçili sekmenin arkasında
 * hücreyi dolduran uzun hap (açık gri zemin, ince gri çerçeve) ve dolu simge; diğerleri ince çizgi. Altlarında sekme adı (K104).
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
            .padding(start = KENAR, end = KENAR, bottom = 12.dp),
    ) {
        // 3.0.2 (K79): cam efekti açıkken arkadaki içerik bulanık görünür; kapalıyken opak yüzey (TASARIM.md 5).
        MehazGlassSurface(
            shape = kapSekli,
            shadowElevation = 0.dp,
            border = BorderStroke(0.5.dp, ekstra.border.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().yumusakGolge(kapSekli, yukseklik = 8.dp, koyuluk = 0.10f),
        ) {
            Row(
                Modifier.fillMaxWidth().height(KAP_BOY).padding(KAP_IC).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                sekmeler.forEach { d ->
                    val etkin = d == secili
                    val zemin by animateColorAsState(
                        if (etkin) renkler.primary.copy(alpha = 0.08f) else Color.Transparent,
                        animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                        label = "hap",
                    )
                    val simgeRengi by animateColorAsState(
                        if (etkin) renkler.onBackground else renkler.onSurfaceVariant,
                        animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                        label = "simge",
                    )
                    val cerceve by animateColorAsState(
                        if (etkin) renkler.primary.copy(alpha = 0.40f) else Color.Transparent,
                        animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                        label = "cerceve",
                    )
                    val dokunma = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected = etkin, interactionSource = dokunma, indication = null, role = Role.Tab, onClick = { onSec(d) }),
                    ) {
                        // Seçili hap hücrenin tamamını doldurur (uzun hap); ince gri çerçeveli.
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 1.dp)
                                .clip(RoundedCornerShape(50))
                                .background(zemin)
                                .border(BorderStroke(1.dp, cerceve), RoundedCornerShape(50)),
                        ) {
                            Icon(
                                painterResource(if (etkin) d.doluIcon else d.icon),
                                contentDescription = null,
                                tint = simgeRengi,
                                modifier = Modifier.size(24.dp),
                            )
                            // Büyük yazıda küçülür, taşmaz.
                            BasicText(
                                d.label,
                                style = MaterialTheme.typography.labelSmall.copy(color = simgeRengi, fontWeight = if (etkin) FontWeight.Bold else FontWeight.Medium, lineHeight = 14.sp),
                                maxLines = 1,
                                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 11.sp),
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
