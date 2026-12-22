package tr.mehaz.app

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.mim.AnlamDizinleyici
import tr.mehaz.app.mim.Ceviri
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.mim.SonucIsaretleri
import tr.mehaz.app.mim.TaramaDurumu

/** Sor'un başlangıç ekranında, kutunun altında: model yoksa ya da tarama sürüyorsa tek satır bilgi. */
@Composable
internal fun SorHazirligi(onMimAyari: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Modeller.yukle(context) }
    val metin = when {
        Modeller.liste == null -> null
        ModelRolu.ANLAM !in Modeller.secili -> "Sor için önce bir model ekle"
        else -> when (val d = AnlamDizinleyici.durum) {
            is TaramaDurumu.Suruyor -> "Kitaplar taranıyor · %${yuzde(d.hazir, d.toplam)}"
            is TaramaDurumu.Bekliyor -> "Tarama bekliyor · ${d.sebep}"
            is TaramaDurumu.Durduruldu -> "Tarama durduruldu · %${yuzde(d.hazir, d.toplam)}"
            is TaramaDurumu.Hata -> "Tarama durdu"
            else -> null
        }
    } ?: return
    TextButton(onClick = onMimAyari) { Text(metin, textAlign = TextAlign.Center) }
}

internal fun yuzde(hazir: Int, toplam: Int): Int = if (toplam <= 0) 0 else (hazir * 100L / toplam).toInt()

/** Sor sonuçlarının üstü: kaç yer, Arapça sorunun durumu, taranmamış kitap uyarısı. */
@Composable
internal fun SorBasligi(s: AramaSonucu.Anlam, yeniVar: Boolean, onYeni: () -> Unit) {
    val gri = MaterialTheme.colorScheme.onSurfaceVariant
    val kucuk = MaterialTheme.typography.bodySmall
    val r = s.sor
    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
        Text(
            if (r.yerler.isEmpty() && r.ceviri == Ceviri.Suruyor) "Türkçesiyle ilgili bir yer bulunamadı; Arapçasıyla da bakılıyor."
            else if (r.yerler.isEmpty()) "Aranan kitaplarda bununla ilgili bir yer bulunamadı."
            else "En yakın ${r.yerler.size} yer · Mim yanılabilir, yerini kitaptan kontrol et",
            style = MaterialTheme.typography.bodyMedium, color = gri,
        )
        if (r.tarananKitap < r.toplamKitap) {
            Text("${r.toplamKitap} kitaptan ${r.tarananKitap} tanesi tarandı; kalanlar tarandıkça sonuçlar tamamlanır.", style = kucuk, color = gri)
        }
        when (val c = r.ceviri) {
            Ceviri.Gereksiz -> Unit
            Ceviri.Suruyor -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Text("Soru Arapçaya çevriliyor, sonuçlar yenilenecek", style = kucuk, color = gri)
            }
            Ceviri.ModelYok -> Text("Yalnız Türkçe soruyla arandı. Dil modeli eklersen Arapça kitaplarda da daha iyi bulur.", style = kucuk, color = gri)
            Ceviri.Olmadi -> Text("Soru Arapçaya çevrilemedi; yalnız Türkçesiyle arandı.", style = kucuk, color = gri)
            is Ceviri.Hazir -> {
                Text("Aramada kullanılan Arapça soru (modelin çevirisi):", style = kucuk, color = gri)
                Text(c.metin, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Rtl), color = gri, modifier = Modifier.fillMaxWidth())
            }
        }
        if (yeniVar) OutlinedButton(onClick = onYeni) { Text("Arapça soruyla yenilenen sonuçları göster") }
    }
}

@Composable
internal fun SorSonu(s: AramaSonucu.Anlam, yukleniyor: Boolean, onDaha: () -> Unit) {
    if (!s.sor.dahaVar) return
    OutlinedButton(onClick = onDaha, enabled = !yukleniyor, modifier = Modifier.fillMaxWidth()) {
        Text(if (yukleniyor) "Getiriliyor…" else "Daha fazla göster")
    }
}

/** İlgisiz görülen yerler gizlidir; süzgeç yanılmış olabilir diye istenince açılır (3.2.0, K82). */
@Composable
internal fun ElenenYerler(s: AramaSonucu.Anlam, yukleniyor: Boolean, onGoster: () -> Unit) {
    if (s.sor.dahaVar || s.sor.elenen == 0 || s.sor.ceviri == Ceviri.Suruyor) return
    TextButton(onClick = onGoster, enabled = !yukleniyor, modifier = Modifier.fillMaxWidth()) {
        Text(if (s.sor.yerler.isEmpty()) "Yine de en yakın yerleri göster" else "Daha az ilgili yerleri de göster", textAlign = TextAlign.Center)
    }
}

/** Sonucun altındaki "ilgili / ilgisiz": modeller kullanıcının kendi sorularıyla ölçülür. */
@Composable
internal fun IlgiliIsareti(model: String, soru: String, b: LafizArama.Bulgu) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { SonucIsaretleri.yukle(context) }
    val a = SonucIsaretleri.anahtar(model, soru, b)
    val isaret = SonucIsaretleri.isaretler[a]
    Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        IsaretDugmesi(MehazIcons.check, "İlgili", isaret == true) { SonucIsaretleri.koy(context, a, true) }
        IsaretDugmesi(MehazIcons.close, "İlgisiz", isaret == false) { SonucIsaretleri.koy(context, a, false) }
    }
}

@Composable
private fun IsaretDugmesi(@DrawableRes simge: Int, ad: String, secili: Boolean, onClick: () -> Unit) {
    val renk = if (secili) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .clickable(role = Role.Checkbox, onClickLabel = if (secili) "İşareti kaldır" else "$ad olarak işaretle", onClick = onClick)
            .padding(horizontal = MehazTokens.Space.XS.dp),
    ) {
        Icon(painterResource(simge), contentDescription = if (secili) "Seçili" else null, tint = renk, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(ad, style = MaterialTheme.typography.labelMedium, color = renk)
    }
}
