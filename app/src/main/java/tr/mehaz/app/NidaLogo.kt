package tr.mehaz.app

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * Nida logosu (kullanıcının verdiği Nida-logo.svg, 600×600 görünüm kutusu) Compose'da çizilir;
 * renkler temadan gelir: [zemin] daire, [cizgi] yüz ve kemer, göz parıltısı zemin rengiyle.
 */
@Composable
fun NidaLogo(zemin: Color, cizgi: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.semantics { contentDescription = "Nida" }) {
        val k = size.minDimension / 600f
        fun p(x: Float, y: Float) = Offset(x * k, y * k)
        drawCircle(zemin, radius = 280f * k, center = p(300f, 300f))
        val kemer = Path().apply {
            moveTo(160f * k, 415f * k)
            lineTo(160f * k, 325f * k)
            arcTo(Rect(p(300f, 325f), 140f * k), 180f, 180f, false)
            lineTo(440f * k, 415f * k)
        }
        drawPath(kemer, cizgi, style = Stroke(width = 84f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val gulus = Path().apply {
            moveTo(250f * k, 362f * k)
            arcTo(Rect(p(300f, 328.83f), 60f * k), 146.44f, -112.88f, false)
        }
        drawPath(gulus, cizgi, style = Stroke(width = 24f * k, cap = StrokeCap.Round))
        drawCircle(cizgi, radius = 26f * k, center = p(255f, 302f))
        drawCircle(cizgi, radius = 26f * k, center = p(345f, 302f))
        drawCircle(zemin, radius = 8f * k, center = p(264f, 292f))
        drawCircle(zemin, radius = 8f * k, center = p(354f, 292f))
    }
}
