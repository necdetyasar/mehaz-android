package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.domain.hifz.Tilavetler
import tr.mehaz.app.hifz.TilavetCalar
import tr.mehaz.app.hifz.TilavetDurumu
import tr.mehaz.app.hifz.TilavetIsi

/**
 * Hıfz › Tilavet (Görev 5.2, K41): kullanıcının kendi insan tilaveti dosyaları eklenir. Dosyalar ayet ayettir,
 * adı SSSAAA (002255.mp3 = 2. sure 255. ayet); uygulama içine kopyalanır. Sentetik ses yoktur.
 */
@Composable
fun TilavetBolumu() {
    val context = LocalContext.current
    val durum = TilavetIsi.durum
    LaunchedEffect(Unit) { TilavetIsi.yenile(context) }
    DisposableEffect(Unit) { onDispose { TilavetIsi.mesajiKapat() } }

    var kariAdi by rememberSaveable { mutableStateOf(TilavetIsi.kari ?: "") }
    var silinecek by rememberSaveable { mutableStateOf<String?>(null) }
    val dosyaSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { l ->
        if (l.isNotEmpty()) TilavetIsi.dosyalariEkle(context, l, kariAdi)
    }
    val klasorSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) TilavetIsi.klasoruEkle(context, uri, kariAdi)
    }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    SectionTitle("Ses ekle")
    CardColumn {
        Text(
            "Ayet ayet tilavet dosyalarını seç (bir sure, bir cüz veya hepsi). Dosya adı SSSAAA olmalı: " +
                "001001.mp3 = Fâtiha 1. ayet, 002255.mp3 = Bakara 255. ayet. Dosyalar telefonun içine kopyalanır; " +
                "Kur'an ayeti için sentetik ses kullanılmaz.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = bosluk,
        )
        OutlinedTextField(
            value = kariAdi,
            onValueChange = { kariAdi = it.take(Tilavetler.EN_UZUN_AD) },
            label = { Text("Kârî adı") },
            singleLine = true,
            modifier = bosluk.fillMaxWidth(),
        )
        Box(bosluk) {
            when (durum) {
                is TilavetDurumu.Calisiyor -> IlerlemeDugmesi(
                    if (durum.toplam == 0) "Dosyalar okunuyor" else "Ekleniyor ${durum.islenen}/${durum.toplam}",
                    if (durum.toplam == 0) null else durum.islenen.toFloat() / durum.toplam,
                    null,
                )
                else -> Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    Button(onClick = { dosyaSecici.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f)) { Text("Dosyaları seç") }
                    OutlinedButton(onClick = { klasorSecici.launch(null) }, modifier = Modifier.weight(1f)) { Text("Klasör seç") }
                }
            }
        }
        when (durum) {
            is TilavetDurumu.Bitti -> SonucSatiri(durum.yazi, basarili = true, modifier = bosluk)
            is TilavetDurumu.Hata -> SonucSatiri(durum.mesaj, basarili = false, modifier = bosluk)
            else -> Unit
        }
    }

    if (TilavetIsi.kariler.isNotEmpty()) {
        SectionTitle("Kârîler")
        CardColumn {
            TilavetIsi.kariler.forEachIndexed { i, k ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .selectable(selected = TilavetIsi.kari == k.ad, role = Role.RadioButton) {
                            TilavetIsi.kariSec(context, k.ad)
                            kariAdi = k.ad
                        }
                        .padding(start = MehazTokens.Space.S.dp, end = MehazTokens.Space.XS.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = TilavetIsi.kari == k.ad, onClick = null)
                    Column(Modifier.weight(1f).padding(horizontal = MehazTokens.Space.S.dp, vertical = MehazTokens.Space.S.dp)) {
                        Text(k.ad, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${k.ayetSayisi} ayet · ${k.sureSayisi} sure" +
                                (if (k.tamSureler > 0) " (${k.tamSureler} tam)" else "") + " · ${boyut(k.bayt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { silinecek = k.ad }, enabled = durum !is TilavetDurumu.Calisiyor) { Text("Sil") }
                }
            }
        }
        Text(
            "Tilavet dosyaları yedeğe girmez; telefon değişirse yeniden eklenir.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    silinecek?.let { ad ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text("$ad silinsin mi?") },
            text = { Text("Bu kârînin bütün ses dosyaları telefondan silinir. Asıl dosyaların yerinde kalır.") },
            confirmButton = {
                TextButton(onClick = {
                    if (TilavetCalar.etkin) TilavetCalar.durdur()
                    TilavetIsi.sil(context, ad)
                    silinecek = null
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("Vazgeç") } },
        )
    }
}

private fun boyut(bayt: Long): String = when {
    bayt >= 1024L * 1024 * 1024 -> "%.1f GB".format(bayt / (1024.0 * 1024 * 1024))
    bayt >= 1024L * 1024 -> "%.0f MB".format(bayt / (1024.0 * 1024))
    else -> "${(bayt / 1024).coerceAtLeast(1)} KB"
}
