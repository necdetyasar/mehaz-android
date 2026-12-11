package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.IceAktarmaRaporu
import tr.mehaz.app.core.database.kitap.KitapSonucu
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.IceAktarmaDurumu
import java.text.NumberFormat
import java.util.Locale

private val TR = Locale.forLanguageTag("tr")
private fun sayi(n: Number): String = NumberFormat.getIntegerInstance(TR).format(n)

/** Menü › Yönetim › Kitap Ekle: Kütüphane.html içe aktarma (Görev 2.2c). */
@Composable
fun KitapEkleBolumu() {
    val context = LocalContext.current
    val durum = IceAktarma.durum
    val ozet = IceAktarma.ozet
    LaunchedEffect(Unit) { IceAktarma.ozetiYenile(context) }

    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) IceAktarma.baslat(context, uri)
    }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    SectionTitle("Kitap Ekle")
    CardColumn {
        Column(bosluk) {
            Text("Kütüphane.html içe aktar", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "Dosya telefondan seçilir; kitaplar uygulamanın içine kopyalanır, dosya hiçbir yere gönderilmez.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(MehazTokens.Space.S.dp))
            Text(
                text = when {
                    ozet == null -> "Kütüphane okunuyor…"
                    ozet.kitapSayisi == 0 -> "Henüz kitap eklenmedi."
                    else -> "Kütüphanede ${sayi(ozet.kitapSayisi)} kitap · ${sayi(ozet.sayfaSayisi)} sayfa"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        when (durum) {
            IceAktarmaDurumu.Bos, is IceAktarmaDurumu.Bitti, is IceAktarmaDurumu.Hata, IceAktarmaDurumu.IptalEdildiDurum -> {
                Button(
                    onClick = { secici.launch(arrayOf("text/html", "application/octet-stream", "*/*")) },
                    modifier = bosluk.fillMaxWidth(),
                ) { Text("Dosya seç") }
            }
            else -> Ilerleme(durum)
        }
        when (durum) {
            is IceAktarmaDurumu.Bitti -> Rapor(durum.rapor)
            is IceAktarmaDurumu.Hata -> Text(
                text = durum.mesaj,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = bosluk,
            )
            IceAktarmaDurumu.IptalEdildiDurum -> Text(
                text = "İptal edildi. Tamamlanan kitaplar kaldı, yarım kalan kitaptan hiçbir şey eklenmedi.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = bosluk,
            )
            else -> Unit
        }
    }

    if (ozet != null && ozet.kitapSayisi > 0) {
        SectionTitle("Eklenen kitaplar")
        CardColumn {
            ozet.kitaplar.forEach { (ad, sayfa) ->
                Row(bosluk.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(ad, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text("${sayi(sayfa)} sayfa", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                text = "Kitaplar Kütüphane sekmesinde raflarda; ilim dalı ve diğer bilgiler kapağa uzun basıp \"Bilgileri düzenle\" ile seçilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = bosluk,
            )
        }
    }
}

@Composable
private fun Ilerleme(durum: IceAktarmaDurumu) {
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)
    Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        val (yazi, oran) = when (durum) {
            is IceAktarmaDurumu.Kopyalaniyor -> {
                val mb = durum.okunanBayt / (1024 * 1024)
                val t = durum.toplamBayt
                if (t != null && t > 0) "Dosya kopyalanıyor… ${sayi(mb)} / ${sayi(t / (1024 * 1024))} MB" to (durum.okunanBayt.toFloat() / t)
                else "Dosya kopyalanıyor… ${sayi(mb)} MB" to null
            }
            IceAktarmaDurumu.Taraniyor -> "Kitap listesi okunuyor…" to null
            is IceAktarmaDurumu.Aktariliyor ->
                "Kitap ${durum.kitapSirasi}/${durum.kitapSayisi}: ${durum.kitapAdi}\n${sayi(durum.sayfa)} / ${sayi(durum.toplamSayfa)} sayfa" to
                    (if (durum.toplamSayfa > 0) durum.sayfa.toFloat() / durum.toplamSayfa else null)
            else -> "" to null
        }
        Text(yazi, style = MaterialTheme.typography.bodyMedium)
        if (oran != null) LinearProgressIndicator(progress = { oran.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = { IceAktarma.iptal() }, modifier = Modifier.fillMaxWidth()) { Text("İptal") }
    }
}

@Composable
private fun Rapor(rapor: IceAktarmaRaporu) {
    val extra = LocalMehazColors.current
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp)
    Column(Modifier.padding(vertical = MehazTokens.Space.S.dp)) {
        val baslik = when {
            rapor.iptalEdildi -> "İptal edildi: ${sayi(rapor.eklenenKitap)} kitap, ${sayi(rapor.eklenenSayfa)} sayfa eklendi"
            rapor.eklenenKitap == 0 && rapor.kitaplar.all { it.durum == KitapSonucu.Durum.ZATEN_VAR } ->
                "Bu dosya zaten eklenmiş; kopya oluşturulmadı"
            else -> "${sayi(rapor.eklenenKitap)} kitap, ${sayi(rapor.eklenenSayfa)} sayfa eklendi"
        }
        Text(baslik, style = MaterialTheme.typography.titleSmall, modifier = bosluk)
        rapor.kitaplar.forEach { k ->
            val (etiket, renk) = when (k.durum) {
                KitapSonucu.Durum.EKLENDI -> "eklendi" to extra.success
                KitapSonucu.Durum.ZATEN_VAR -> "zaten var" to MaterialTheme.colorScheme.onSurfaceVariant
                KitapSonucu.Durum.ATLANDI -> "atlandı" to MaterialTheme.colorScheme.onSurfaceVariant
                KitapSonucu.Durum.HATA -> "eklenemedi" to MaterialTheme.colorScheme.error
                KitapSonucu.Durum.IPTAL -> "eklenmedi" to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Column(bosluk.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(k.baslik, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("${sayi(k.sayfaSayisi)} sayfa · $etiket", style = MaterialTheme.typography.bodySmall, color = renk)
                }
                k.aciklama?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (rapor.temizlenenOge > 0) {
            Text(
                text = "Güvenlik temizliği: ${sayi(rapor.temizlenenOge)} izinsiz HTML öğesi atıldı (yazı korunur).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = bosluk,
            )
        }
        if (rapor.bilinmeyenBlok > 0) {
            Text(
                text = "${sayi(rapor.bilinmeyenBlok)} blok tanınmayan türde; olduğu gibi saklandı, okuyucuda başlık gibi görünür.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = bosluk,
            )
        }
    }
}
