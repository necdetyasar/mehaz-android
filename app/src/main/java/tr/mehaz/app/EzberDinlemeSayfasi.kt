package tr.mehaz.app

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.designsystem.MehazFonts
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.ezber.EzberDenetimi
import tr.mehaz.app.ezber.EzberDinleme
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.ses.Dinleyici
import tr.mehaz.app.ses.ModelGerek
import tr.mehaz.app.ses.mikrofonIzniyle

/** Ezberini ezberden okur, atladığı ve farklı okuduğu kelimeler mushafta işaretlenir (3.5.0, K92). */
@Composable
internal fun EzberDinlemeSayfasi(b: Ezber.Bolum, onGeri: () -> Unit, onModeller: () -> Unit, onDegerlendir: (String) -> Unit) {
    val context = LocalContext.current
    val r = MaterialTheme.colorScheme
    var gerek by remember { mutableStateOf(false) }
    // Ekran dönünce dinleme sürer; sayfadan çıkınca biter.
    DisposableEffect(b.id) {
        if (EzberDinleme.sonuc?.id != b.id) EzberDinleme.temizle()
        onDispose { if ((context as? Activity)?.isChangingConfigurations != true) EzberDinleme.birak() }
    }
    val basla = mikrofonIzniyle { EzberDinleme.basla(context, b) }
    val bas = { if (Modeller.liste != null && ModelRolu.EZBER !in Modeller.secili) gerek = true else basla() }
    SubpageHeader(b.baslik, onGeri)
    val dinliyor = EzberDinleme.dinlenen == b.id
    val s = EzberDinleme.sonuc?.takeIf { it.id == b.id && !dinliyor }
    when {
        dinliyor -> Column(Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.XXL.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XL.dp)) {
            val bitiyor = Dinleyici.hal == Dinleyici.Hal.YAZIYOR
            Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                Surface(shape = CircleShape, color = r.primary.copy(alpha = 0.18f), modifier = Modifier.size(84.dp).scale(1f + 0.4f * Dinleyici.seviye)) {}
                if (bitiyor) CircularProgressIndicator(Modifier.size(32.dp)) else Icon(painterResource(MehazIcons.mic), contentDescription = null, tint = r.primary, modifier = Modifier.size(36.dp))
            }
            Text(if (bitiyor) "Karşılaştırılıyor" else EzberDinleme.yer ?: "Dinliyorum", style = MaterialTheme.typography.titleMedium)
            Button(onClick = EzberDinleme::bitir, enabled = !bitiyor, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Bitir") }
        }
        s != null -> Sonuc(s, bas) { onDegerlendir(s.yerler) }
        else -> {
            Not("Mushafa bakmadan sesli oku. Atladığın ve farklı okuduğun kelimeler işaretlenir. Hareke ve tecvid denetlenmez; son söz hocanındır.")
            Button(onClick = bas, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Okumaya başla") }
        }
    }
    if (!dinliyor) EzberDinleme.hata?.let { Not(it, renk = r.error) }
    if (gerek) ModelGerek(listOf(ModelRolu.EZBER), onModeller) { gerek = false }
}

@Composable
private fun Sonuc(s: EzberDinleme.Sonuc, onYeniden: () -> Unit, onDegerlendir: () -> Unit) {
    var hepsi by remember(s) { mutableStateOf(false) }
    val hatali = s.ayetler.filter { it.hatali }
    val okunmayan = s.ayetler.count { it.okunmadi }
    AyarGrubu({
        Column(Modifier.padding(MehazTokens.Space.XL.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Text(s.ozet, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (s.okunan > 0 && okunmayan > 0) Text("$okunmayan ayet okunmadı", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    })
    if (s.okunan > 0) {
        val l = if (hepsi) s.ayetler.filter { !it.okunmadi } else hatali
        if (l.isNotEmpty()) {
            Not("Kırmızı: atlandı · Altı çizili: farklı okundu. Dinleme yanılabilir, mushaftan bak.")
            // Bir cüz uzun olabilir: ekrana en çok bu kadarı dizilir, işaretliler hep önce gelir.
            AyarGrubuListe(l.take(EN_COK_AYET)) { AyetSatiri(it) }
        }
        TextButton(onClick = { hepsi = !hepsi }, modifier = Modifier.fillMaxWidth()) { Text(if (hepsi) "Yalnız işaretliler" else "Okuduğum ayetler") }
        Button(onClick = onDegerlendir, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Değerlendir") }
    }
    OutlinedButton(onClick = onYeniden, modifier = Modifier.fillMaxWidth()) { Text("Yeniden oku") }
}

@Composable
private fun AyetSatiri(a: EzberDinleme.AyetSonucu) {
    val r = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.L.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        Text(tr.mehaz.app.ezber.yerAdi(a.sure, a.no), style = MaterialTheme.typography.labelMedium, color = r.onSurfaceVariant)
        Text(
            buildAnnotatedString {
                a.kelimeler.forEachIndexed { i, k ->
                    if (i > 0) append(' ')
                    when (k.hal) {
                        EzberDenetimi.Hal.ATLANDI -> withStyle(SpanStyle(color = r.error, background = r.error.copy(alpha = 0.12f))) { append(k.metin) }
                        EzberDenetimi.Hal.FARKLI -> withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(k.metin) }
                        EzberDenetimi.Hal.OKUNMADI -> withStyle(SpanStyle(color = r.onSurface.copy(alpha = 0.45f))) { append(k.metin) }
                        EzberDenetimi.Hal.TUTTU -> append(k.metin)
                    }
                }
            },
            style = TextStyle(fontFamily = MehazFonts.quran, fontSize = 26.sp, lineHeight = 56.sp, textDirection = TextDirection.Rtl, textAlign = TextAlign.Start, localeList = LocaleList("ar"), color = r.onSurface),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val EN_COK_AYET = 80
