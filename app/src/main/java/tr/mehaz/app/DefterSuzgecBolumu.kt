package tr.mehaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Vurgu renkleri (OKUYUCU: 1 sarı, 2 yeşil, 3 pembe). */
private val RENKLER = listOf(Triple(1, "Sarı", Color(0xFFF2B531)), Triple(2, "Yeşil", Color(0xFF4FB67B)), Triple(3, "Pembe", Color(0xFFE8607E)))

/** Defterim süzgecinin açılır satırları. */
private enum class DefterSatiri { ESER, ETIKET, TARIH, RENK }

/**
 * Defterim süzgeci (Görev 4.4, düzen K39): Eser · Etiket · Tarih · Renk satırları; dokununca altında liste açılır
 * (aynı anda bir tane). [kayitlar]: bu bölümün bütün kayıtları (eser listesi buradan). Seçim [onChange] ile
 * [MenuState.defterSuzgec]'e yazılır.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefterSuzgecBolumu(
    suzgec: DefterSuzgeci,
    kayitlar: List<Defter.Kayit>,
    renkVar: Boolean,
    onChange: (DefterSuzgeci) -> Unit,
) {
    var aralikSec by remember { mutableStateOf(false) }
    var acik by rememberSaveable { mutableStateOf<DefterSatiri?>(null) }
    var sorgu by rememberSaveable { mutableStateOf("") }
    val ac = { s: DefterSatiri -> acik = if (acik == s) null else s }
    Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp)) {
        val eserler = kayitlar.groupBy { it.kitapId }.map { (id, l) -> Triple(id, DefterListesi.kitapAdi(l.first()), l.size) }
            .sortedBy { it.second }
        AcilirSatir(
            "Eser",
            when (suzgec.eserler.size) {
                0 -> "Tümü"
                1 -> eserler.firstOrNull { it.first in suzgec.eserler }?.second ?: "1 eser"
                else -> "${suzgec.eserler.size} eser"
            },
            acik == DefterSatiri.ESER,
        ) { ac(DefterSatiri.ESER) }
        if (acik == DefterSatiri.ESER) {
            Column(Modifier.padding(start = MehazTokens.Space.M.dp)) {
                if (eserler.size > 6) ListeAramaKutusu(sorgu, { sorgu = it }, "Eser ara…")
                if (sorgu.isBlank()) TekSecimSatiri("Tümü", secili = suzgec.eserler.isEmpty(), onClick = { onChange(suzgec.copy(eserler = emptySet())) })
                val gorunen = ListeArama.suz(eserler, sorgu) { it.second }
                if (eserler.isEmpty()) BosListe("Bu bölümde kayıt yok.") else if (gorunen.isEmpty()) BosListe("“$sorgu” ile eşleşen yok.")
                gorunen.forEach { (id, ad, sayi) ->
                    val on = id in suzgec.eserler
                    CokluSecimSatiri(ad, secili = on, sayi = sayi, onChange = {
                        onChange(suzgec.copy(eserler = if (on) suzgec.eserler - id else suzgec.eserler + id))
                    })
                }
            }
        }
        val etiketler = DefterListesi.etiketler(kayitlar)
        // Hiç etiket yokken satır da yoktur; seçiliyken bölüm değişince kaldırılabilsin diye durur.
        if (etiketler.isNotEmpty() || suzgec.etiketler.isNotEmpty()) {
            SecenekAyraci()
            AcilirSatir(
                "Etiket",
                if (suzgec.etiketler.isEmpty()) "Tümü" else etiketler.filter { it.first in suzgec.etiketler }.joinToString(", ") { it.second }.ifEmpty { "${suzgec.etiketler.size} etiket" },
                acik == DefterSatiri.ETIKET,
            ) { ac(DefterSatiri.ETIKET) }
            if (acik == DefterSatiri.ETIKET) {
                Column(Modifier.padding(start = MehazTokens.Space.M.dp)) {
                    TekSecimSatiri("Tümü", secili = suzgec.etiketler.isEmpty(), onClick = { onChange(suzgec.copy(etiketler = emptySet())) })
                    etiketler.forEach { (anahtar, ad, sayi) ->
                        val on = anahtar in suzgec.etiketler
                        CokluSecimSatiri(ad, secili = on, sayi = sayi, onChange = { onChange(suzgec.copy(etiketler = if (on) suzgec.etiketler - anahtar else suzgec.etiketler + anahtar)) })
                    }
                }
            }
        }
        SecenekAyraci()
        AcilirSatir(
            "Tarih",
            if (suzgec.tarih == DefterTarihi.ARALIK) aralikYazisi(suzgec) else suzgec.tarih.label,
            acik == DefterSatiri.TARIH,
        ) { ac(DefterSatiri.TARIH) }
        if (acik == DefterSatiri.TARIH) {
            Column(Modifier.padding(start = MehazTokens.Space.M.dp).selectableGroup()) {
                DefterTarihi.entries.forEach { t ->
                    TekSecimSatiri(
                        if (t == DefterTarihi.ARALIK) "Aralık seç…" else t.label,
                        secili = suzgec.tarih == t,
                        aciklama = if (t == DefterTarihi.ARALIK && suzgec.tarih == t) aralikYazisi(suzgec) else null,
                        onClick = {
                            if (t == DefterTarihi.ARALIK) {
                                aralikSec = true
                            } else {
                                onChange(suzgec.copy(tarih = t, bas = null, son = null))
                                acik = null
                            }
                        },
                    )
                }
            }
        }
        if (renkVar) {
            SecenekAyraci()
            AcilirSatir(
                "Renk",
                if (suzgec.renkler.isEmpty()) "Tümü" else RENKLER.filter { it.first in suzgec.renkler }.joinToString(", ") { it.second },
                acik == DefterSatiri.RENK,
            ) { ac(DefterSatiri.RENK) }
            if (acik == DefterSatiri.RENK) {
                Column(Modifier.padding(start = MehazTokens.Space.M.dp)) {
                    TekSecimSatiri("Tümü", secili = suzgec.renkler.isEmpty(), onClick = { onChange(suzgec.copy(renkler = emptySet())) })
                    RENKLER.forEach { (no, ad, renk) ->
                        val on = no in suzgec.renkler
                        CokluSecimSatiri(
                            ad,
                            secili = on,
                            onChange = { onChange(suzgec.copy(renkler = if (on) suzgec.renkler - no else suzgec.renkler + no)) },
                            on = { Box(Modifier.size(14.dp).background(renk, CircleShape)) },
                        )
                    }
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
                            acik = null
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

/** Defterim süzgecinin satırı: başlık, değer, açıkken aşağı bakan ok. */
@Composable
private fun AcilirSatir(baslik: String, deger: String, acik: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .clickable(role = Role.Button, onClickLabel = if (acik) "$baslik listesini kapat" else "$baslik listesini aç", onClick = onClick),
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
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painterResource(MehazIcons.chevronRight),
            contentDescription = null,
            modifier = Modifier.size(18.dp).rotate(if (acik) 90f else 0f),
        )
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
