package tr.mehaz.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazGlassSurface
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.kalin
import tr.mehaz.app.core.designsystem.mehazTween

// Ölçüler kullanıcının verdiği örnek görüntüden piksel piksel alındı (4.2.1, K105; 1220 piksel = 375dp); boyu 4.3.2'de 4dp arttı (K108).
private val KAP_BOY = MehazTokens.Layout.NAV_HEIGHT.dp
private val KENAR = 23.4.dp
private val ALT_BOSLUK = 8.dp

/** Hap ile kabın arası. */
private val KAP_IC = MehazTokens.Layout.NAV_INNER_PADDING.dp
private val SIMGE_UST = 6.dp
private val SIMGE = MehazTokens.Layout.NAV_ICON.dp

/** Yazının taban çizgisi, hapın üstünden. */
private val YAZI_TABANI = 43.2.dp
private val YAZI = 12.dp

/** Sekmenin genişliği = sabit pay + yazı genişliğinin beşte ikisi; örnekte uzun adın hapı daha geniştir. */
private const val SABIT_PAY = 63f
private const val YAZI_PAYI = 0.4f

/** Alt çubuğun kapladığı yükseklik (gezinme çubuğu hariç; yüzen hap + alt boşluk). */
val ALT_CUBUK: Dp = KAP_BOY + ALT_BOSLUK

/**
 * Yüzen hap alt çubuk (K69; bugünkü biçimi K105, çerçevesi K107): dört sekme yuvarlak uçlu tek kapta; simge ve altında kalın adı. Seçilinin
 * arkasında ince çerçeveli, açık zeminli hap durur ve yeni sekmeye kayar. Yazı boyu sistem yazı ölçeğiyle büyümez, simgeye binmez.
 * Klavye açılınca çubuk altında kalır.
 */
@Composable
fun AltCubuk(
    sekmeler: List<MainDestination>,
    secili: MainDestination,
    onSec: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val renkler = MaterialTheme.colorScheme
    val sekil = RoundedCornerShape(50)
    // Çubuk ve hap, arama kutusuyla aynı ince çizgiyi taşır; rengi temaya uyar.
    val cerceve = BorderStroke(1.dp, LocalMehazColors.current.hairline)
    val yogunluk = LocalDensity.current
    val temel = MaterialTheme.typography.labelSmall.copy(fontSize = with(yogunluk) { YAZI.toSp() })
    val olcer = rememberTextMeasurer()
    val paylar = remember(sekmeler, temel, yogunluk) {
        sekmeler.map { d -> SABIT_PAY + YAZI_PAYI * with(yogunluk) { olcer.measure(d.label, temel.kalin(FontWeight.SemiBold)).size.width.toDp().value } }
    }
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = KENAR, end = KENAR, bottom = ALT_BOSLUK),
    ) {
        // 3.0.2 (K79): cam efekti açıkken arkadaki içerik bulanık görünür; kapalıyken opak yüzey (TASARIM.md 5).
        MehazGlassSurface(
            shape = sekil,
            shadowElevation = 0.dp,
            border = cerceve,
            modifier = Modifier.fillMaxWidth().yumusakGolge(sekil, yukseklik = 8.dp, koyuluk = 0.10f),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(KAP_BOY).padding(KAP_IC)) {
                val birim = maxWidth / paylar.sum()
                val sira = sekmeler.indexOf(secili).coerceAtLeast(0)
                val hapYeri by animateDpAsState(birim * paylar.take(sira).sum(), mehazTween(MehazTokens.MotionMs.INDICATOR), label = "hapYeri")
                val hapEni by animateDpAsState(birim * paylar[sira], mehazTween(MehazTokens.MotionMs.INDICATOR), label = "hapEni")
                Box(Modifier.offset(x = hapYeri).width(hapEni).fillMaxHeight().background(renkler.primary.copy(alpha = 0.10f), sekil).border(cerceve, sekil))
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    sekmeler.forEachIndexed { i, d ->
                        val etkin = d == secili
                        val renk by animateColorAsState(
                            if (etkin) renkler.onBackground else renkler.onSurface.copy(alpha = 0.78f),
                            animationSpec = mehazTween(MehazTokens.MotionMs.INDICATOR),
                            label = "simge",
                        )
                        val dokunma = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier
                                .width(birim * paylar[i])
                                .fillMaxHeight()
                                .selectable(selected = etkin, interactionSource = dokunma, indication = null, role = Role.Tab, onClick = { onSec(d) }),
                        ) {
                            Icon(
                                painterResource(if (etkin) d.doluIcon else d.icon),
                                contentDescription = null,
                                tint = renk,
                                modifier = Modifier.padding(top = SIMGE_UST).size(SIMGE),
                            )
                            BasicText(
                                d.label,
                                style = temel.kalin(if (etkin) FontWeight.SemiBold else FontWeight.Medium).copy(color = renk),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.paddingFromBaseline(top = YAZI_TABANI),
                            )
                        }
                    }
                }
            }
        }
    }
}
