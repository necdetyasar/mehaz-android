package tr.mehaz.app

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.arama.SorGecmisi
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.MehazPencere
import tr.mehaz.app.kutuphane.EskiSorular
import tr.mehaz.app.yz.YapayZeka
import tr.mehaz.app.yz.YzAyari
import tr.mehaz.app.yz.YzIsi

/** Sor'un başlangıç ekranında, kutunun altında: anahtar yoksa ekleme düğmesi. */
@Composable
internal fun SorHazirligi(onYapayZeka: () -> Unit) {
    val context = LocalContext.current
    if (!remember { YzAyari.isVar(context, YzIsi.SOR) }) TextButton(onClick = onYapayZeka) { Text("Yapay zekâ anahtarı ekle") }
}

private val TURKCE = java.util.Locale.forLanguageTag("tr")

/** Eski sorular (K104): kutunun altında, yazdıkça benzerleri. Dokununca saklı cevabı açılır. */
@Composable
internal fun EskiSoruListesi(l: List<SorGecmisi.Soru>, hepsi: Boolean, modifier: Modifier, onSec: (SorGecmisi.Soru) -> Unit) {
    val context = LocalContext.current
    var soruluyor by remember { mutableStateOf(false) }
    LazyColumn(modifier, contentPadding = PaddingValues(vertical = MehazTokens.Space.S.dp)) {
        items(l, key = { it.anahtar }) { s ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Cevabı aç") { onSec(s) }.padding(start = MehazTokens.Space.S.dp)) {
                Icon(painterResource(MehazIcons.history), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Text(s.yazi, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = MehazTokens.Space.M.dp))
                IconButton(onClick = { EskiSorular.sil(context, s.anahtar) }) {
                    Icon(painterResource(MehazIcons.close), contentDescription = "Soruyu sil", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
            }
        }
        if (hepsi && l.size > 1) item { TextButton(onClick = { soruluyor = true }) { Text("Hepsini sil", color = MaterialTheme.colorScheme.error) } }
    }
    if (soruluyor) MehazPencere(
        onKapat = { soruluyor = false },
        baslik = "Eski sorular silinsin mi?",
        icerik = { Text("Soruların ve cevapların hepsi silinir.") },
        onay = { TextButton(onClick = { soruluyor = false; EskiSorular.hepsiniSil(context) }) { Text("Sil", color = MaterialTheme.colorScheme.error) } },
        vazgec = { TextButton(onClick = { soruluyor = false }) { Text("Vazgeç") } },
    )
}

internal fun yuzde(hazir: Int, toplam: Int): Int = if (toplam <= 0) 0 else (hazir * 100L / toplam).toInt()

/** Sor sonucunun üstü: cevabı kimin yazdığı ya da niye cevap olmadığı. Cevabın cümleleri kendi kaynağının içindedir (K103). */
@Composable
internal fun SorCevabi(s: AramaSonucu.Cevap, yakinAcik: Boolean, onYakin: () -> Unit, onYapayZeka: () -> Unit, onYenile: () -> Unit, onDevam: () -> Unit) {
    val context = LocalContext.current
    val gri = MaterialTheme.colorScheme.onSurfaceVariant
    val r = s.sor
    val n = r.not
    val cevapli = r.yerler.any { it.cumleler.isNotEmpty() }
    // Saklı cevap (K104): tarihi, o günden sonra eklenen kitaplar.
    val eski = s.eski?.let { e ->
        "Cevap tarihi: ${java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, TURKCE).format(java.util.Date(e.zaman))}" + if (e.yeniKitap > 0) " · ${e.yeniKitap} yeni kitap" else ""
    }
    if (cevapli) Text("Yapay zekâ yazdı, yanılabilir", style = MaterialTheme.typography.bodySmall, color = gri)
    if (eski != null) Text(eski, style = MaterialTheme.typography.bodySmall, color = gri)
    if (cevapli || eski != null) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.L.dp)) {
        if (cevapli) TextButton(contentPadding = PaddingValues(0.dp), onClick = onDevam) { Text("Devam sorusu") }
        if (cevapli) TextButton(contentPadding = PaddingValues(0.dp), onClick = {
            SorPaylasimi.metin(r, s.kitaplar)?.let { m ->
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m), "Cevabı paylaş"))
            }
        }) { Text("Paylaş") }
        if (eski != null) TextButton(contentPadding = PaddingValues(0.dp), onClick = onYenile) { Text("Yenile") }
    }
    if (n != null) {
        Text(n.message.orEmpty() + if (s.gosterilen.isEmpty()) "" else " Cevap yok, bulunan yerler:", style = MaterialTheme.typography.bodyMedium, color = gri)
        if (n.sebep == YapayZeka.Sebep.ANAHTAR) TextButton(onClick = onYapayZeka, contentPadding = PaddingValues(0.dp)) { Text("Anahtar ekle") }
        if (s.gosterilen.isEmpty()) Text("Bulunamadı", style = MaterialTheme.typography.bodyLarge)
    } else if (r.yerler.isEmpty()) {
        Text("“${r.soru}” bulunamadı.", style = MaterialTheme.typography.titleMedium)
        if (r.yakin.isNotEmpty() && !yakinAcik) TextButton(onClick = onYakin, contentPadding = PaddingValues(0.dp)) { Text("Yakın yerleri göster") }
    }
}
