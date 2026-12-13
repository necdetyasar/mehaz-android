package tr.mehaz.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/**
 * Ayn'ın göz logosu (kullanıcının verdiği AYN-logo.svg; SVG'deki parlama süzgecini Android vektörü çizemediği için
 * PNG'ye çevrildi, 1.15.0). Arapça "ayn": göz; bilgiyi görmek, keşfetmek.
 */
@Composable
fun AynLogo(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.ayn_logo), contentDescription = "Ayn", modifier = modifier)
}

/** Üçgenin mavisi (referans görsel). */
val AYN_MAVI = Color(0xFF1EA7E8)

/**
 * "AYN" yazısı (kullanıcının referans görseli): kalın, köşeli harfler; A'nın yatay çizgisi yok, yerinde mavi üçgen.
 * Yalnız Ayn sohbetinin açılışında; menüde düz "Ayn" yazar. [renk] temaya göre (koyu temada açık renk).
 * Tasarım kutusu 290 × 100.
 */
@Composable
fun AynYazisi(renk: Color, modifier: Modifier = Modifier.height(40.dp)) {
    Canvas(modifier.aspectRatio(2.9f)) {
        val s = size.height / 100f
        val cizgi = Stroke(width = 15f * s, cap = StrokeCap.Butt, join = StrokeJoin.Round)
        fun yol(vararg n: Pair<Float, Float>, yeni: Set<Int> = emptySet()) = Path().apply {
            n.forEachIndexed { i, (x, y) -> if (i == 0 || i in yeni) moveTo(x * s, y * s) else lineTo(x * s, y * s) }
        }
        // Harf uçları düz kesilsin: alt ve üst kenarlar kırpılır.
        clipRect(top = 6f * s, bottom = 92f * s) {
            drawPath(yol(4f to 104f, 52f to 14f, 100f to 104f), renk, style = cizgi)
            drawPath(yol(106f to 0f, 140f to 46f, 174f to 0f, 140f to 46f, 140f to 100f, yeni = setOf(3)), renk, style = cizgi)
            drawPath(yol(196f to 100f, 196f to 10f, 270f to 90f, 270f to 0f), renk, style = cizgi)
        }
        drawPath(
            Path().apply {
                moveTo(52f * s, 60f * s)
                lineTo(63f * s, 81f * s)
                lineTo(41f * s, 81f * s)
                close()
            },
            AYN_MAVI,
        )
    }
}

