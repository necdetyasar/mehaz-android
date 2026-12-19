package tr.mehaz.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazTokens

private data class OrnekIs(val ad: String, val durum: String, val oran: Float, val dugme: String)

private val ORNEK_ISLER = listOf(
    OrnekIs("[PDF kitap].pdf", "Kitap biçimine dönüştürülüyor · sayfa 84/210", 0.40f, "Duraklat"),
    OrnekIs("[Taranmış kitap].pdf", "OCR · sayfa 12/320", 0.04f, "Duraklat"),
    OrnekIs("[Notlar].txt", "Bitti · aranabilir", 1f, "Aç"),
)

/** Kütüphane ⚙ › İşlem Merkezi: tamamen önizleme (v3.0, OCR v3.5); işler örnektir. */
@Composable
fun IslemMerkeziOnizlemesi(onBack: () -> Unit) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SubpageHeader("İçe aktarma", onBack) }
        OnizlemeEtiketi(Surum.V3_0)
    }
    CardColumn {
        OnizlemeSatiri("PDF / TXT ekle", null, Surum.V3_0)
        OnizlemeSatiri("Taranmış PDF ekle", "OCR ile metne çevrilir", Surum.V3_5)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle("Süren işler")
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        OrnekEtiketi()
    }
    CardColumn {
        ORNEK_ISLER.forEach { i ->
            Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(i.ad, style = MaterialTheme.typography.bodyLarge)
                        Text(i.durum, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { gelecekUyarisi(context, Surum.V3_0) }) { Text(i.dugme) }
                }
                DuzCubuk(i.oran, Modifier.padding(top = 4.dp))
            }
        }
    }
    SectionTitle("Kontrol bekleyen OCR sayfaları")
    CardColumn {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("OCR – kontrol edilmedi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                OrnekEtiketi()
            }
            Text("[Eser adı] · s. [..]", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Sayfa görüntüsü ile okunan metin yan yana açılır; düzeltip \"Kontrol edildi\" dersin. " +
                    "Kontrol edilmemiş metin kaynak olarak kullanılırken bu etiketi taşır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { gelecekUyarisi(context, Surum.V3_5) }) { Text("Kontrol et ›") }
        }
    }
    Text(
        "İşler telefon kilitliyken de kaldığı yerden sürer.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
