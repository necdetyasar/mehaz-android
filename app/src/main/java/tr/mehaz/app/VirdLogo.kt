package tr.mehaz.app

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

/**
 * Vird logosu: V harfi, içinde iki gülen göz (^ ^) ve küçük bir gülümseme.
 * Kaynak SVG: docs/02_TASARIM/brand/vird.svg; çizim res/drawable/ic_vird.xml. Renk temadan gelir.
 */
@Composable
fun VirdLogo(renk: Color, modifier: Modifier = Modifier) {
    Icon(painterResource(R.drawable.ic_vird), contentDescription = "Vird", tint = renk, modifier = modifier)
}
