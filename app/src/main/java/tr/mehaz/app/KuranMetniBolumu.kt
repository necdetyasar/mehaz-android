package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.hifz.KuranMetniDurumu
import tr.mehaz.app.hifz.KuranMetniIsi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Menü › Yönetim › Kur'an metni (Görev 5.1). Tanzil dosyası dosya seçiciyle verilir; denetlenip `hifz.db`'ye
 * yazılır. Hıfz sekmesi Görev 5.6'da görünene kadar ayet görünümü buradan açılır.
 */
@Composable
fun KuranMetniBolumu(onAyetleriAc: () -> Unit) {
    val context = LocalContext.current
    val durum = KuranMetniIsi.durum
    val baski = KuranMetniIsi.baski
    LaunchedEffect(Unit) { KuranMetniIsi.yenile(context) }
    DisposableEffect(Unit) { onDispose { KuranMetniIsi.basariyiKaldir() } }

    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) KuranMetniIsi.yukle(context, uri)
    }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    SectionTitle("Kur'an metni")
    CardColumn {
        Text(
            text = when {
                !KuranMetniIsi.okundu -> "Okunuyor…"
                baski == null -> "Yüklü değil. tanzil.net/download sayfasından Uthmani veya Simple metni " +
                    "\"Text (with aya numbers)\" ya da XML olarak indir, sonra buradan seç."
                else -> "${baski.baslik} · 6.236 ayet · " +
                    SimpleDateFormat("d.MM.yyyy", Locale.forLanguageTag("tr")).format(Date(baski.eklendi))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = bosluk,
        )
        Box(bosluk) {
            if (durum == KuranMetniDurumu.Yukleniyor) {
                IlerlemeDugmesi("Metin denetleniyor", null, null)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    if (baski != null) {
                        Button(onClick = onAyetleriAc, modifier = Modifier.weight(1f)) { Text("Ayetleri aç") }
                        OutlinedButton(
                            onClick = { secici.launch(arrayOf("text/plain", "text/xml", "application/xml", "*/*")) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Dosya seç") }
                    } else {
                        Button(
                            onClick = { secici.launch(arrayOf("text/plain", "text/xml", "application/xml", "*/*")) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Dosya seç") }
                    }
                }
            }
        }
        when (durum) {
            is KuranMetniDurumu.Bitti -> SonucSatiri(durum.yazi, basarili = true, modifier = bosluk)
            is KuranMetniDurumu.Hata -> SonucSatiri(durum.mesaj, basarili = false, modifier = bosluk)
            else -> Unit
        }
    }
}
