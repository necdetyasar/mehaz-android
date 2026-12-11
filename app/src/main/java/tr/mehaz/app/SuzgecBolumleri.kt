package tr.mehaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/** Açılır çoklu seçim listesindeki bir seçenek. [sayi] kitap/kayıt sayısı. */
data class Secenek(val id: String, val ad: String, val sayi: Int)

private const val ARAMA_ESIGI = 8
private const val EN_COK_SATIR = 40

@Composable
fun SuzgecBasligi(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.XS.dp),
    )
}

/**
 * Başlığa dokununca açılan çoklu seçim (müellif, eser). Çok seçenekte üstte arama kutusu; en çok
 * [EN_COK_SATIR] satır gösterilir, fazlası için aramayla daraltma söylenir. Seçili ama listede olmayan
 * (ör. başka süzgeç yüzünden) seçenekler yine başta gösterilir ki kaldırılabilsin.
 */
@Composable
fun AcilirSecim(
    baslik: String,
    secenekler: List<Secenek>,
    secili: Set<String>,
    seciliAd: (String) -> String,
    onChange: (Set<String>) -> Unit,
) {
    var acik by remember { mutableStateOf(false) }
    var sorgu by remember { mutableStateOf("") }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .toggleable(value = acik, role = Role.Button, onValueChange = { acik = it }),
    ) {
        Column(Modifier.weight(1f)) {
            Text(baslik, style = MaterialTheme.typography.bodyLarge)
            Text(
                when (secili.size) {
                    0 -> "Hepsi (${secenekler.size})"
                    1 -> seciliAd(secili.single())
                    else -> "${secili.size} seçili"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            painterResource(MehazIcons.chevronRight),
            contentDescription = if (acik) "$baslik listesini gizle" else "$baslik listesini göster",
            modifier = Modifier.size(20.dp).rotate(if (acik) -90f else 90f),
        )
    }
    if (!acik) return
    Column(Modifier.padding(start = MehazTokens.Space.S.dp)) {
        if (secenekler.size > ARAMA_ESIGI) {
            MehazSearchField(
                value = sorgu,
                onValueChange = { sorgu = it },
                placeholder = "$baslik ara",
                onSearch = {},
                onClear = { sorgu = "" },
                height = 44.dp,
            )
        }
        val ids = secenekler.map { it.id }.toSet()
        val disarida = secili.filter { it !in ids }.map { Secenek(it, seciliAd(it), 0) }
        val uyan = (disarida + secenekler).filter { AramaSuzgeci.icerir(it.ad, sorgu) }
        // Seçililer başta, sonra sıra korunur.
        val sirali = uyan.filter { it.id in secili } + uyan.filter { it.id !in secili }
        sirali.take(EN_COK_SATIR).forEach { s ->
            val on = s.id in secili
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .toggleable(value = on, role = Role.Checkbox, onValueChange = { onChange(if (on) secili - s.id else secili + s.id) }),
            ) {
                Checkbox(checked = on, onCheckedChange = null)
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Text(s.ad, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (s.sayi > 0) {
                    Text("${s.sayi}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        when {
            sirali.isEmpty() -> Text(
                if (sorgu.isBlank()) "Seçenek yok." else "“${sorgu.trim()}” ile eşleşen yok.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            sirali.size > EN_COK_SATIR -> Text(
                "${sirali.size - EN_COK_SATIR} tane daha var; aramayla daraltın.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Araştır + paneli, Kapsam'ın altında: Süzgeç (Görev 4.4). Seçenekler Kapsam'da (ilim dalı, kitap)
 * kalan kitaplardan gelir; her tür öbür türlerin seçimine göre daralır. Sayılar gerçek kitap sayısıdır.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AramaSuzgecBolumu(ara: AraState, kitaplar: List<KitapKaydi>) {
    val sz = ara.suzgec
    val kapsamda = run {
        val secili = if (ara.kitaplar.isEmpty()) kitaplar else kitaplar.filter { it.id in ara.kitaplar }
        KutuphaneListesi.dalaGore(secili, ara.dallar)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SuzgecBasligi("Süzgeç") }
        TextButton(onClick = { ara.suzgec = AramaSuzgeci() }, enabled = !sz.bos) { Text("Temizle") }
    }
    Text(
        "Seçilen müellif, eser ve dile uyan kitaplarda aranır. Hiçbiri seçili değilse süzülmez.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    // Dil: kapsamdaki kitapların dilleri (müellif ve eser seçimine göre).
    val dilIcin = sz.copy(diller = emptySet()).uygula(kapsamda)
    val dilSayilari = dilIcin.groupingBy { it.dil }.eachCount()
    Text("Dil", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = MehazTokens.Space.S.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        AramaSuzgeci.DILLER.forEach { (kod, ad) ->
            val n = dilSayilari[kod] ?: 0
            val on = kod in sz.diller
            if (n > 0 || on) {
                FilterChip(
                    selected = on,
                    onClick = { ara.suzgec = sz.copy(diller = if (on) sz.diller - kod else sz.diller + kod) },
                    label = { Text("$ad ($n)") },
                )
            }
        }
    }

    val muellifIcin = sz.copy(muellifler = emptySet()).uygula(kapsamda)
    AcilirSecim(
        baslik = "Müellif",
        secenekler = AramaSuzgeci.muellifSecenekleri(muellifIcin).map { (ad, n) -> Secenek(ad, ad, n) },
        secili = sz.muellifler,
        seciliAd = { it },
        onChange = { ara.suzgec = ara.suzgec.copy(muellifler = it) },
    )

    val eserIcin = sz.copy(eserler = emptySet()).uygula(kapsamda)
    AcilirSecim(
        baslik = "Eser",
        secenekler = AramaSuzgeci.eserSecenekleri(eserIcin).map { k ->
            Secenek(k.id, listOfNotNull(k.baslik, k.cilt?.takeIf { it.isNotBlank() }?.let { "c. $it" }).joinToString(" · "), 0)
        },
        secili = sz.eserler,
        seciliAd = { id -> kitaplar.firstOrNull { it.id == id }?.baslik ?: "Kütüphanede olmayan kitap" },
        onChange = { ara.suzgec = ara.suzgec.copy(eserler = it) },
    )
    if (!sz.bos) {
        val n = sz.uygula(kapsamda).size
        Text(
            if (n == 0) "Bu süzgece uyan kitap yok." else "Süzgece uyan $n kitapta aranır.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (n == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = MehazTokens.Space.XS.dp),
        )
    }
}

/**
 * Defterim süzgeci (Görev 4.4): eser, tarih aralığı, vurgu rengi (renk yalnız Notlar ve Vurgular'da).
 * Seçenekler bu bölümün gerçek kayıtlarından gelir; sayı, o eserdeki kayıt sayısıdır.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DefterSuzgecBolumu(
    suzgec: DefterSuzgeci,
    kayitlar: List<tr.mehaz.app.core.database.kitap.Defter.Kayit>,
    renkli: Boolean,
    eserAdi: (String) -> String,
    onChange: (DefterSuzgeci) -> Unit,
) {
    var takvim by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SuzgecBasligi("Süzgeç") }
            TextButton(onClick = { onChange(DefterSuzgeci()) }, enabled = suzgec.etkin(renkli)) { Text("Temizle") }
        }
        val eserler = DefterSuzgeci.eserSecenekleri(kayitlar)
        AcilirSecim(
            baslik = "Eser",
            secenekler = eserler.map { (id, ad, n) -> Secenek(id, ad, n) },
            secili = suzgec.eserler,
            seciliAd = eserAdi,
            onChange = { onChange(suzgec.copy(eserler = it)) },
        )
        if (renkli) {
            Text("Vurgu rengi", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = MehazTokens.Space.S.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                DefterSuzgeci.RENKLER.forEach { (renk, ad) ->
                    val on = renk in suzgec.renkler
                    val n = kayitlar.count { it.renk == renk }
                    FilterChip(
                        selected = on,
                        onClick = { onChange(suzgec.copy(renkler = if (on) suzgec.renkler - renk else suzgec.renkler + renk)) },
                        label = { Text("$ad ($n)") },
                        leadingIcon = {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .background(vurguRengi(renk), CircleShape),
                            )
                        },
                    )
                }
            }
        }
        Text("Tarih", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = MehazTokens.Space.S.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            TarihSecimi.entries.forEach { t ->
                val on = suzgec.tarih == t
                FilterChip(
                    selected = on,
                    onClick = {
                        if (t == TarihSecimi.ARALIK) takvim = true
                        else onChange(suzgec.copy(tarih = t, aralikBas = null, aralikSon = null))
                    },
                    label = { Text(if (t == TarihSecimi.ARALIK && on) suzgec.tarihOzeti() else t.label) },
                )
            }
        }
    }
    if (takvim) {
        val utc = java.time.ZoneOffset.UTC
        val durum = androidx.compose.material3.rememberDateRangePickerState(
            initialSelectedStartDateMillis = suzgec.aralikBas?.atStartOfDay(utc)?.toInstant()?.toEpochMilli(),
            initialSelectedEndDateMillis = suzgec.aralikSon?.atStartOfDay(utc)?.toInstant()?.toEpochMilli(),
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { takvim = false },
            confirmButton = {
                TextButton(
                    enabled = durum.selectedStartDateMillis != null,
                    onClick = {
                        takvim = false
                        // Takvim günleri UTC gece yarısı olarak verir; gün olarak alınır.
                        val bas = durum.selectedStartDateMillis?.let { java.time.Instant.ofEpochMilli(it).atZone(utc).toLocalDate() }
                        val son = durum.selectedEndDateMillis?.let { java.time.Instant.ofEpochMilli(it).atZone(utc).toLocalDate() } ?: bas
                        onChange(suzgec.copy(tarih = TarihSecimi.ARALIK, aralikBas = bas, aralikSon = son))
                    },
                ) { Text("Uygula") }
            },
            dismissButton = { TextButton(onClick = { takvim = false }) { Text("Vazgeç") } },
        ) {
            androidx.compose.material3.DateRangePicker(
                state = durum,
                title = { Text("Tarih aralığı", modifier = Modifier.padding(start = 24.dp, top = 16.dp)) },
                modifier = Modifier.heightIn(max = 520.dp),
            )
        }
    }
}

