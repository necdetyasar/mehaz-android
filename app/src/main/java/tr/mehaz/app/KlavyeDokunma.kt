package tr.mehaz.app

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.focus.onFocusChanged

/**
 * Uygulamanın her yerinde (MainActivity kökü) klavyeyi iki yolla gizler: yazma/arama kutusunun dışına dokununca ve ekranda parmağı
 * aşağı kaydırınca (kutunun üstünde de). Yukarı ya da yana kaydırma gizlemez. Dokunma en son aşamada
 * (Final) dinlenir: düğmeler kendi işini önce yapar, hiçbir dokunma yutulmaz.
 * [haric]: dokunulunca kapatılmayacak alan (odaktaki yazı kutusu, [klavyeAlani]), kök koordinatında.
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
                var kapandi = false
                while (true) {
                    val olay = awaitPointerEvent(PointerEventPass.Final)
                    val p = olay.changes.firstOrNull { it.id == ilk.id } ?: break
                    val fark = p.position - ilk.position
                    if (fark.getDistance() > esik) kaydi = true
                    // Aşağı kaydırma: dikey hareket yataydan büyük ve eşiğin iki katını geçince bir kez gizler.
                    if (!kapandi && fark.y > esik * 2 && fark.y > kotlin.math.abs(fark.x)) {
                        guncelKapat()
                        kapandi = true
                    }
                    if (!p.pressed) {
                        val alan = guncelHaric()
                        if (!kaydi && (alan == null || !alan.contains(ilk.position + kok))) guncelKapat()
                        break
                    }
                }
            }
        }
}

/** Odaktaki yazı kutusunun yeri: içine dokununca klavye kapanmaz. */
object KlavyeAlani {
    var sinir: Rect? = null
}

/**
 * Yazı kutusuna (ya da onu saran kutuya) eklenir: içinde odak varken yerini [KlavyeAlani]'na bildirir.
 * Yeni bir yazı kutusu eklenirse bu da eklenmeli; yoksa kutunun kendisine dokununca klavye kapanır.
 */
@Composable
fun Modifier.klavyeAlani(): Modifier {
    val durum = remember { arrayOfNulls<Rect>(1) }
    var odakta by remember { mutableStateOf(false) }
    // Kutu ekrandan kalkınca eski yeri unutulur.
    DisposableEffect(Unit) { onDispose { if (KlavyeAlani.sinir == durum[0]) KlavyeAlani.sinir = null } }
    return this
        .onGloballyPositioned {
            durum[0] = it.boundsInRoot()
            if (odakta) KlavyeAlani.sinir = durum[0]
        }
        .onFocusChanged {
            odakta = it.hasFocus
            if (it.hasFocus) KlavyeAlani.sinir = durum[0] else if (KlavyeAlani.sinir == durum[0]) KlavyeAlani.sinir = null
        }
}
