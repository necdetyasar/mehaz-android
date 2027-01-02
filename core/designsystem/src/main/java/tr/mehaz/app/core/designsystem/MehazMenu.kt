package tr.mehaz.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/** Menünün dokunulan yere göre yeri. */
enum class MenuYeri { ALTTA, YANDA }

/**
 * Uygulamadaki bütün açılır menüler (4.3.0, K106): cam kutu, seçenekler [MehazMenuOgesi], gruplar arasında [MehazMenuAyraci].
 * İçinde bulunduğu kutuya göre açılır; sığmazsa üste, yana ya da ekranın içine kayar, uzun liste kayar.
 */
@Composable
fun MehazMenu(acik: Boolean, onKapat: () -> Unit, yer: MenuYeri = MenuYeri.ALTTA, icerik: @Composable ColumnScope.() -> Unit) {
    val durum = remember { MutableTransitionState(false) }
    durum.targetState = acik
    if (!durum.currentState && !durum.targetState) return
    val yogunluk = LocalDensity.current
    val yerlestir = remember(yer, yogunluk) { with(yogunluk) { MenuYerlestirici(yer, bosluk = 8.dp.roundToPx(), kenar = 16.dp.roundToPx()) } }
    Popup(yerlestir, onDismissRequest = onKapat, properties = PopupProperties(focusable = true)) {
        val gecis = rememberTransition(durum, label = "menü")
        val sure = mehazTween<Float>(MehazTokens.MotionMs.MICRO)
        val gorunme by gecis.animateFloat({ sure }, label = "görünme") { if (it) 1f else 0f }
        CompositionLocalProvider(LocalMehazKatman provides MehazKatman.Pencere) {
            MehazGlassSurface(
                shape = RoundedCornerShape(MehazTokens.Radius.MENU.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = gorunme
                    scaleX = 0.92f + 0.08f * gorunme
                    scaleY = scaleX
                },
            ) {
                Column(
                    Modifier.widthIn(min = 200.dp, max = 300.dp).width(IntrinsicSize.Max).heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
                    content = icerik,
                )
            }
        }
    }
}

/** Menü satırı; [secili] ise sağında ✓. */
@Composable
fun MehazMenuOgesi(ad: String, onClick: () -> Unit, @DrawableRes icon: Int? = null, renk: Color = MaterialTheme.colorScheme.onSurface, secili: Boolean = false, aciklama: String? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).semantics { if (secili) selected = true }.padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = renk, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(ad, style = MaterialTheme.typography.bodyLarge, color = renk)
            if (aciklama != null) Text(aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (secili) {
            Spacer(Modifier.width(16.dp))
            Icon(painterResource(MehazIcons.check), contentDescription = null, tint = renk, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun MehazMenuAyraci() = HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = LocalMehazColors.current.hairline)

/** [MenuYeri.ALTTA]: dokunulanın altı, yer yoksa üstü. [MenuYeri.YANDA]: sağı, yoksa solu, o da yoksa altı ya da üstü. */
internal class MenuYerlestirici(private val yer: MenuYeri, private val bosluk: Int, private val kenar: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val a = anchorBounds
        val (w, h) = popupContentSize
        val enSag = (windowSize.width - kenar - w).coerceAtLeast(kenar)
        val enAlt = (windowSize.height - kenar - h).coerceAtLeast(kenar)
        if (yer == MenuYeri.YANDA) {
            val y = (a.top + a.height / 8).coerceIn(kenar, enAlt)
            if (a.right + bosluk <= enSag) return IntOffset(a.right + bosluk, y)
            if (a.left - bosluk - w >= kenar) return IntOffset(a.left - bosluk - w, y)
        }
        val sagda = a.center.x > windowSize.width / 2
        val x = (if (sagda) a.right - w else a.left).coerceIn(kenar, enSag)
        val altta = a.bottom + bosluk
        val ustte = a.top - bosluk - h
        return IntOffset(x, if (altta <= enAlt) altta else if (ustte >= kenar) ustte else enAlt)
    }
}
