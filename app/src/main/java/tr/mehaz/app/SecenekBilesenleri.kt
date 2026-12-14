package tr.mehaz.app

import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/** Gelecek seçeneklerin saydamlığı (K39). */
const val SOLUK = 0.45f

/** Küçük sürüm etiketi: "v2.0'da", "sonra". */
@Composable
fun SurumEtiketi(etiket: String) {
    Text(
        etiket,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
            .padding(horizontal = MehazTokens.Space.S.dp, vertical = 2.dp),
    )
}

/**
 * Açılır satır: solda başlık, sağda seçili değer ve ›. Dokununca alt listesi açılır.
 * [etiket] verilirse satır soluk görünür (henüz gelmemiş seçenek); yine açılır ama içindekiler seçilemez.
 */
@Composable
fun SecenekSatiri(baslik: String, deger: String, onClick: () -> Unit, etiket: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .clickable(role = Role.Button, onClickLabel = "$baslik seçeneklerini aç", onClick = onClick)
            .padding(vertical = MehazTokens.Space.S.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).alpha(if (etiket != null) SOLUK else 1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp),
        ) {
            Text(baslik, style = MaterialTheme.typography.bodyLarge)
            Text(
                deger,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
        }
        if (etiket != null) {
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            SurumEtiketi(etiket)
        }
        Icon(
            painterResource(MehazIcons.chevronRight),
            contentDescription = null,
            modifier = Modifier.padding(start = MehazTokens.Space.S.dp).size(18.dp).alpha(if (etiket != null) SOLUK else 0.8f),
        )
    }
}

/** Satır grupları arasındaki ince çizgi. */
@Composable
fun SecenekAyraci() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

/** Satır grubu başlığı ("Arama", "Süzgeç", "Daha sonra"). */
@Composable
fun SecenekGrubu(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = MehazTokens.Space.L.dp, bottom = MehazTokens.Space.XS.dp),
    )
}

/** Alt listenin üstü: ‹ geri, başlık, sağda isteğe bağlı eylem ("Temizle"). */
@Composable
fun AltSayfaBasligi(baslik: String, onGeri: () -> Unit, eylem: String? = null, eylemAcik: Boolean = true, onEylem: () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        // K60: her alt sayfada aynı geri biçimi (yuvarlak içinde ok).
        YuvarlakDugme(MehazIcons.arrowLeft, "Geri", onGeri)
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Text(baslik, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (eylem != null) TextButton(onClick = onEylem, enabled = eylemAcik) { Text(eylem) }
    }
}

/** Alt listenin arama kutusu. */
@Composable
fun ListeAramaKutusu(metin: String, onChange: (String) -> Unit, ipucu: String) {
    OutlinedTextField(
        value = metin,
        onValueChange = onChange,
        placeholder = { Text(ipucu) },
        singleLine = true,
        leadingIcon = { Icon(painterResource(MehazIcons.search), contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = if (metin.isNotEmpty()) {
            { IconButton(onClick = { onChange("") }) { Icon(painterResource(MehazIcons.close), contentDescription = "Aramayı temizle", modifier = Modifier.size(18.dp)) } }
        } else {
            null
        },
        shape = RoundedCornerShape(MehazTokens.Radius.FIELD.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.S.dp).klavyeAlani(),
    )
}

/** Tek seçim satırı (radyo). [etiket] verilirse soluk ve seçilemez. [ileri] verilirse sağda › ile alt liste açılır. */
@Composable
fun TekSecimSatiri(
    ad: String,
    secili: Boolean,
    onClick: () -> Unit,
    aciklama: String? = null,
    sayi: Int? = null,
    etiket: String? = null,
    ileri: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                .selectable(selected = secili, enabled = etiket == null, role = Role.RadioButton, onClick = onClick)
                .alpha(if (etiket != null) SOLUK else 1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = secili, onClick = null, enabled = etiket == null)
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            SatirMetni(ad, aciklama, Modifier.weight(1f))
            if (sayi != null) Text("$sayi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (etiket != null) {
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            SurumEtiketi(etiket)
        }
        if (ileri != null) {
            IconButton(onClick = ileri) {
                Icon(painterResource(MehazIcons.chevronRight), contentDescription = "$ad alt dalları", modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Çoklu seçim satırı (kutucuk). */
@Composable
fun CokluSecimSatiri(ad: String, secili: Boolean, onChange: (Boolean) -> Unit, sayi: Int? = null, aciklama: String? = null, on: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .toggleable(value = secili, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = secili, onCheckedChange = null)
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        if (on != null) {
            on()
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
        }
        SatirMetni(ad, aciklama, Modifier.weight(1f))
        if (sayi != null) Text("$sayi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SatirMetni(ad: String, aciklama: String?, modifier: Modifier) {
    Column(modifier) {
        Text(ad, style = MaterialTheme.typography.bodyLarge)
        if (aciklama != null) {
            Text(aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Soluk alt sayfanın üstündeki kısa açıklama: "Bu seçenek v2.0 ile gelecek." */
@Composable
fun GelecekNotu(etiket: String) {
    Text(
        GelecekSecenekler.mesaj(etiket),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = MehazTokens.Space.S.dp),
    )
}

/** Liste boş kaldığında. */
@Composable
fun BosListe(metin: String) {
    Text(
        metin,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = MehazTokens.Space.M.dp),
    )
}
