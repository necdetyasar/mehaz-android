package tr.mehaz.app

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/**
 * Ekranda yazma/arama kutusunun dışına dokununca klavyeyi gizler (Mim ve Araştır).
 * Dokunma en son aşamada (Final) dinlenir: düğmeler kendi işini önce yapar, hiçbir dokunma yutulmaz.
 * Kaydırma (parmak kayarsa) klavyeyi kapatmaz. [haric]: dokunulunca kapatılmayacak alan, kök koordinatında.
 */
@Composable
fun Modifier.disariDokununcaKlavyeyiKapat(haric: () -> Rect?, kapat: () -> Unit): Modifier {
    var kok by remember { mutableStateOf(Offset.Zero) }
    val guncelHaric by rememberUpdatedState(haric)
    val guncelKapat by rememberUpdatedState(kapat)
    return this
        .onGloballyPositioned { kok = it.positionInRoot() }
        .pointerInput(Unit) {
            awaitEachGesture {
                val ilk = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                val esik = viewConfiguration.touchSlop
                var kaydi = false
                while (true) {
                    val olay = awaitPointerEvent(PointerEventPass.Final)
                    val p = olay.changes.firstOrNull { it.id == ilk.id } ?: break
                    if ((p.position - ilk.position).getDistance() > esik) kaydi = true
                    if (!p.pressed) {
                        val alan = guncelHaric()
                        if (!kaydi && (alan == null || !alan.contains(ilk.position + kok))) guncelKapat()
                        break
                    }
                }
            }
        }
}
