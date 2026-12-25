package tr.mehaz.app

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazFonts
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.ezber.BenzerAyetler
import tr.mehaz.app.ezber.Mushaf
import tr.mehaz.app.ezber.yerAdi

/** Bölümdeki ayetlerin mushaftaki benzerleri: üstte bölümdeki, altta karışan; farklı kelimeler boyalı (3.8.0, K95). */
@Composable
internal fun BenzerAyetSayfasi(b: Ezber.Bolum, onGeri: () -> Unit) {
    val context = LocalContext.current
    SubpageHeader("Benzeyen ayetler", onGeri)
    val sonuc by produceState<Result<List<BenzerAyetler.Cift>>?>(null, b.id) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val m = Mushaf.oku(context)
                BenzerAyetler(m).bul(Mushaf.ayetler(m, Mushaf.yer(b)!!))
            }.onFailure { Log.e("MehazEzber", "Benzer ayet aranamadı", it) }
        }
    }
    var kac by remember { mutableIntStateOf(ADIM) }
    val r = sonuc ?: run { LinearProgressIndicator(Modifier.fillMaxWidth()); return }
    val l = r.getOrElse { Not("Mushaf açılamadı", renk = MaterialTheme.colorScheme.error); return }
    if (l.isEmpty()) { Not("${b.baslik}: benzeyen ayet bulunamadı"); return }
    Not("${b.baslik} · ${sayiYaz(l.size)} benzerlik · Boyalı kelimeler farktır")
    l.take(kac).forEach { c ->
        AyarGrubu({
            Column(Modifier.fillMaxWidth().padding(MehazTokens.Space.XL.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                Taraf(c.benim)
                HorizontalDivider(color = LocalMehazColors.current.border)
                Taraf(c.obur)
            }
        })
    }
    if (l.size > kac) TextButton(onClick = { kac += ADIM }, modifier = Modifier.fillMaxWidth()) { Text("Daha fazla göster") }
}

@Composable
private fun Taraf(t: BenzerAyetler.Taraf) {
    val r = MaterialTheme.colorScheme
    Text(yerAdi(t.ayet.sure, t.ayet.no), style = MaterialTheme.typography.labelMedium, color = r.onSurfaceVariant)
    Text(
        buildAnnotatedString {
            t.kelimeler.forEachIndexed { i, k ->
                if (i > 0) append(' ')
                if (i in t.fark) withStyle(SpanStyle(background = r.primary.copy(alpha = 0.2f))) { append(k) } else append(k)
            }
        },
        style = TextStyle(fontFamily = MehazFonts.quran, fontSize = 24.sp, lineHeight = 52.sp, textDirection = TextDirection.Rtl, textAlign = TextAlign.Start, localeList = LocaleList("ar"), color = r.onSurface),
        modifier = Modifier.fillMaxWidth(),
    )
}

private const val ADIM = 20
