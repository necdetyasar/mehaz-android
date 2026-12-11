package tr.mehaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.core.designsystem.MehazTokens
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Vurgu renkleri (OKUYUCU: 1 sarı, 2 yeşil, 3 pembe). */
private val RENKLER = listOf(Triple(1, "Sarı", Color(0xFFF2B531)), Triple(2, "Yeşil", Color(0xFF4FB67B)), Triple(3, "Pembe", Color(0xFFE8607E)))

/**
 * Defterim süzgeci (Görev 4.4): eser, tarih aralığı ve (vurgu/notta) renk. [kayitlar]: bu bölümün bütün kayıtları
 * (eser listesi buradan). Seçim [onChange] ile [MenuState.defterSuzgec]'e yazılır.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DefterSuzgecBolumu(
    suzgec: DefterSuzgeci,
    kayitlar: List<Defter.Kayit>,
    renkVar: Boolean,
    onChange: (DefterSuzgeci) -> Unit,
) {
    var aralikSec by remember { mutableStateOf(false) }
    val bosluk = Modifier.padding(vertical = MehazTokens.Space.XS.dp)
    val araliklar = Arrangement.spacedBy(MehazTokens.Space.S.dp)
    Column {
        val eserler = kayitlar.groupBy { it.kitapId }.map { (id, l) -> Triple(id, DefterListesi.kitapAdi(l.first()), l.size) }
            .sortedBy { it.second }
        if (eserler.size > 1 || suzgec.eserler.isNotEmpty()) {
            Text("Eser", style = MaterialTheme.typography.labelLarge)
            FlowRow(bosluk, horizontalArrangement = araliklar) {
                eserler.forEach { (id, ad, sayi) ->
                    val on = id in suzgec.eserler
                    FilterChip(
                        selected = on,
                        onClick = { onChange(suzgec.copy(eserler = if (on) suzgec.eserler - id else suzgec.eserler + id)) },
                        label = { Text("$ad ($sayi)") },
                    )
                }
            }
        }
        Text("Tarih", style = MaterialTheme.typography.labelLarge)
        FlowRow(bosluk, horizontalArrangement = araliklar) {
            DefterTarihi.entries.forEach { t ->
                val on = suzgec.tarih == t
                FilterChip(
                    selected = on,
                    onClick = {
                        if (t == DefterTarihi.ARALIK) aralikSec = true else onChange(suzgec.copy(tarih = t, bas = null, son = null))
                    },
                    label = { Text(if (t == DefterTarihi.ARALIK && on) aralikYazisi(suzgec) else if (t == DefterTarihi.ARALIK) "Aralık seç…" else t.label) },
                )
            }
        }
        if (renkVar) {
            Text("Renk", style = MaterialTheme.typography.labelLarge)
            FlowRow(bosluk, horizontalArrangement = araliklar) {
                RENKLER.forEach { (no, ad, renk) ->
                    val on = no in suzgec.renkler
                    FilterChip(
                        selected = on,
                        onClick = { onChange(suzgec.copy(renkler = if (on) suzgec.renkler - no else suzgec.renkler + no)) },
                        label = { Text(ad) },
                        leadingIcon = { Box(Modifier.size(12.dp).background(renk, CircleShape)) },
                    )
                }
            }
        }
    }

    if (aralikSec) {
        val durum = rememberDateRangePickerState(
            initialSelectedStartDateMillis = suzgec.bas?.let(::yereldenUtc),
            initialSelectedEndDateMillis = suzgec.son?.let(::yereldenUtc),
        )
        DatePickerDialog(
            onDismissRequest = { aralikSec = false },
            confirmButton = {
                TextButton(
                    enabled = durum.selectedStartDateMillis != null,
                    onClick = {
                        val bas = durum.selectedStartDateMillis
                        if (bas != null) {
                            val son = durum.selectedEndDateMillis ?: bas
                            onChange(suzgec.copy(tarih = DefterTarihi.ARALIK, bas = gunBasi(bas), son = gunSonu(son)))
                        }
                        aralikSec = false
                    },
                ) { Text("Uygula") }
            },
            dismissButton = { TextButton(onClick = { aralikSec = false }) { Text("Vazgeç") } },
        ) {
            DateRangePicker(state = durum, modifier = Modifier.weight(1f))
        }
    }
}

/** Takvimin verdiği gün (UTC gece yarısı) → yerel günün başı / sonu. */
private fun gunBasi(utc: Long): Long =
    Instant.ofEpochMilli(utc).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun gunSonu(utc: Long): Long =
    Instant.ofEpochMilli(utc).atZone(ZoneOffset.UTC).toLocalDate().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1

private fun yereldenUtc(yerel: Long): Long =
    Instant.ofEpochMilli(yerel).atZone(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun aralikYazisi(s: DefterSuzgeci): String {
    val f = java.text.SimpleDateFormat("d.MM.yy", java.util.Locale.forLanguageTag("tr"))
    val b = s.bas ?: return "Aralık"
    val e = s.son ?: return f.format(java.util.Date(b))
    return f.format(java.util.Date(b)) + " – " + f.format(java.util.Date(e))
}
