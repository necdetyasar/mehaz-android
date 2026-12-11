package tr.mehaz.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.feature.hifz.AyetGorunumu
import tr.mehaz.app.domain.hifz.MushafBilgisi
import tr.mehaz.app.domain.hifz.TilavetPlani
import tr.mehaz.app.hifz.KuranMetniIsi
import tr.mehaz.app.hifz.TilavetCalar
import tr.mehaz.app.hifz.TilavetIsi

@Stable
class HifzState {
    /** Hıfz › Kur'an metni alt sayfası (yükle / başka dosya seç). */
    var metinSayfasi by mutableStateOf(false)

    /** Hıfz › Tilavet alt sayfası (ses ekle / kârî seç / sil). Görev 5.2. */
    var tilavetSayfasi by mutableStateOf(false)
}

/**
 * Hıfz sekmesi (K38: Görev 5.1 revizyonunda açıldı). Şimdilik yalnız çalışan kısım: Kur'an metni ve ayet
 * görünümü. Bugün, Gelişim ve diğer bölümler ilgili görevlerde eklenir; çalışmayan bölüm gösterilmez.
 */
@Composable
fun HifzScreen(padding: PaddingValues, state: HifzState) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        KuranMetniIsi.yenile(context)
        TilavetIsi.yenile(context)
        TilavetCalar.baglan(context)
    }
    val baski = KuranMetniIsi.baski

    if (state.metinSayfasi) {
        ScreenColumn(padding) {
            SubpageHeader("Kur'an metni", onBack = { state.metinSayfasi = false })
            KuranMetniBolumu()
        }
        return
    }
    if (state.tilavetSayfasi) {
        ScreenColumn(padding) {
            SubpageHeader("Tilavet", onBack = { state.tilavetSayfasi = false })
            TilavetBolumu()
        }
        return
    }
    if (!KuranMetniIsi.okundu || baski == null) {
        ScreenColumn(padding) {
            ScreenTitle("Hıfz")
            if (KuranMetniIsi.okundu) {
                Text(
                    "Ezber için önce Kur'an metnini yükle. Metin uygulamayla gelmez; Tanzil'den indirdiğin dosyayı seçersin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                KuranMetniBolumu()
            }
        }
        return
    }

    // Ayet listesi kendi kayar; ScreenColumn'un kaydırması içine konmaz.
    val yon = LocalLayoutDirection.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(
                start = padding.calculateStartPadding(yon),
                end = padding.calculateEndPadding(yon),
                top = padding.calculateTopPadding(),
            ),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = MehazTokens.Space.S.dp), verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("Hıfz")
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { state.tilavetSayfasi = true }) { Text("Tilavet") }
            TextButton(onClick = { state.metinSayfasi = true }) { Text("Kur'an metni") }
        }
        // A–B aralığı "s:a-s:a" metni olarak saklanır (ekran dönünce kalsın); yoksa görünen bölüm dinlenir.
        var aralikMetni by rememberSaveable { mutableStateOf<String?>(null) }
        val aralik = aralikMetni?.let(::aralikOku)
        var gorunen by remember { mutableStateOf(1..7) }
        AyetGorunumu(
            ayetleriGetir = { KuranMetniIsi.metin(context).ayetler(it) },
            modifier = Modifier.weight(1f),
            calan = (TilavetCalar.calan as? TilavetPlani.Oge.Ses)?.sira,
            aralik = aralik,
            onAralik = { aralikMetni = it?.let { r -> "${r.first}-${r.last}" } },
            onGorunen = { gorunen = it },
            altCubuk = {
                TilavetCubugu(
                    aralik = aralik ?: gorunen,
                    seciliAralik = aralik != null,
                    onSesEkle = { state.tilavetSayfasi = true },
                    modifier = Modifier.padding(bottom = padding.calculateBottomPadding() + MehazTokens.Space.S.dp),
                )
            },
        )
    }
}

private fun aralikOku(metin: String): IntRange? {
    val p = metin.split('-')
    val a = p.getOrNull(0)?.toIntOrNull() ?: return null
    val b = p.getOrNull(1)?.toIntOrNull() ?: return null
    val son = MushafBilgisi.sira(114, 6)
    return if (a in 1..son && b in a..son) a..b else null
}
