package tr.mehaz.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazFonts
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.ders.DersServisi
import tr.mehaz.app.ders.DersDizisi
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.mim.KonusKurallari
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.okuyucu.OkuyucuActivity
import tr.mehaz.app.ses.DinleDugmesi
import tr.mehaz.app.ses.Dinleyici
import tr.mehaz.app.ses.MikrofonDugmesi
import tr.mehaz.app.ses.Seslendirici

/** Dersler (3.4.0, K90; İngilizce ve Tekrar 3.5.0, K92): kaldığı yerden sürer; sağ üstte ders seçimi. Bütün işler [DersServisi]'nde. */
@Composable
internal fun ColumnScope.DersEkrani(onModeller: () -> Unit, onGeri: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { DersServisi.ac(context) }
    DisposableEffect(Unit) { onDispose { Seslendirici.sus() } }
    val d = DersServisi.durum
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), modifier = Modifier.fillMaxWidth()) {
        YuvarlakDugme(MehazIcons.arrowLeft, "Geri", onGeri)
        Text(d.baslik, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (d.acik) YuvarlakDugme(MehazIcons.library, "Dersler") { DersServisi.liste(context) }
    }
    if (!d.acik) { Dersler(d); return }
    val kaydir = rememberScrollState()
    LaunchedEffect(d.ogeler.size, d.hazirlaniyor, kaydir.maxValue) { kaydir.animateScrollTo(kaydir.maxValue) }
    Column(Modifier.weight(1f).verticalScroll(kaydir).padding(vertical = MehazTokens.Space.L.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
        d.ogeler.forEachIndexed { i, o -> OgeSatiri(i, o, onModeller) }
        d.hazirlaniyor?.let { h ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(h, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = MehazTokens.Space.S.dp))
            }
        }
        d.hata?.let { Not(it, renk = MaterialTheme.colorScheme.error) }
    }
    if (d.sonraki != null) Button(onClick = { DersServisi.sonraki(context) }, modifier = Modifier.fillMaxWidth().padding(bottom = MehazTokens.Space.M.dp)) { Text(d.sonraki) }
    else if (d.soruVar) CevapKutusu(d.dil, onModeller)
}

