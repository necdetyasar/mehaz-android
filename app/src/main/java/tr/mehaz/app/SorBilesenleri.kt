package tr.mehaz.app

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import tr.mehaz.app.yz.YapayZeka
import tr.mehaz.app.yz.YzAyari
import tr.mehaz.app.yz.YzIsi

/** Sor'un başlangıç ekranında, kutunun altında: anahtar yoksa ekleme düğmesi. */
@Composable
internal fun SorHazirligi(onYapayZeka: () -> Unit) {
    val context = LocalContext.current
    if (!remember { YzAyari.isVar(context, YzIsi.SOR) }) TextButton(onClick = onYapayZeka) { Text("Yapay zekâ anahtarı ekle") }
}

internal fun yuzde(hazir: Int, toplam: Int): Int = if (toplam <= 0) 0 else (hazir * 100L / toplam).toInt()

/** Sor sonucunun üstü: cevabı kimin yazdığı ya da niye cevap olmadığı. Cevabın cümleleri kendi kaynağının içindedir (K103). */
@Composable
internal fun SorCevabi(s: AramaSonucu.Cevap, yakinAcik: Boolean, onYakin: () -> Unit, onYapayZeka: () -> Unit) {
    val gri = MaterialTheme.colorScheme.onSurfaceVariant
    val r = s.sor
    val n = r.not
    if (r.yerler.any { it.cumleler.isNotEmpty() }) Text("Yapay zekâ yazdı, yanılabilir", style = MaterialTheme.typography.bodySmall, color = gri)
    if (n != null) {
        Text(n.message.orEmpty() + if (s.gosterilen.isEmpty()) "" else " Cevap yok, bulunan yerler:", style = MaterialTheme.typography.bodyMedium, color = gri)
        if (n.sebep == YapayZeka.Sebep.ANAHTAR) TextButton(onClick = onYapayZeka, contentPadding = PaddingValues(0.dp)) { Text("Anahtar ekle") }
        if (s.gosterilen.isEmpty()) Text("Bulunamadı", style = MaterialTheme.typography.bodyLarge)
    } else if (r.yerler.isEmpty()) {
        Text("“${r.soru}” bulunamadı.", style = MaterialTheme.typography.titleMedium)
        if (r.yakin.isNotEmpty() && !yakinAcik) TextButton(onClick = onYakin, contentPadding = PaddingValues(0.dp)) { Text("Yakın yerleri göster") }
    }
}
