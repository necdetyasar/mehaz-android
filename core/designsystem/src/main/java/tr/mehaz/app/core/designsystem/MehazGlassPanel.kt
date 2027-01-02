package tr.mehaz.app.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Alttan açılan cam panel (köşe 28dp). Dört yolla kapanır (K29): tutamaç/başlıktan aşağı sürükleyerek,
 * karartılmış alana dokunarak, sol üstteki ✕ ile ve (çağıran BackHandler bağlar) geri ile. Ekranın en fazla %85'ini kaplar.
 * Tam ekran bir kutunun içine, cam kaynağının (mehazGlassSource) dışına yerleştirilir.
 */
@Composable
fun MehazGlassPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetMs = MehazTokens.MotionMs.SHEET
    BoxWithConstraints(modifier.fillMaxSize()) {
        val maxPanelHeight = maxHeight * 0.85f

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(mehazTween(sheetMs)),
            exit = fadeOut(mehazTween(sheetMs)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Kapat",
                        onClick = onDismiss,
                    )
                    .semantics { contentDescription = "Paneli kapat" },
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(mehazTween(sheetMs)) { it },
            exit = slideOutVertically(mehazTween(sheetMs)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val scope = rememberCoroutineScope()
            val dragOffset = remember { Animatable(0f) }
            val settleSpec = mehazTween<Float>(sheetMs)
            val dismissDistance = with(LocalDensity.current) { 96.dp.toPx() }
            val dragState = rememberDraggableState { delta ->
                scope.launch { dragOffset.snapTo((dragOffset.value + delta).coerceAtLeast(0f)) }
            }

            MehazGlassSurface(
                shape = RoundedCornerShape(
                    topStart = MehazTokens.Radius.SHEET.dp,
                    topEnd = MehazTokens.Radius.SHEET.dp,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxPanelHeight)
                    .offset { IntOffset(0, dragOffset.value.roundToInt()) },
                yogun = true,
            ) {
                Column(Modifier.navigationBarsPadding()) {
                    // Tutamaç + başlık: sürükleyerek kapatma alanı.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggable(
                                state = dragState,
                                orientation = Orientation.Vertical,
                                onDragStopped = { velocity ->
                                    // Kapanırken bulunduğu yerden aşağı kayar; eşik aşılmadıysa yumuşakça geri döner.
                                    if (dragOffset.value > dismissDistance || velocity > 1500f) {
                                        onDismiss()
                                    } else {
                                        dragOffset.animateTo(0f, settleSpec)
                                    }
                                },
                            )
                            .padding(horizontal = MehazTokens.Layout.SCREEN_EDGE.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .padding(top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.S.dp)
                                .size(width = 36.dp, height = 4.dp)
                                .background(
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                    RoundedCornerShape(percent = 50),
                                ),
                        )
                        // Sol üstte ✕, başlık ortada (K29: geri, dışına dokunma, aşağı kaydırma, ✕).
                        Box(Modifier.fillMaxWidth().padding(bottom = MehazTokens.Space.XS.dp)) {
                            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) {
                                Icon(
                                    painter = painterResource(MehazIcons.close),
                                    contentDescription = "Kapat",
                                    modifier = Modifier.size(MehazTokens.Layout.NAV_ICON.dp),
                                )
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 52.dp)
                                    .semantics { heading() },
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f, fill = false).padding(
                            start = MehazTokens.Layout.SCREEN_EDGE.dp,
                            end = MehazTokens.Layout.SCREEN_EDGE.dp,
                            bottom = MehazTokens.Space.L.dp,
                        ),
                        content = content,
                    )
                }
            }
        }
    }
}