@Composable
private fun ColumnScope.Dersler(d: DersServisi.Durum) {
    val context = LocalContext.current
    var kitapSec by remember { mutableStateOf(false) }
    val kitaplar = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
    val yerler = DersServisi.yerler
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = MehazTokens.Space.L.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
        d.hata?.let { Not(it, renk = MaterialTheme.colorScheme.error) }
        if (DersServisi.tekrarSayisi > 0) AyarGrubu({ AyarSatiri(MehazIcons.refresh, "Tekrar", alt = "${DersServisi.tekrarSayisi} soru", onClick = { DersServisi.tekrarAc(context) }, ileri = true) })
        AyarBasligi("Kitabımdan")
        val sen = yerler.values.filter { it.anahtar.startsWith("kitap:") }.mapNotNull { y -> kitaplar.firstOrNull { "kitap:${it.id}" == y.anahtar }?.let { it to y } }
        AyarGrubu(
            *(sen.map<Pair<tr.mehaz.app.core.database.kitap.KitapKaydi, tr.mehaz.app.core.database.ders.DersDefteri.Yer>, @Composable () -> Unit> { (k, y) ->
                { AyarSatiri(MehazIcons.library, listOfNotNull(k.baslik, k.cilt).joinToString(" · "), alt = "Sayfa ${y.yer}", onClick = { DersServisi.kitapAc(context, k.id) }, ileri = true) }
            } + listOf<@Composable () -> Unit> { AyarSatiri(MehazIcons.plus, "Kitap seç", onClick = { kitapSec = true }) }).toTypedArray(),
        )
        for (z in DersDizisi.hepsi) {
        AyarBasligi(z.ad)
        AyarGrubuListe(z.hepsi) { x ->
            val y = yerler["${z.anahtar}${x.no}"]
            AyarSatiri(null, "${x.no}. ${x.ad}", alt = if (y != null && !y.bitti) "Kaldığın yer" else null, onClick = { DersServisi.dersAc(context, z, x) }, sag = {
                if (y?.bitti == true) Icon(painterResource(MehazIcons.check), contentDescription = "Bitti", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            })
        }
        }
    }
    if (kitapSec) {
        var ara by remember { mutableStateOf("") }
        // Arapça (alet) kitapları önce; arayınca bütün kütüphane.
        val l = remember(ara, kitaplar) {
            val q = KonusKurallari.sade(ara)
            if (q.isEmpty()) kitaplar.sortedBy { if (it.dal?.startsWith(ARAPCA_DALI) == true) 0 else if (it.dil == "ar") 1 else 2 }
            else kitaplar.filter { q in KonusKurallari.sade(it.baslik + " " + (it.muellif ?: "")) }
        }
        AlertDialog(
            onDismissRequest = { kitapSec = false }, title = { Text("Kitap") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    OutlinedTextField(ara, { ara = it }, placeholder = { Text("Kitap ara…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(l, key = { it.id }) { k ->
                            Text(
                                listOfNotNull(k.baslik, k.cilt).joinToString(" · "), style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { kitapSec = false; DersServisi.kitapAc(context, k.id) }.padding(MehazTokens.Space.M.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { kitapSec = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun OgeSatiri(i: Int, o: DersServisi.Oge, onModeller: () -> Unit) {
    val context = LocalContext.current
    val r = MaterialTheme.colorScheme
    val kart: @Composable (@Composable ColumnScope.() -> Unit) -> Unit = { ic ->
        Surface(shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp), color = r.surface, border = BorderStroke(1.dp, LocalMehazColors.current.border), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp), content = ic)
        }
    }
    when (o) {
        is DersServisi.Oge.Anlatim -> Text(o.metin, style = MaterialTheme.typography.bodyLarge)
        is DersServisi.Oge.Yonerge -> Text(o.metin, style = MaterialTheme.typography.titleMedium.copy(lineHeight = 34.sp))
        is DersServisi.Oge.Ornek -> kart {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DinleDugmesi("ders$i", o.yazi, o.dil, onModeller)
                Column(Modifier.weight(1f)) {
                    Text(o.yazi, style = yaziBicimi(o.dil), modifier = Modifier.fillMaxWidth())
                    Text(o.tr, style = MaterialTheme.typography.bodyMedium, color = r.onSurfaceVariant)
                }
            }
        }
        is DersServisi.Oge.Sayfa -> kart {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Sayfa ${o.no}", style = MaterialTheme.typography.bodyLarge)
                    if (o.ocr) Text("OCR – kontrol edilmedi", style = MaterialTheme.typography.bodySmall, color = r.onSurfaceVariant)
                }
                TextButton(onClick = { OkuyucuActivity.ac(context, o.kitap, o.no) }) { Text("Sayfayı aç") }
            }
        }
        is DersServisi.Oge.Mim -> Column {
            Text(o.metin, style = MaterialTheme.typography.bodyLarge)
            Text("Mim'in anlatımı, kaynak sayfadır.", style = MaterialTheme.typography.bodySmall, color = r.onSurfaceVariant)
        }
        is DersServisi.Oge.Benim -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Surface(shape = RoundedCornerShape(20.dp), color = r.surface, border = BorderStroke(1.dp, r.outline), modifier = Modifier.widthIn(max = 310.dp)) {
                Text(o.metin, style = yaziBicimi(o.dil), modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp))
            }
        }
        is DersServisi.Oge.Sonuc -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (o.dogru) Icon(painterResource(MehazIcons.check), contentDescription = null, tint = r.primary, modifier = Modifier.padding(end = MehazTokens.Space.XS.dp).size(20.dp))
                Text(o.metin, style = MaterialTheme.typography.bodyLarge)
            }
            kart {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val tam = o.kelimeler.joinToString(" ") { it.first }
                    if (o.sesli) DinleDugmesi("ders$i", tam, o.dil, onModeller)
                    Text(
                        buildAnnotatedString {
                            o.kelimeler.forEachIndexed { n, (k, tuttu) ->
                                if (n > 0) append(' ')
                                if (tuttu) append(k) else withStyle(SpanStyle(color = r.primary)) { append(k) }
                            }
                        },
                        style = yaziBicimi(o.dil), modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Yazarak ya da konuşarak cevap. Klavyede hareke bulmak zor olduğu için harekeler kutunun üstündedir. */
@Composable
private fun CevapKutusu(dil: String, onModeller: () -> Unit) {
    val context = LocalContext.current
    val r = MaterialTheme.colorScheme
    var yazi by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().klavyeAlani()) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            if (dil == "ar") for (h in HAREKELER) Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button) {
                    val s = yazi.selection.max
                    val t = yazi.text.substring(0, s) + h + yazi.text.substring(s)
                    if (s > 0 && t.length <= 300) yazi = TextFieldValue(t, TextRange(s + 1))
                },
                contentAlignment = Alignment.Center,
            ) { Text("ـ$h", style = ARAPCA.copy(fontSize = 22.sp)) }
        }
        TextButton(onClick = { Dinleyici.iptal("ders"); yazi = TextFieldValue(""); DersServisi.bilmiyorum(context) }) { Text("Bilmiyorum") }
    }
    Surface(shape = RoundedCornerShape(28.dp), color = r.surface, border = BorderStroke(0.5.dp, LocalMehazColors.current.border.copy(alpha = 0.7f)), modifier = Modifier.fillMaxWidth().padding(bottom = MehazTokens.Space.S.dp).klavyeAlani()) {
        Row(Modifier.padding(MehazTokens.Space.S.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            BasicTextField(
                value = yazi, onValueChange = { if (it.text.length <= 300) yazi = it }, textStyle = if (dil == "ar") ARAPCA.copy(color = r.onSurface, fontSize = 24.sp) else MaterialTheme.typography.bodyLarge.copy(color = r.onSurface), cursorBrush = SolidColor(r.primary), maxLines = 3,
                modifier = Modifier.weight(1f).heightIn(min = 44.dp).padding(horizontal = MehazTokens.Space.M.dp),
                decorationBox = { ic ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (yazi.text.isEmpty()) Text(if (dil == "ar") "Arapça yaz" else "İngilizce yaz", style = MaterialTheme.typography.bodyLarge, color = r.onSurfaceVariant)
                        ic()
                    }
                },
            )
            // Yalnız Arapça bilen modelle İngilizce dinlenmez.
            val ekli = Modeller.liste.orEmpty().firstOrNull { it.id == Modeller.secili[ModelRolu.ARAPCA_DINLEME] }
            if (dil == "ar" || ekli == null || ekli.boyut == 1) MikrofonDugmesi("ders", 44.dp, yazi.text, { yazi = TextFieldValue(it, TextRange(it.length)) }, onModeller, ModelRolu.ARAPCA_DINLEME, dil)
            Surface(
                shape = CircleShape, color = r.primary,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, enabled = yazi.text.isNotBlank()) {
                    Dinleyici.iptal("ders")
                    val t = yazi.text
                    yazi = TextFieldValue("")
                    DersServisi.cevapla(context, t)
                },
            ) { Box(contentAlignment = Alignment.Center) { Icon(painterResource(MehazIcons.arrowUp), contentDescription = "Gönder", tint = r.onPrimary, modifier = Modifier.size(22.dp)) } }
        }
    }
}

@Composable
private fun yaziBicimi(dil: String): TextStyle = if (dil == "ar") ARAPCA else MaterialTheme.typography.titleMedium

/** Üstün, ötre, esre, cezim, şedde, iki üstün, iki ötre, iki esre. */
private val HAREKELER = listOf('\u064E', '\u064F', '\u0650', '\u0652', '\u0651', '\u064B', '\u064C', '\u064D')
private const val ARAPCA_DALI = "cat-09"
private val ARAPCA = TextStyle(fontFamily = MehazFonts.arabic, fontSize = 28.sp, lineHeight = 48.sp, textDirection = TextDirection.Rtl)
