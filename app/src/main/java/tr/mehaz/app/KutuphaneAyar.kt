package tr.mehaz.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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

/**
 * Ayarlar › Kütüphane (K42; K60: Kütüphane ⚙ buraya taşındı): kitapları ilgilendiren her şey. Kitap ekle ve depolama gerçek;
 * PDF/TXT (v3.0), OCR (v3.5) ve İşlem Merkezi (v3.0) önizlemedir.
 */
@Composable
fun KutuphaneAyarSayfasi(
    arsivSayisi: Int,
    onBack: () -> Unit,
    onArsiv: () -> Unit,
    onIslemMerkezi: () -> Unit,
    onKelimeDizini: () -> Unit,
    onAnlamDizini: () -> Unit,
) {
    SubpageHeader("Kütüphane", onBack)
    KitapEkleBolumu()
    CardColumn {
        OnizlemeSatiri("PDF veya TXT ekle", "Metinli PDF ve düz metin kitaba dönüşür", Surum.V3_0)
        OnizlemeSatiri("Taranmış PDF (OCR)", "Resim sayfalar metne çevrilir", Surum.V3_5)
        OnizlemeSatiri("İşlem Merkezi", "Süren dönüştürme ve OCR işleri", Surum.V3_0, onClick = onIslemMerkezi)
    }
    SectionTitle("Kitaplar")
    CardColumn {
        OnizlemeSatiri(
            "Arşiv",
            if (arsivSayisi > 0) "Raftan kaldırılan ${sayiYaz(arsivSayisi)} kitap" else "Raftan kaldırılan kitap yok",
            null,
            onClick = onArsiv,
        )
        OnizlemeSatiri("Kitap sil", "Kapağa uzun bas › Kitabı sil. Notların ve vurguların ayrıca sorulur.", null)
    }
    SectionTitle("Arama dizini")
    CardColumn {
        OnizlemeSatiri("Kelime dizini", "Bul'un Lafız araması · denetim ve yeniden kurma Sistem'de", null, onClick = onKelimeDizini)
        OnizlemeSatiri("Anlam dizini", "Hibrit ve Sor için · anlam modeliyle hazırlanır", null, onClick = onAnlamDizini)
    }
    DepolamaKarti()
    Text(
        "Yedek ve geri yükleme: Ayarlar › Yedek ve geri yükleme.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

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
        Box(Modifier.weight(1f)) { SubpageHeader("İşlem Merkezi", onBack) }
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
                LinearProgressIndicator(progress = { i.oran }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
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
        "İşler telefon kilitliyken de kaldığı yerden sürer; model çalışırken bekler.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
