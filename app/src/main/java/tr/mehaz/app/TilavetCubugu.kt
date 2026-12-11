package tr.mehaz.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.domain.hifz.AralikSecimi
import tr.mehaz.app.domain.hifz.MushafBilgisi
import tr.mehaz.app.domain.hifz.TilavetPlani
import tr.mehaz.app.hifz.TilavetCalar
import tr.mehaz.app.hifz.TilavetIsi

/**
 * Ezber ekranının altındaki tilavet oynatıcısı (Görev 5.2): aralık (A–B veya görünen bölüm), çal/duraklat/durdur,
 * çalan ayet ve okunuş sayısı; açılınca tekrar sayısı, duraklama, hız, döngü ve kârî. Yalnız kullanıcının eklediği
 * insan tilaveti çalınır; sesi olmayan ayet atlanır ve bildirilir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TilavetCubugu(aralik: IntRange, seciliAralik: Boolean, onSesEkle: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val kari = TilavetIsi.kari
    val ayar = TilavetIsi.ayar
    var acik by rememberSaveable { mutableStateOf(false) }
    val dosyalar by produceState<Map<Int, String>?>(null, kari, aralik, TilavetIsi.surum) {
        value = if (kari == null) emptyMap() else withContext(Dispatchers.IO) {
            runCatching { TilavetIsi.dosyalar(context, kari, aralik) }.getOrDefault(emptyMap())
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth().padding(top = MehazTokens.Space.S.dp),
    ) {
        Column(Modifier.padding(MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            if (kari == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Dinlemek için tilavet sesi ekle (ayet ayet dosyalar).",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onSesEkle) { Text("Ses ekle") }
                }
                return@Column
            }

            val d = dosyalar
            val sesli = d?.size ?: 0
            val toplam = aralik.last - aralik.first + 1
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                when {
                    TilavetCalar.caliyor -> Button(onClick = { TilavetCalar.duraklat() }) { Text("❚❚ Duraklat") }
                    TilavetCalar.etkin -> Button(onClick = { TilavetCalar.devam() }) { Text("▶ Devam") }
                    else -> Button(
                        enabled = d != null && sesli > 0,
                        onClick = {
                            val plan = TilavetPlani.kur(aralik, { it in d.orEmpty() }, ayar)
                            if (!plan.bos) TilavetCalar.baslat(context, plan, d.orEmpty(), ayar, kari)
                        },
                    ) { Text("▶ Dinle") }
                }
                if (TilavetCalar.etkin) OutlinedButton(onClick = { TilavetCalar.durdur() }, modifier = Modifier.semantics { contentDescription = "Durdur" }) { Text("■") }
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (seciliAralik) "Aralık " else "Görünen ") + AralikSecimi.yazi(aralik),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                    )
                    Text(
                        calanYazisi() ?: ayarOzeti(ayar),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (TilavetCalar.etkin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                TextButton(onClick = { acik = !acik }) { Text(if (acik) "Ayar ▴" else "Ayar ▾") }
            }

            if (d != null && sesli < toplam && !TilavetCalar.etkin) {
                Text(
                    if (sesli == 0) "$kari sesinde bu aralıkta ayet yok." else "${toplam - sesli} ayetin sesi yok; dinlerken atlanır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TilavetCalar.hata?.let { h ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(h, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    TextButton(onClick = { TilavetCalar.hatayiKapat() }) { Text("Tamam") }
                }
            }

            if (acik) {
                Secim("Ayet tekrarı", TilavetPlani.TEKRARLAR, ayar.tekrar, { "$it" }) { TilavetIsi.ayarYap(context, ayar.copy(tekrar = it)) }
                Secim("Ayetler arası duraklama", TilavetPlani.DURAKLAMALAR, ayar.duraklamaSn, { if (it == 0) "Yok" else "$it sn" }) {
                    TilavetIsi.ayarYap(context, ayar.copy(duraklamaSn = it))
                }
                Secim("Hız", TilavetPlani.HIZLAR, ayar.hiz, { if (it == 1f) "1×" else "$it×" }) {
                    TilavetIsi.ayarYap(context, ayar.copy(hiz = it))
                    TilavetCalar.hiz(it)
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .toggleable(value = ayar.dongu, role = Role.Switch, onValueChange = { TilavetIsi.ayarYap(context, ayar.copy(dongu = it)) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Döngü", style = MaterialTheme.typography.bodyLarge)
                        Text("Aralık bitince baştan başlar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = ayar.dongu, onCheckedChange = null)
                }
                if (TilavetCalar.etkin) {
                    Text(
                        "Tekrar, duraklama ve döngü değişikliği bir sonraki \"Dinle\"de geçerli olur; hız hemen değişir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Kârî: $kari", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = onSesEkle) { Text("Sesler") }
                }
                Text(
                    "Ayete uzun bas: yalnız o ayet. Ayet etiketine dokun: aralık başı (A) ve sonu (B).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Secim(baslik: String, secenekler: List<T>, secili: T, ad: (T) -> String, onSec: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
        Text(baslik, style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            secenekler.forEachIndexed { i, s ->
                SegmentedButton(
                    selected = s == secili,
                    onClick = { onSec(s) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = secenekler.size),
                ) { Text(ad(s), maxLines = 1) }
            }
        }
    }
}

private fun calanYazisi(): String? = when (val o = TilavetCalar.calan) {
    is TilavetPlani.Oge.Ses -> {
        val (s, a) = MushafBilgisi.konum(o.sira)
        (if (TilavetCalar.caliyor) "Okunuyor " else "Duraklatıldı · ") + "$s:$a" + if (o.toplam > 1) " · ${o.no}/${o.toplam}" else ""
    }
    is TilavetPlani.Oge.Sessizlik -> "Duraklama · sıradaki ${MushafBilgisi.konum(o.sonraki).let { (s, a) -> "$s:$a" }}"
    null -> null
}

private fun ayarOzeti(a: TilavetPlani.Ayar): String = listOfNotNull(
    "${a.tekrar}× tekrar",
    a.duraklamaSn.takeIf { it > 0 }?.let { "$it sn ara" },
    if (a.hiz != 1f) "${a.hiz}×" else null,
    if (a.dongu) "döngü" else null,
).joinToString(" · ")
