package tr.mehaz.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class DockItem(val key: String, val label: String, @param:DrawableRes val icon: Int)

object MehazDock {
    val height: Dp = MehazTokens.Layout.NAV_HEIGHT.dp
    val outerHorizontal: Dp = MehazTokens.Layout.NAV_OUTER_HORIZONTAL.dp
    val bottomMargin: Dp = MehazTokens.Layout.NAV_BOTTOM_MARGIN.dp

    /** İçeriğin altta bırakması gereken boşluk (sistem çubuğu hariç): çubuk + alt boşluk + nefes payı. */
    val contentReserve: Dp = height + bottomMargin + MehazTokens.Space.S.dp

    /** Desteklenen sekme sayısı: v1.0'da 3, Hıfz ile 4 (K27). */
    val SUPPORTED_TAB_COUNTS: IntRange = 3..4
}

/**
 * Yüzen hap biçimli alt çubuk; 3 veya 4 eşit hücre, seçili hücrede yatay kayan opak kapsül.
 * Cam açıksa arka plan bulanık (MehazGlassSurface), kapalıysa aynı yerleşimde opak.
 */
@Composable
fun MehazFloatingDock(
    items: List<DockItem>,
    selectedKey: String,
    onSelect: (DockItem) -> Unit,
    modifier: Modifier = Modifier,
    /** false: yalnız simge (deneme, 0.11.2); sekme adı ekran okuyucuya yine söylenir. */
    showLabels: Boolean = true,
) {
    require(items.size in MehazDock.SUPPORTED_TAB_COUNTS) { "Alt çubuk 3 veya 4 sekme alır: ${items.size}" }
    val extra = LocalMehazColors.current
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val pill = RoundedCornerShape(percent = 50)

    MehazGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MehazDock.outerHorizontal)
            .height(MehazDock.height),
        shape = pill,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(MehazTokens.Layout.NAV_INNER_PADDING.dp),
        ) {
            val cell = maxWidth / items.size
            // Seçili kapsül opaktır ve 200ms'de kayar (TASARIM.md 5, 6).
            val capsuleOffset by animateDpAsState(
                targetValue = cell * selectedIndex,
                animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                label = "kapsul",
            )
            Box(
                Modifier
                    .offset(x = capsuleOffset)
                    .width(cell)
                    .fillMaxHeight()
                    .clip(pill)
                    .background(extra.selected),
            )
            Row(Modifier.fillMaxSize().selectableGroup()) {
                items.forEachIndexed { index, item ->
                    val active = index == selectedIndex
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(pill)
                            .selectable(selected = active, role = Role.Tab, onClick = { onSelect(item) })
                            .then(if (showLabels) Modifier else Modifier.semantics { contentDescription = item.label }),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            painter = painterResource(item.icon),
                            contentDescription = null,
                            modifier = Modifier.size(if (showLabels) MehazTokens.Layout.NAV_ICON.dp else MehazTokens.Layout.NAV_ICON.dp + 4.dp),
                        )
                        if (showLabels) {
                            Spacer(Modifier.height(2.dp))
                            // Büyük sistem yazısında etiket hücreye sığmazsa kesilmez; sığana kadar küçülür
                            // (TASARIM.md 2: taşma olmaz).
                            val labelStyle = MaterialTheme.typography.labelMedium
                            BasicText(
                                text = item.label,
                                modifier = Modifier.padding(horizontal = 2.dp),
                                style = labelStyle.copy(
                                    color = LocalContentColor.current,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                ),
                                maxLines = 1,
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = 8.sp,
                                    maxFontSize = labelStyle.fontSize,
                                    stepSize = 0.5.sp,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
