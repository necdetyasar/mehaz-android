package tr.mehaz.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Surface
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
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
}

/**
 * Yüzen hap biçimli alt çubuk; 4 veya 5 eşit hücre, seçili hücrede yatay kayan opak kapsül.
 * Bu sürüm opaktır; cam (Haze) Görev 1.2'de eklenir.
 */
@Composable
fun MehazFloatingDock(
    items: List<DockItem>,
    selectedKey: String,
    onSelect: (DockItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(items.size in 4..5) { "Alt çubuk 4 veya 5 sekme alır: ${items.size}" }
    val extra = LocalMehazColors.current
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val pill = RoundedCornerShape(percent = 50)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MehazDock.outerHorizontal)
            .height(MehazDock.height),
        shape = pill,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, extra.border),
        shadowElevation = 6.dp,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(MehazTokens.Layout.NAV_INNER_PADDING.dp),
        ) {
            val cell = maxWidth / items.size
            val capsuleOffset by animateDpAsState(
                targetValue = cell * selectedIndex,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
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
                            .selectable(selected = active, role = Role.Tab, onClick = { onSelect(item) }),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            painter = painterResource(item.icon),
                            contentDescription = null,
                            modifier = Modifier.size(MehazTokens.Layout.NAV_ICON.dp),
                        )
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
