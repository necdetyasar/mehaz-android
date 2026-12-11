package tr.mehaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/**
 * Süren işin düğmesi (Görev 4.2c): düğmenin yerinde durur; içi ilerledikçe dolar, yazı üstündedir.
 * [oran] null ise süre bilinmiyor (altta akan çizgi). [onIptal] null ise iptal edilemez.
 */
@Composable
fun IlerlemeDugmesi(yazi: String, oran: Float?, onIptal: (() -> Unit)?, modifier: Modifier = Modifier) {
    Surface(
        shape = ButtonDefaults.shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)) {
            if (oran != null) {
                Box(
                    Modifier
                        .matchParentSize()
                        .padding(0.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(oran.coerceIn(0f, 1f))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    )
                }
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                    trackColor = Color.Transparent,
                )
            }
            Row(
                Modifier.align(Alignment.CenterStart).padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.XS.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    yazi + (oran?.let { " · %${(it.coerceIn(0f, 1f) * 100).toInt()}" } ?: ""),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(vertical = MehazTokens.Space.S.dp),
                )
                if (onIptal != null) TextButton(onClick = onIptal) { Text("İptal") }
            }
        }
    }
}

/** Biten işin sonucu, düğmenin yerinde: yeşil tik veya kırmızı çarpı ile tek satır. */
@Composable
fun SonucSatiri(yazi: String, basarili: Boolean, modifier: Modifier = Modifier) {
    val renk = if (basarili) LocalMehazColors.current.success else MaterialTheme.colorScheme.error
    Row(
        modifier.fillMaxWidth().heightIn(min = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (basarili) MehazIcons.check else MehazIcons.close),
            contentDescription = if (basarili) "Başarılı" else "Başarısız",
            tint = renk,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Text(yazi, style = MaterialTheme.typography.bodyMedium, color = if (basarili) MaterialTheme.colorScheme.onSurface else renk)
    }
}
