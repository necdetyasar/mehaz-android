package tr.mehaz.app.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/**
 * Uygulamadaki bütün pencereler (4.3.0, K106): cam kutu, üstte başlık, altta sağa dayalı düğmeler. Dışına dokununca ve geri hareketinde
 * [onKapat]; süren işte çağıran boş verir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MehazPencere(
    onKapat: () -> Unit,
    baslik: String,
    onay: (@Composable () -> Unit)? = null,
    vazgec: (@Composable () -> Unit)? = null,
    icerik: (@Composable () -> Unit)? = null,
) {
    Dialog(onDismissRequest = onKapat, DialogProperties(usePlatformDefaultWidth = false)) {
        val pencere = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { pencere?.setDimAmount(0.32f) }
        CompositionLocalProvider(LocalMehazKatman provides MehazKatman.Pencere) {
            MehazGlassSurface(RoundedCornerShape(MehazTokens.Radius.SHEET.dp), Modifier.padding(horizontal = 24.dp, vertical = 16.dp).widthIn(max = 520.dp).fillMaxWidth(), yogun = true) {
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = if (onay == null && vazgec == null) 24.dp else 12.dp)) {
                    Text(baslik, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    if (icerik != null) Box(Modifier.weight(1f, fill = false).padding(top = 12.dp)) {
                        CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium, content = icerik)
                    }
                    if (onay != null || vazgec != null) FlowRow(
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, androidx.compose.ui.Alignment.End),
                    ) {
                        vazgec?.invoke()
                        onay?.invoke()
                    }
                }
            }
        }
    }
}
