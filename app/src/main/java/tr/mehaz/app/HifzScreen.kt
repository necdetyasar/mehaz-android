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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.feature.hifz.AyetGorunumu
import tr.mehaz.app.hifz.KuranMetniIsi

@Stable
class HifzState {
    /** Hıfz › Kur'an metni alt sayfası (yükle / başka dosya seç). */
    var metinSayfasi by mutableStateOf(false)
}

/**
 * Hıfz sekmesi (K38: Görev 5.1 revizyonunda açıldı). Şimdilik yalnız çalışan kısım: Kur'an metni ve ayet
 * görünümü. Bugün, Gelişim ve diğer bölümler ilgili görevlerde eklenir; çalışmayan bölüm gösterilmez.
 */
@Composable
fun HifzScreen(padding: PaddingValues, state: HifzState) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { KuranMetniIsi.yenile(context) }
    val baski = KuranMetniIsi.baski

    if (state.metinSayfasi) {
        ScreenColumn(padding) {
            SubpageHeader("Kur'an metni", onBack = { state.metinSayfasi = false })
            KuranMetniBolumu()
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
            TextButton(onClick = { state.metinSayfasi = true }) { Text("Kur'an metni") }
        }
        AyetGorunumu(
            ayetleriGetir = { KuranMetniIsi.metin(context).ayetler(it) },
            altBosluk = PaddingValues(bottom = padding.calculateBottomPadding()),
        )
    }
}
