package tr.mehaz.app

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

/**
 * Ayn'ın göz logosu (kullanıcının verdiği AYN-logo.svg; SVG'deki parlama süzgecini Android vektörü çizemediği için
 * PNG'ye çevrildi, 1.15.0). "AYN" yazı logosu 1.15.1'de kullanıcı isteğiyle kalktı; altında düz "Ayn'a sor". Arapça "ayn": göz; bilgiyi görmek, keşfetmek.
 */
@Composable
fun AynLogo(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.ayn_logo), contentDescription = "Ayn", modifier = modifier)
}
