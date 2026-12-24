package tr.mehaz.app.okuyucu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazFonts
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.mim.KirikMana
import tr.mehaz.app.mim.ManaServisi

/** Okuyucunun altından açılan Mana kartı (3.2.0, K82); 3.7.0, K94): Arapça ve kırık manası. */
@Composable
internal fun ManaKarti(d: ManaServisi.Durum, altBosluk: Int, onYeniden: () -> Unit, onDurdur: () -> Unit, onKapat: () -> Unit) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val kucuk = MaterialTheme.typography.bodySmall
    val yatay = MehazTokens.Space.L.dp
    Surface(
        Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.62f).dp),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), color = c.surface, contentColor = c.onSurface, shadowElevation = 12.dp,
    ) {
        Column(Modifier.padding(bottom = altBosluk.dp)) {
            Row(Modifier.padding(start = yatay, end = MehazTokens.Space.S.dp, top = MehazTokens.Space.S.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Mana", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                if (d.asama != null) TextButton(onClick = onDurdur) { Text("Durdur") }
                else {
                    if (d.not != null) TextButton(onClick = onYeniden) { Text("Devam") }
                    if (d.biten > 0) TextButton(onClick = { tr.mehaz.app.panoyaKopyala(context, "Me'haz", kopya(d)) }) { Text("Kopyala") }
                }
                TextButton(onClick = onKapat) { Text("Kapat") }
            }
            ManaIlerlemesi(d, Modifier.padding(start = yatay, end = yatay, bottom = MehazTokens.Space.S.dp))
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = yatay, end = yatay, bottom = MehazTokens.Space.L.dp),
                verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
            ) {
                Text("Yapay zekâ yazdı, yanılabilir", style = kucuk, color = c.onSurfaceVariant)
                if (d.ocr) Text("OCR – kontrol edilmedi", style = kucuk, color = c.onSurfaceVariant)
                if (!d.sayfadaVar) Text("Seçim, sayfadaki metinle tam eşleşmedi", style = kucuk, color = c.onSurfaceVariant)
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                        d.parcalar.forEachIndexed { i, p -> Kisim(i, p, d) }
                    }
                }
                d.not?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

/** Kartın üstünde sabit: kaç kısımdan kaçı bitti; bitince "Tamamlandı" (3.2.1, K83). */
@Composable
private fun ManaIlerlemesi(d: ManaServisi.Durum, modifier: Modifier) {
    val n = d.parcalar.size
    val yazi = MaterialTheme.typography.bodyMedium
    Column(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
        if (d.bitti) {
            val yesil = LocalMehazColors.current.success
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(MehazIcons.check), contentDescription = null, tint = yesil, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Text(if (n > 1) "Tamamlandı · $n kısım" else "Tamamlandı", style = yazi, color = yesil, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(listOfNotNull(if (n > 1) "${d.biten} / $n kısım" else null, d.asama ?: "Yarım kaldı").joinToString(" · "), Modifier.weight(1f), style = yazi)
                if (d.asama != null) tr.mehaz.app.PilIsisi()
            }
            LinearProgressIndicator(progress = { d.biten.toFloat() / n.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Seçimin bir kısmı. */
@Composable
private fun Kisim(i: Int, p: ManaServisi.Parca, d: ManaServisi.Durum) {
    val c = MaterialTheme.colorScheme
    val kucuk = MaterialTheme.typography.bodySmall
    val cok = d.parcalar.size > 1
    val sirada = p.satirlar == null && d.asama != null && i > d.parcalar.indexOfFirst { it.satirlar == null }
    if (cok) Baslik("${i + 1}. kısım" + if (sirada) " · sırada" else "")
    val s = p.satirlar
    if (s.isNullOrEmpty()) {
        Arapca(p.arapca, Modifier.fillMaxWidth())
        if (s != null) Text("İbarelere ayrılamadı", style = kucuk, color = c.onSurfaceVariant)
    } else {
        s.forEach { KirikSatir(it) }
    }
}

@Composable
private fun Baslik(s: String) =
    Text(s, Modifier.padding(top = MehazTokens.Space.S.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Arapca(s: String, modifier: Modifier) = Text(
    s, modifier,
    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = MehazFonts.arabic, fontSize = 21.sp, lineHeight = 36.sp, textDirection = TextDirection.Rtl, textAlign = TextAlign.Start),
)

@Composable
private fun KirikSatir(s: KirikMana.Satir) {
    val c = MaterialTheme.colorScheme
    Column {
        // Arapça sağda, manası solda: göz sağdan sola iner.
        Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.mana ?: "mana verilmedi", style = MaterialTheme.typography.bodyMedium, color = if (s.mana == null) c.onSurfaceVariant else c.onSurface)
                s.uyari?.let { Text("Kontrol et: $it", style = MaterialTheme.typography.bodySmall, color = c.error) }
            }
            Arapca(s.arapca, Modifier.weight(1f))
        }
        HorizontalDivider(color = c.outlineVariant)
    }
}

private fun kopya(d: ManaServisi.Durum): String = buildString {
    append(d.metin).append("\n\n")
    d.parcalar.flatMap { it.satirlar.orEmpty() }.forEach { append(it.arapca).append(" = ").append(it.mana ?: "—").append('\n') }
    append("\n(Yapay zekâ yazdı, yanılabilir; kaynak değildir.)")
    if (d.ocr) append("\n(OCR – kontrol edilmedi)")
}
