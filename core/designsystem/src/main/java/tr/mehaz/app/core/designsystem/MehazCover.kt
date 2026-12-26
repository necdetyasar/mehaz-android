package tr.mehaz.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Tek kapak şablonu (TASARIM.md 7): 2:3, ilim dalı renginde mat cilt, ince altın çift çerçeve,
 * sade simetrik süs, eser adı (2–4 satır, gerekirse küçülür), müellif, varsa cilt; altta küçük Me'haz işareti.
 * Kapak resmi indirilmez, yapay zekâ kullanılmaz. Erişilebilirlik açıklaması tam eser adını içerir.
 *
 * @param categoryColor 0xRRGGBB, [MehazTokens.Cover.categoryColors] içinden.
 * @param showText Çok küçük kapakta (ör. arama sonucu, ~42dp) yazı gösterilmez; yalnız cilt ve süs.
 */
@Composable
fun MehazCover(
    title: String,
    author: String,
    volume: String?,
    categoryColor: Long,
    modifier: Modifier = Modifier,
    arabicTitle: Boolean = false,
    showText: Boolean = true,
) {
    val gold = MehazTokens.Cover.BORDER.toColor()
    val text = MehazTokens.Cover.TEXT.toColor()
    val description = listOfNotNull(title, author, volume).joinToString(", ")

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(MehazTokens.Radius.COVER.dp))
            .background(categoryColor.toColor())
            .semantics { contentDescription = description },
    ) {
        val w = maxWidth
        CoverOrnament(gold)

        if (showText) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = w * 0.14f, vertical = w * 0.2f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Uzun kelime ortasından bölünmesin: yazı, en uzun kelime satıra sığacak kadar küçülür.
                val uzun = title.split(' ', '-').maxOfOrNull { k -> k.count { it.isLetterOrDigit() } } ?: 0
                val sigan = w.value * 0.72f / (uzun.coerceAtLeast(1) * if (arabicTitle) 0.5f else 0.62f)
                val titleMax = (w.value * 0.13f).coerceIn(8f, 20f).coerceAtMost(sigan.coerceAtLeast(6f)).sp
                BasicText(
                    text = title,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    style = TextStyle(
                        color = text,
                        fontFamily = if (arabicTitle) MehazFonts.arabic else MehazFonts.sans,
                        fontWeight = if (arabicTitle) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        textDirection = if (arabicTitle) TextDirection.Rtl else TextDirection.Content,
                        lineHeight = titleMax * 1.2f,
                        lineBreak = androidx.compose.ui.text.style.LineBreak.Heading,
                    ),
                    maxLines = 4,
                    autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = titleMax, stepSize = 0.5.sp),
                )
                Spacer(Modifier.height(w * 0.06f))
                Box(Modifier.width(w * 0.22f).height(1.dp).background(gold.copy(alpha = 0.7f)))
                Spacer(Modifier.height(w * 0.06f))
                val small = (w.value * 0.075f).coerceIn(6f, 12f).sp
                BasicText(
                    text = author,
                    style = TextStyle(
                        color = text.copy(alpha = 0.88f),
                        fontFamily = MehazFonts.sans,
                        fontSize = small,
                        lineHeight = small * 1.25f,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 2,
                )
                if (volume != null) {
                    Spacer(Modifier.height(w * 0.03f))
                    BasicText(
                        text = volume,
                        style = TextStyle(
                            color = gold,
                            fontFamily = MehazFonts.sans,
                            fontSize = small,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        Image(
            painter = painterResource(MehazIcons.markDark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(gold.copy(alpha = 0.85f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = w * 0.075f)
                .size(width = w * 0.09f, height = w * 0.1f),
        )
    }
}

/** Çift altın çerçeve ve üst/alt ortada küçük eşkenar dörtgen süs. */
@Composable
private fun CoverOrnament(gold: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val outer = size.width * 0.05f
        val inner = size.width * 0.075f
        drawRect(
            color = gold,
            topLeft = Offset(outer, outer),
            size = Size(size.width - 2 * outer, size.height - 2 * outer),
            style = Stroke(width = 1.dp.toPx().coerceAtMost(size.width * 0.012f).coerceAtLeast(0.6f)),
        )
        drawRect(
            color = gold.copy(alpha = 0.55f),
            topLeft = Offset(inner, inner),
            size = Size(size.width - 2 * inner, size.height - 2 * inner),
            style = Stroke(width = (0.5f).dp.toPx().coerceAtLeast(0.4f)),
        )
        val d = size.width * 0.035f
        fun diamond(cx: Float, cy: Float) {
            val path = Path().apply {
                moveTo(cx, cy - d); lineTo(cx + d, cy); lineTo(cx, cy + d); lineTo(cx - d, cy); close()
            }
            drawPath(path, color = gold, style = Fill)
        }
        diamond(size.width / 2f, (outer + inner) / 2f)
        // Üst süsün iki yanında kısa çizgiler.
        val y = size.height * 0.13f
        val half = size.width * 0.16f
        drawLine(gold.copy(alpha = 0.7f), Offset(size.width / 2f - half, y), Offset(size.width / 2f - d * 1.6f, y), strokeWidth = 0.8f.dp.toPx())
        drawLine(gold.copy(alpha = 0.7f), Offset(size.width / 2f + d * 1.6f, y), Offset(size.width / 2f + half, y), strokeWidth = 0.8f.dp.toPx())
        val small = Path().apply {
            val cx = size.width / 2f
            moveTo(cx, y - d * 0.8f); lineTo(cx + d * 0.8f, y); lineTo(cx, y + d * 0.8f); lineTo(cx - d * 0.8f, y); close()
        }
        drawPath(small, color = gold, style = Stroke(width = 0.8f.dp.toPx()))
    }
}
