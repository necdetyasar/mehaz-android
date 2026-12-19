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

/**
 * Ayarlar › Kitaplar (1.23.0 K64 "Kurulum"; 2.0.0 K69 sadeleşti): kitap ekleme, arşiv, arama dizini durumu.
 * Eski açıklama: yapılacak işler tek sayfada, sırayla. Önce Modeller (bir kere eklenir), sonra
 * Kitaplar ve Dizinler (sık kullanılır). Kitap ya da model eklenince dizin kendiliğinden başlamaz; Dizinler › Başlat.
 * PDF/TXT (v3.0), OCR (v3.5) ve İşlem Merkezi (v3.0) önizlemedir.
 */
@Composable
fun ColumnScope.KurulumSayfasi(
    arsivSayisi: Int,
    onBack: () -> Unit,
    onArsiv: () -> Unit,
    onIslemMerkezi: () -> Unit,
) {
    // 2.0.0 (K69): Modeller ve anlam dizini kalktı; kelime dizini kitap eklenince kendiliğinden kurulur.
    SubpageHeader("Kitaplar", onBack)
    KitapEkleBolumu()
    CardColumn {
        OnizlemeSatiri(
            "Arşiv",
            if (arsivSayisi > 0) "Raftan kaldırılan ${sayiYaz(arsivSayisi)} kitap" else "Raftan kaldırılan kitap yok",
            null,
            onClick = onArsiv,
        )
        OnizlemeSatiri("PDF, TXT ve taranmış PDF", "Kitaba dönüştürme ve OCR", Surum.V3_0, onClick = onIslemMerkezi)
        Not("Kitap silmek için: Kütüphane'de kapağa uzun bas › Kitabı sil.")
    }
    SectionTitle("Arama dizini")
    AramaDiziniKarti()
}

/** 2.0.0 (K69): kelime dizininin durumu (düğme yok; kendiliğinden kurulur ve kaldığı yerden sürer). */
@Composable
private fun AramaDiziniKarti() {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { tr.mehaz.app.dizin.Dizinler.baslat(context) }
    val d = tr.mehaz.app.kutuphane.AramaDizinleyici.durum
    CardColumn {
        Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp)) {
            Text(
                when (d) {
                    is tr.mehaz.app.kutuphane.DizinDurumu.Hazir -> "Hazır · ${sayiYaz(d.toplamSayfa)} sayfa aranabilir"
                    is tr.mehaz.app.kutuphane.DizinDurumu.Hazirlaniyor -> "Hazırlanıyor · ${sayiYaz(d.hazirSayfa)} / ${sayiYaz(d.toplamSayfa)} sayfa"
                    is tr.mehaz.app.kutuphane.DizinDurumu.BaslatBekliyor -> "Hazırlanıyor · ${sayiYaz(d.hazirSayfa)} / ${sayiYaz(d.toplamSayfa)} sayfa"
                    is tr.mehaz.app.kutuphane.DizinDurumu.YerYok -> "Telefonda yer az olduğu için durdu; biraz yer aç."
                    is tr.mehaz.app.kutuphane.DizinDurumu.Hata -> d.mesaj
                    tr.mehaz.app.kutuphane.DizinDurumu.Bilinmiyor -> "Denetleniyor…"
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            val oran = when (d) {
                is tr.mehaz.app.kutuphane.DizinDurumu.Hazirlaniyor -> d.hazirSayfa.toFloat() / d.toplamSayfa.coerceAtLeast(1)
                is tr.mehaz.app.kutuphane.DizinDurumu.BaslatBekliyor -> d.hazirSayfa.toFloat() / d.toplamSayfa.coerceAtLeast(1)
                else -> null
            }
            if (oran != null) DuzCubuk(oran, Modifier.padding(top = MehazTokens.Space.S.dp))
            Text(
                "Kitap eklenince kelime dizini kendiliğinden hazırlanır; bitince bütün kitaplarda aranır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = MehazTokens.Space.S.dp),
            )
        }
    }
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
        "İşler telefon kilitliyken de kaldığı yerden sürer; model çalışırken bekler.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
