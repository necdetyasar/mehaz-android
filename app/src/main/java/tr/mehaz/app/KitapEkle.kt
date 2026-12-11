package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.IceAktarmaRaporu
import tr.mehaz.app.core.database.kitap.KitapSonucu
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.IceAktarmaDurumu
import java.text.NumberFormat
import java.util.Locale

private val TR = Locale.forLanguageTag("tr")
private fun sayi(n: Number): String = NumberFormat.getIntegerInstance(TR).format(n)

/**
 * Menü › Yönetim › Kitap Ekle (Görev 2.2c; sade düzen Görev 4.2c, K36): tek satır özet ve "Dosya seç".
 * Aktarma sürerken düğme ilerlemeyi gösterir; bitince her kitap tik veya çarpıyla listelenir. Ekrandan
 * çıkınca başarılı olanlar kaybolur, eklenemeyenler sebebiyle kalır. Arama dizini yalnız hazırlanırken
 * veya sorun varsa görünür.
 */
@Composable
fun KitapEkleBolumu() {
    val context = LocalContext.current
    val durum = IceAktarma.durum
    val ozet = IceAktarma.ozet
    LaunchedEffect(Unit) { IceAktarma.ozetiYenile(context) }
    DisposableEffect(Unit) { onDispose { IceAktarma.basarililariKaldir() } }

    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) IceAktarma.baslat(context, uri)
    }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    SectionTitle("Kitap Ekle")
    CardColumn {
        Text(
            text = when {
                ozet == null -> "Kütüphane okunuyor…"
                ozet.kitapSayisi == 0 -> "Henüz kitap yok. Kütüphane.html dosyasını seç."
                else -> "${sayi(ozet.kitapSayisi)} kitap · ${sayi(ozet.sayfaSayisi)} sayfa"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = bosluk,
        )
        Box(bosluk) {
            when (durum) {
                is IceAktarmaDurumu.Kopyalaniyor -> {
                    val t = durum.toplamBayt
                    IlerlemeDugmesi("Dosya kopyalanıyor", if (t != null && t > 0) durum.okunanBayt.toFloat() / t else null, { IceAktarma.iptal() })
                }
                IceAktarmaDurumu.Taraniyor -> IlerlemeDugmesi("Kitap listesi okunuyor", null, { IceAktarma.iptal() })
                is IceAktarmaDurumu.Aktariliyor -> IlerlemeDugmesi(
                    "${durum.kitapSirasi}/${durum.kitapSayisi} · ${durum.kitapAdi}",
                    if (durum.toplamSayfa > 0) durum.sayfa.toFloat() / durum.toplamSayfa else null,
                    { IceAktarma.iptal() },
                )
                else -> Button(
                    onClick = { secici.launch(arrayOf("text/html", "application/octet-stream", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Dosya seç") }
            }
        }
        when (durum) {
            is IceAktarmaDurumu.Bitti -> Rapor(durum.rapor)
            is IceAktarmaDurumu.Hata -> SonucSatiri(durum.mesaj, basarili = false, modifier = bosluk)
            IceAktarmaDurumu.IptalEdildiDurum -> SonucSatiri("İptal edildi; yarım kalan kitap eklenmedi.", basarili = false, modifier = bosluk)
            else -> Unit
        }
        AramaDiziniDurumu()
    }
}

/** Her kitap bir satır: eklendiyse yeşil tik, eklenemediyse kırmızı çarpı ve sebep. */
@Composable
private fun Rapor(rapor: IceAktarmaRaporu) {
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp)
    Column(Modifier.padding(vertical = MehazTokens.Space.XS.dp)) {
        rapor.kitaplar.filter { it.durum != KitapSonucu.Durum.IPTAL }.forEach { k ->
            val basarili = k.durum == KitapSonucu.Durum.EKLENDI || k.durum == KitapSonucu.Durum.ZATEN_VAR
            val ek = when (k.durum) {
                KitapSonucu.Durum.EKLENDI -> "${sayi(k.sayfaSayisi)} sayfa"
                KitapSonucu.Durum.ZATEN_VAR -> "zaten vardı"
                else -> k.aciklama ?: "eklenemedi"
            }
            SonucSatiri("${k.baslik} · $ek", basarili, modifier = bosluk)
        }
        val notlar = listOfNotNull(
            rapor.temizlenenOge.takeIf { it > 0 }?.let { "${sayi(it)} izinsiz HTML öğesi atıldı (yazı korunur)" },
            rapor.bilinmeyenBlok.takeIf { it > 0 }?.let { "${sayi(it)} blok tanınmayan türde, olduğu gibi saklandı" },
        )
        if (notlar.isNotEmpty()) {
            Text(notlar.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = bosluk)
        }
    }
}

/** Arama dizini yalnız hazırlanırken veya sorun varsa görünür (kalıcı yeri Sistem, Görev 4.3). */
@Composable
private fun AramaDiziniDurumu() {
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)
    when (val d = AramaDizinleyici.durum) {
        is DizinDurumu.Hazirlaniyor -> Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
            Text(
                "Arama dizini hazırlanıyor · ${sayi(d.hazirSayfa)} / ${sayi(d.toplamSayfa)} sayfa",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(
                progress = { if (d.toplamSayfa > 0) d.hazirSayfa.toFloat() / d.toplamSayfa else 0f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        is DizinDurumu.YerYok -> SonucSatiri("Arama dizini durdu: telefonda yer az (en az 300 MB gerekir).", basarili = false, modifier = bosluk)
        is DizinDurumu.Hata -> SonucSatiri(d.mesaj, basarili = false, modifier = bosluk)
        else -> Unit
    }
}
