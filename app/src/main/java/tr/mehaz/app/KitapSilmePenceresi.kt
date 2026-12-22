package tr.mehaz.app

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.KitapSilme
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapSilmeIsi

/** "Kitabı sil" onayı (Görev 4.2c, K36). Kişisel kayıtlar yalnız kutu işaretlenirse silinir. */
@Composable
fun KitapSilmePenceresi() {
    val context = LocalContext.current
    val bildirim = KitapSilmeIsi.bildirim
    LaunchedEffect(bildirim) {
        if (bildirim != null) {
            Toast.makeText(context, bildirim, Toast.LENGTH_SHORT).show()
            KitapSilmeIsi.bildirim = null
        }
    }
    when (val d = KitapSilmeIsi.durum) {
        KitapSilmeIsi.Durum.Kapali -> Unit
        is KitapSilmeIsi.Durum.Onay -> {
            var kisisel by rememberSaveable(d.id) { mutableStateOf(false) }
            var ozgun by rememberSaveable(d.id) { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = { KitapSilmeIsi.kapat() },
                title = { Text("“${d.ozet.baslik}” silinsin mi?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                        Text("${sayiYaz(d.ozet.sayfa)} sayfa, içindekiler, son okunan yer ve arama dizinindeki kaydı silinir. Geri alınamaz; kitabı yeniden eklemek için dosyası gerekir.")
                        if (d.ozet.kisiselVar) {
                            OnayKutusu(kisisel, kisiselYazisi(d.ozet)) { kisisel = it }
                            Text(
                                if (kisisel) "Bu kayıtlar da kalıcı olarak silinir." else "İşaretlemezsen saklanır; kitap yeniden eklenince geri gelir.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (kisisel) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        d.ozgunBoyut?.let { b ->
                            OnayKutusu(ozgun, "Orijinal dosyasını da sil (${tr.mehaz.app.kutuphane.Sistem.mb(b)})") { ozgun = it }
                            Text(
                                if (ozgun) "Orijinal dosya da kalıcı olarak silinir." else "İşaretlemezsen uygulamada kalır: Ayarlar › Kütüphane › Orijinal dosyalar › Kitabı silinmiş.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ozgun) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { KitapSilmeIsi.sil(context, kisisel, ozgun) }) {
                        Text("Sil", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(onClick = { KitapSilmeIsi.kapat() }) { Text("Vazgeç") } },
            )
        }
        is KitapSilmeIsi.Durum.Siliniyor -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Siliniyor…") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    Text("“${d.baslik}” siliniyor ve yer açılıyor.")
                    DuzCubuk(null)
                }
            },
            confirmButton = {},
        )
        is KitapSilmeIsi.Durum.Hata -> AlertDialog(
            onDismissRequest = { KitapSilmeIsi.kapat() },
            title = { Text("Silinemedi") },
            text = { Text(d.mesaj) },
            confirmButton = { TextButton(onClick = { KitapSilmeIsi.kapat() }) { Text("Tamam") } },
        )
    }
}

@Composable
private fun OnayKutusu(secili: Boolean, yazi: String, onDegis: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .toggleable(value = secili, role = Role.Checkbox, onValueChange = onDegis),
    ) {
        Checkbox(checked = secili, onCheckedChange = null)
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Text(yazi)
    }
}

private fun kisiselYazisi(o: KitapSilme.Ozet): String = listOfNotNull(
    o.yerImi.takeIf { it > 0 }?.let { "${sayiYaz(it)} yer imi" },
    o.vurgu.takeIf { it > 0 }?.let { "${sayiYaz(it)} vurgu" + if (o.not > 0) " (${sayiYaz(o.not)} not)" else "" },
    o.pasaj.takeIf { it > 0 }?.let { "${sayiYaz(it)} pasaj" },
    o.duzeltme.takeIf { it > 0 }?.let { "${sayiYaz(it)} kontrol edilmiş ya da düzeltilmiş sayfa" },
).joinToString(", ").let { "Bu kitaptaki $it da silinsin" }
