package tr.mehaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.AyniEser
import tr.mehaz.app.core.database.kitap.KitapBilgisi
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.Kitaplar

/**
 * Kitap bilgisi düzenleme (Görev 2.3): eser adı, müellif, ilim dalı, cilt; 1.24.0: baskı ve şerh ettiği kitap. Kapak önizlemesi yazdıkça
 * güncellenir; kaydedilince raflardaki kapak da yeniden çizilir (kapak Compose ile çizilir, resim önbelleği yok).
 * Kitabın metnine dokunulmaz.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KitapDuzenleme(k: KitapKaydi, onBitti: () -> Unit) {
    val context = LocalContext.current
    var ad by rememberSaveable(k.id) { mutableStateOf(k.baslik) }
    var muellif by rememberSaveable(k.id) { mutableStateOf(k.muellif ?: "") }
    var cilt by rememberSaveable(k.id) { mutableStateOf(k.cilt ?: "") }
    var dal by rememberSaveable(k.id) { mutableStateOf(k.dal) }
    var baski by rememberSaveable(k.id) { mutableStateOf(k.baski ?: "") }
    var serhEttigi by rememberSaveable(k.id) { mutableStateOf(k.serhEttigi) }
    var ayniEser by rememberSaveable(k.id) { mutableStateOf(k.ayniEser) }
    // 3.0.0 (11.6): kitap dili elle: "tr", "ar" ya da "karma" (Türkçe metin, Arapça süzgecinde de).
    var dil by rememberSaveable(k.id) { mutableStateOf(if (k.karma) "karma" else k.dilKodu) }
    var hata by rememberSaveable(k.id) { mutableStateOf<String?>(null) }
    var kaydediliyor by rememberSaveable(k.id) { mutableStateOf(false) }

    val bilgi = KitapBilgisi(
        ad, muellif, dal, cilt, baski, serhEttigi,
        dil = if (dil == "karma") "tr" else dil, karma = dil == "karma", ayniEser = ayniEser,
    )
    val onizleme = k.copy(baslik = ad.trim().ifEmpty { k.baslik }, muellif = muellif.trim().ifEmpty { null }, cilt = cilt.trim().ifEmpty { null }, dal = dal)

    SubpageHeader("Bilgileri düzenle", onBack = onBitti)
    Row(verticalAlignment = Alignment.CenterVertically) {
        KitapKapagi(onizleme, Modifier.width(104.dp))
        Spacer(Modifier.width(MehazTokens.Space.L.dp))
        Text(
            "Kapak kendiliğinden yenilenir.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }

    OutlinedTextField(
        value = ad,
        onValueChange = { ad = it.replace('\n', ' ') },
        label = { Text("Eser adı") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().klavyeAlani(),
    )
    OutlinedTextField(
        value = muellif,
        onValueChange = { muellif = it.replace('\n', ' ') },
        label = { Text("Müellif") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth().klavyeAlani(),
    )
    OutlinedTextField(
        value = cilt,
        onValueChange = { cilt = it.replace('\n', ' ') },
        label = { Text("Cilt") },
        placeholder = { Text("ör. 3. cilt") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().klavyeAlani(),
    )

    OutlinedTextField(
        value = baski,
        onValueChange = { baski = it.replace('\n', ' ') },
        label = { Text("Baskı") },
        placeholder = { Text("ör. Beyrut 1994") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().klavyeAlani(),
    )

    // 1.24.0 (K66): şerh bağı elle seçilir (otomatik eşleştirme yok). Kaynak kartında "Metni aç" / "Şerhini aç" olur.
    SectionTitle("Şerh ettiği kitap")
    val digerleri = (Kitaplar.liste as? tr.mehaz.app.kutuphane.KitapListesi.Hazir)
        ?.let { it.kitaplar + it.arsiv }.orEmpty().filter { it.id != k.id }
    KitapSecimi(digerleri.firstOrNull { it.id == serhEttigi }?.baslik ?: if (serhEttigi == null) "Yok" else "Kütüphanede yok", digerleri, serhEttigi, onYok = { serhEttigi = null }) { serhEttigi = it }

    // 4.2.0 (K104): sonuçlarda Arapçası ve Türkçesi peş peşe gelir. Seçilmedikçe adlardan bulunur.
    if (dil == "tr" || dil == "ar") {
        SectionTitle(if (dil == "tr") "Arapçası" else "Türkçesi")
        val obur = digerleri.filter { it.dil != dil && !it.kurtce }
        // Bağ öbür kitaptan da seçilmiş olabilir.
        val bagli = ayniEser ?: obur.firstOrNull { it.ayniEser == k.id }?.id ?: remember(ad, muellif, dil, obur) { AyniEser.oneri(k.copy(baslik = ad, muellif = muellif, dil = dil), obur.filter { it.ayniEser == null })?.id }
        KitapSecimi(obur.firstOrNull { it.id == bagli }?.baslik ?: "Yok", obur, bagli, onYok = { ayniEser = "" }) { ayniEser = it }
    }

    SectionTitle("Dil")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        (AramaSuzgeci.DILLER + ("karma" to "Karma")).forEach { (deger, ad) ->
            FilterChip(selected = dil == deger, onClick = { dil = deger }, label = { Text(ad) })
        }
    }

    SectionTitle("İlim dalı")
    // K73: içe aktarmada kendiliğinden seçilen dal; kullanıcı kaydedince onaylanmış sayılır.
    if (k.dalOtomatik && dal == k.dal) {
        Text(
            "Öneri; doğruysa kaydet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    DalTekSecim(dal, onChange = { dal = it })

    val gosterilecekHata = hata ?: bilgi.hata()
    if (gosterilecekHata != null) {
        Text(gosterilecekHata, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
        OutlinedButton(onClick = onBitti, modifier = Modifier.weight(1f)) { Text("Vazgeç") }
        Button(
            onClick = {
                kaydediliyor = true
                hata = null
                Kitaplar.bilgiKaydet(context, k.id, bilgi) { sonuc ->
                    kaydediliyor = false
                    if (sonuc == null) onBitti() else hata = sonuc
                }
            },
            enabled = !kaydediliyor && bilgi.hata() == null,
            modifier = Modifier.weight(1f),
        ) { Text(if (kaydediliyor) "Kaydediliyor…" else "Kaydet") }
    }
    // Klavye açıkken son alanlar ve düğmeler kaydırılarak görülebilsin.
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.ime))
}

/** Kütüphaneden bir kitap ya da "Yok". */
@Composable
private fun KitapSecimi(yazi: String, kitaplar: List<KitapKaydi>, secili: String?, onYok: () -> Unit, onSec: (String) -> Unit) {
    var acik by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { acik = true }, enabled = kitaplar.isNotEmpty() || !secili.isNullOrEmpty(), modifier = Modifier.fillMaxWidth()) {
            Text(yazi, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            DropdownMenuItem(text = { Text("Yok") }, onClick = { onYok(); acik = false })
            kitaplar.forEach { d ->
                DropdownMenuItem(
                    text = { Text(d.baslik + (d.muellif?.let { " — $it" } ?: "") + if (d.id == secili) "  ✓" else "", maxLines = 2) },
                    onClick = { onSec(d.id); acik = false },
                )
            }
        }
    }
}

