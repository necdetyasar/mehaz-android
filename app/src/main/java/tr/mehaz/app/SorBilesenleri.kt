package tr.mehaz.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.sor.SorYeri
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

/** Sor sonucunun üstü (K101): cevap, her cümlesinin altında dokununca o sayfayı açan kaynağı; cevap yoksa sebebi. */
@Composable
internal fun SorCevabi(s: AramaSonucu.Cevap, yakinAcik: Boolean, onYakin: () -> Unit, onYapayZeka: () -> Unit, onAc: (SorYeri) -> Unit) {
    val gri = MaterialTheme.colorScheme.onSurfaceVariant
    val r = s.sor
    val kitaplar = remember(s) { s.kitaplar.associateBy { it.id } }
    if (r.cevap.isNotEmpty()) CardColumn {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
            r.cevap.forEach { c ->
                val k = kitaplar[c.yer.bulgu.kitap] ?: return@forEach
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Kitapta bu sayfayı aç") { onAc(c.yer) }) {
                    Text(c.metin, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        listOfNotNull(k.baslik, k.cilt, "${k.birim ?: "s."} ${c.yer.bulgu.sayfaNo}", if (c.yer.bulgu.ocr == 1) "OCR – kontrol edilmedi" else null).joinToString(" · "),
                        style = MaterialTheme.typography.labelLarge, color = LocalMehazColors.current.accent, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.heightIn(min = 36.dp).wrapContentHeight(Alignment.CenterVertically),
                    )
                }
            }
            Text("Yapay zekâ yazdı, yanılabilir", style = MaterialTheme.typography.bodySmall, color = gri)
        }
    }
    r.not?.let { n ->
        Text(n.message.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = gri)
        if (n.sebep == YapayZeka.Sebep.ANAHTAR) TextButton(onClick = onYapayZeka, contentPadding = PaddingValues(0.dp)) { Text("Anahtar ekle") }
        if (r.yerler.isEmpty() && r.yakin.isEmpty()) Text("Bulunamadı", style = MaterialTheme.typography.bodyLarge)
    }
    if (r.not == null && r.yerler.isEmpty()) {
        Text("“${r.soru}” bulunamadı.", style = MaterialTheme.typography.titleMedium)
        if (r.yakin.isNotEmpty() && !yakinAcik) TextButton(onClick = onYakin, contentPadding = PaddingValues(0.dp)) { Text("Yakın yerleri göster") }
    }
}