/** Tek ilim dalı seçimi: ana dal (kapak rengi örneğiyle) ve isteğe bağlı alt dal; "Dalı belirlenmemiş" de seçilebilir. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DalTekSecim(secili: String?, onChange: (String?) -> Unit) {
    val secAna = secili?.take(6)
    Column(Modifier.selectableGroup()) {
        DalSatiri(KutuphaneListesi.DALSIZ, renk = null, selected = secili == null, onClick = { onChange(null) })
        IlimDallari.all.forEach { d ->
            DalSatiri(
                d.title,
                renk = MehazTokens.Cover.categoryColors.getValue(d.id),
                selected = secAna == d.id,
                onClick = { if (secAna != d.id) onChange(d.id) },
            )
            if (secAna == d.id && d.children.isNotEmpty()) {
                Text(
                    "Alt dal (isteğe bağlı)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 48.dp),
                )
                FlowRow(
                    modifier = Modifier.padding(start = 48.dp, bottom = MehazTokens.Space.S.dp),
                    horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
                ) {
                    d.children.forEach { alt ->
                        val on = secili == alt.id
                        FilterChip(
                            selected = on,
                            onClick = { onChange(if (on) d.id else alt.id) },
                            label = { Text(alt.title) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DalSatiri(baslik: String, renk: Long?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Box(
            Modifier
                .size(width = 14.dp, height = 20.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (renk != null) Color(0xFF000000L or renk) else MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Text(baslik, style = MaterialTheme.typography.bodyLarge)
    }
}
