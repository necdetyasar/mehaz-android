package tr.mehaz.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.sohbet.Hafiza
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.ezber.EzberDefteri
import tr.mehaz.app.ezber.EzberSozu
import tr.mehaz.app.mim.HafizaTuru
import tr.mehaz.app.mim.KonusIstemi
import tr.mehaz.app.mim.KonusServisi
import tr.mehaz.app.mim.MimIsKurali
import tr.mehaz.app.mim.MimIsi
import tr.mehaz.app.mim.MimYolu
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.ses.DinleDugmesi
import tr.mehaz.app.ses.Dinleyici
import tr.mehaz.app.ses.MikrofonDugmesi

/**
 * Mim (3.3.0, K84; 3.3.2 K87: kendi odası ve tek karakteri): üstte geri, konuşmalar ve Hafızam; ortada konuşma, altta
 * yazma kutusu. Bütün işler [KonusServisi]'nde; ekran yalnız gösterir.
 */
@Composable
fun KonusEkrani(padding: PaddingValues, ara: AraState, onSecenekler: () -> Unit, onModeller: () -> Unit, onDeftereIsle: (String) -> Unit, onEzber: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        Modeller.yukle(context)
        KonusServisi.ac(context)
    }
    val yon = LocalLayoutDirection.current
    val d = KonusServisi.durum
    val acilis = ara.konus == KonusSayfasi.SOHBET && d.sohbet == null && d.mesajlar.isEmpty() && d.yazilan == null
    if (Kilit.kapali && ara.konus != KonusSayfasi.DERS) { KilitliMim(padding) { ara.konus = null }; return }
    MimOdasi(isikli = acilis || ara.konus == KonusSayfasi.SES) { Column(
        Modifier
            .fillMaxSize()
            .padding(start = padding.calculateStartPadding(yon), end = padding.calculateEndPadding(yon), top = padding.calculateTopPadding())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom))
            .padding(bottom = MehazTokens.Space.S.dp),
    ) {
        when (ara.konus) {
            KonusSayfasi.GECMIS -> Konusmalar { ara.konus = KonusSayfasi.SOHBET }
            KonusSayfasi.HAFIZAM -> Hafizam { ara.konus = KonusSayfasi.SOHBET }
            KonusSayfasi.SES -> SesEkrani(onModeller) { ara.konus = KonusSayfasi.SOHBET }
            KonusSayfasi.DERS -> DersEkrani(onModeller) { ara.konus = KonusSayfasi.SOHBET }
            else -> Sohbet(ara, onSecenekler, onModeller, onDeftereIsle, onEzber)
        }
    } }
}

/** Mim kilitliyken (3.5.0, K92): parmak izi bir kez kendiliğinden sorulur; vazgeçilirse düğmeyle. */
@Composable
private fun KilitliMim(padding: PaddingValues, onGeri: () -> Unit) {
    val a = LocalActivity.current
    val ac = { a?.let { Kilit.sor(it) }; Unit }
    LaunchedEffect(Unit) { ac() }
    MimOdasi(isikli = false) {
        Column(Modifier.fillMaxSize().padding(padding)) {
            UstSatir("Mim", onGeri)
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.L.dp, Alignment.CenterVertically)) {
                Icon(painterResource(MehazIcons.kilit), contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(48.dp))
                Text("Kilitli", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                Button(onClick = ac) { Text("Aç") }
            }
        }
    }
}

@Composable
private fun UstSatir(baslik: String, onGeri: () -> Unit, sag: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), modifier = Modifier.fillMaxWidth()) {
        YuvarlakDugme(MehazIcons.arrowLeft, "Geri", onGeri)
        Text(baslik, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        sag()
    }
}

@Composable
private fun ColumnScope.Sohbet(ara: AraState, onSecenekler: () -> Unit, onModeller: () -> Unit, onDeftereIsle: (String) -> Unit, onEzber: () -> Unit) {
    val context = LocalContext.current
    val d = KonusServisi.durum
    var yazi by rememberSaveable { mutableStateOf("") }
    var duzeltilen by rememberSaveable { mutableStateOf<String?>(null) }
    val eski = d.mesajlar.firstOrNull { it.id == duzeltilen }?.takeIf(KonusServisi::duzeltilebilir)
    UstSatir("Mim", { ara.konus = null }) {
        Spacer(Modifier.weight(1f))
        YuvarlakDugme(MehazIcons.history, "Konuşmalar") { ara.konus = KonusSayfasi.GECMIS }
        YuvarlakDugme(MehazIcons.hafiza, "Hafızam") { ara.konus = KonusSayfasi.HAFIZAM }
    }
    if (d.sohbet == null && d.mesajlar.isEmpty() && d.yazilan == null) {
        Acilis(Modifier.weight(1f), onModeller)
    } else {
        Mesajlar(d, Modifier.weight(1f), onSor = { ara.sordaAra(context, it) }, onModeller = onModeller, onDeftereIsle = onDeftereIsle, onDers = { dil -> tr.mehaz.app.ders.DersServisi.diziAc(context, dil); ara.konus = KonusSayfasi.DERS }, onEzber = onEzber) { duzeltilen = it.id; yazi = it.metin }
    }
    if (eski != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = MehazTokens.Space.L.dp)) {
        Text(if (d.mesajlar.any { it.rol == SohbetGecmisi.Rol.BEN && it.sira > eski.sira }) "Düzenliyorsun, sonrası silinir" else "Mesajını düzenliyorsun", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        TextButton(onClick = { duzeltilen = null; yazi = "" }) { Text("Vazgeç") }
    }
    YazmaKutusu(yazi, { yazi = it }, { t -> if (eski != null) KonusServisi.duzelt(context, eski, t) else KonusServisi.gonder(context, t); duzeltilen = null; yazi = "" }, d.yazilan != null, onSecenekler, onSes = { ara.konus = KonusSayfasi.SES }, onModeller = onModeller)
    Text(
        "Mim yanılabilir, kaynak değildir.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = MehazTokens.Space.S.dp),
    )
}

@Composable
private fun Acilis(modifier: Modifier, onModeller: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.L.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(MehazIcons.mimHarf), contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(84.dp))
        Text("Bugün nasılsın?", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        val soz = KonusServisi.sorulacakSoz()
        when {
            Modeller.liste != null && ModelRolu.DIL !in Modeller.secili -> TextButton(onClick = onModeller) { Text("Dil modeli pasif", textAlign = TextAlign.Center) }
            soz != null -> Kart {
                Text("${KonusIstemi.tarih(soz.olusturma)} günü söz vermiştin. Yaptın mı?", style = MaterialTheme.typography.bodyLarge)
                Text("“${soz.metin}”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IkiDugme("Yaptım", { KonusServisi.sozCevabi(context, soz, true) }, "Yapamadım", { KonusServisi.sozCevabi(context, soz, false) })
            }
        }
    }
}

@Composable
private fun Kart(icerik: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, LocalMehazColors.current.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(MehazTokens.Space.L.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp), content = icerik)
    }
}

@Composable
private fun IkiDugme(ilk: String, onIlk: () -> Unit, ikinci: String, onIkinci: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), modifier = Modifier.padding(top = MehazTokens.Space.S.dp)) {
        Button(onClick = onIlk) { Text(ilk) }
        OutlinedButton(onClick = onIkinci) { Text(ikinci) }
    }
}

@Composable
private fun Mesajlar(d: KonusServisi.Durum, modifier: Modifier, onSor: (String) -> Unit, onModeller: () -> Unit, onDeftereIsle: (String) -> Unit, onDers: (String) -> Unit, onEzber: () -> Unit, onDuzelt: (SohbetGecmisi.Mesaj) -> Unit) {
    val context = LocalContext.current
    val liste = rememberLazyListState()
    // Ters liste: en alttaki satır 0'dır. Kullanıcı yukarı kaydırmadıysa yazılan metin hep görünür.
    val l = d.mesajlar
    LaunchedEffect(l.size, d.yazilan != null) { liste.scrollToItem(0) }
    var silinecek by remember { mutableStateOf<SohbetGecmisi.Mesaj?>(null) }
    silinecek?.let { m -> Onay("Bu mesaj silinsin mi?", if (m.rol == SohbetGecmisi.Rol.BEN && KonusServisi.cevabi(m) != null) "Mim'in cevabı da silinir." else "Geri getirilemez.", "Sil", { silinecek = null }) { KonusServisi.mesajSil(context, m) } }
    LazyColumn(
        state = liste, reverseLayout = true, modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = MehazTokens.Space.L.dp),
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.L.dp),
    ) {
        d.hata?.let { h ->
            item("hata") {
                Kart {
                    Text(h, style = MaterialTheme.typography.bodyMedium)
                    if (d.modelGerek) Button(onClick = onModeller) { Text("Modeller") }
                    else if (l.lastOrNull()?.rol == SohbetGecmisi.Rol.BEN) OutlinedButton(onClick = { KonusServisi.yeniden(context) }) { Text("Yeniden dene") }
                }
            }
        }
        d.yazilan?.let { y ->
            item("yazilan") {
                Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    if (y.isNotEmpty()) MimYazisi(y)
                    // "Devam et"te yarım cevap dururken model açılıyor ya da okuyor olabilir.
                    if (y.isEmpty() || KonusServisi.bekliyor) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = MehazTokens.Space.XS.dp)) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(KonusServisi.asama ?: "Düşünüyor", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = MehazTokens.Space.S.dp))
                    }
                }
            }
        }
        items(l.indices.reversed().toList(), key = { l[it].id }) { i ->
            val m = l[i]
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp), modifier = Modifier.fillMaxWidth()) {
                when {
                    m.rol == SohbetGecmisi.Rol.BEN -> Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                        BasiliMenu(listOfNotNull(("Düzenle" to { onDuzelt(m) }).takeIf { KonusServisi.duzeltilebilir(m) }, "Kopyala" to { kopyala(context, m.metin) }, "Sil" to { silinecek = m })) { BenimMesaj(m, it) }
                        // Cevapsız kalan mesaj; hata kartının kendi "Yeniden dene"si varsa burada tekrar etmez.
                        if (i == l.lastIndex && d.hata == null && KonusServisi.yenidenYazilabilir()) MesajDugmesi(MehazIcons.refresh, "Yeniden yazdır") { KonusServisi.yenidenYaz(context) }
                    }
                    m.etiket == KonusServisi.SOR -> {
                        val soru = l.getOrNull(i - 1)?.metin.orEmpty()
                        Kart {
                            Text(m.metin, style = MaterialTheme.typography.bodyLarge)
                            Text("“$soru”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = { onSor(soru) }, modifier = Modifier.padding(top = MehazTokens.Space.S.dp)) { Text("Sor'da ara") }
                        }
                    }
                    m.etiket == KonusServisi.IS -> IsKarti(m, onSor, onDers, onEzber)
                    m.etiket.startsWith(KonusServisi.AGIR) -> Kart {
                        Text(m.metin, style = MaterialTheme.typography.bodyLarge)
                        IkiDugme("112'yi ara", { ara(context, "112") }, "183'ü ara", { ara(context, "183") })
                    }
                    else -> Column {
                        BasiliMenu(listOf("Kopyala" to { kopyala(context, m.metin) }, "Sil" to { silinecek = m })) { MimYazisi(m.metin, it) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (i == l.lastIndex && KonusServisi.surdurulebilir()) TextButton(onClick = { KonusServisi.devamEt(context) }) { Text("Devam et") }
                            DinleDugmesi(m.id, m.metin, "tr", onModeller)
                            MesajDugmesi(MehazIcons.copy, "Kopyala") { kopyala(context, m.metin) }
                            if (i == l.lastIndex && KonusServisi.yenidenYazilabilir()) MesajDugmesi(MehazIcons.refresh, "Yeniden yazdır") { KonusServisi.yenidenYaz(context) }
                        }
                    }
                }
                // Hafıza kartı Mim'in cevabının altında; cevap yoksa (durduruldu, hata) mesajın altında.
                val sahip = if (m.rol == SohbetGecmisi.Rol.BEN) m.takeIf { l.getOrNull(i + 1)?.rol != SohbetGecmisi.Rol.MODEL && !(i == l.lastIndex && d.yazilan != null) } else l.getOrNull(i - 1)
                sahip?.let { HafizaKarti(it); DeftereIsle(it, onDeftereIsle) }
            }
        }
    }
}

/** Mim'in yapacağı iş (3.8.0, K95): düğmeye basılmadan hiçbir şey olmaz. */
@Composable
private fun IsKarti(m: SohbetGecmisi.Mesaj, onSor: (String) -> Unit, onDers: (String) -> Unit, onEzber: () -> Unit) {
    val context = LocalContext.current
    val k = KonusServisi.isKarti(m) ?: return
    fun kur() { KonusServisi.hatirlatmaKur(context, m)?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show() } }
    // Bildirim izni yoksa önce sorulur; verilmezse hatırlatma kurulmaz, çünkü görünmezdi.
    val izin = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { verildi ->
        if (verildi) kur() else android.widget.Toast.makeText(context, "Bildirim izni gerekli", android.widget.Toast.LENGTH_LONG).show()
    }
    val solgun = MaterialTheme.colorScheme.onSurfaceVariant
    when (val i = k.is_) {
        is MimIsi.Hatirlat -> {
            val yazi = listOf(MimIsKurali.vakitYazisi(i.an, i.tekrar, m.zaman), i.ne).filter { it.isNotEmpty() }.joinToString(" · ")
            when (k.durum) {
                KonusServisi.BEKLIYOR -> Kart {
                    Text(m.metin, style = MaterialTheme.typography.bodyLarge)
                    Text(yazi, style = MaterialTheme.typography.titleMedium)
                    IkiDugme("Kur", { if (tr.mehaz.app.hatirlatma.BildirimIzni.acik(context)) kur() else izin.launch(android.Manifest.permission.POST_NOTIFICATIONS) }, "Vazgeç", { KonusServisi.isBirak(context, m) })
                }
                KonusServisi.KABUL -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = MehazTokens.Space.XS.dp)) {
                    Icon(painterResource(MehazIcons.check), contentDescription = null, tint = LocalMehazColors.current.accent, modifier = Modifier.size(18.dp))
                    Text("Kuruldu · $yazi", style = MaterialTheme.typography.bodyMedium, color = solgun, modifier = Modifier.weight(1f).padding(start = MehazTokens.Space.S.dp))
                    TextButton(onClick = { KonusServisi.isBirak(context, m) }) { Text("Geri al") }
                }
                else -> Text("Kurulmadı · $yazi", style = MaterialTheme.typography.bodyMedium, color = solgun)
            }
        }
        is MimIsi.SaatSor -> MimYazisi(m.metin)
        is MimIsi.KitapAc -> if (k.kitaplar.isEmpty()) MimYazisi(m.metin) else Kart {
            Text(m.metin, style = MaterialTheme.typography.bodyLarge)
            k.kitaplar.forEach { (id, ad) ->
                OutlinedButton(onClick = {
                    if (tr.mehaz.app.kutuphane.Kitaplar.kitap(id) == null) android.widget.Toast.makeText(context, "Kitap kütüphanede bulunamadı", android.widget.Toast.LENGTH_SHORT).show()
                    else tr.mehaz.app.okuyucu.OkuyucuActivity.ac(context, id, i.sayfa)
                }, modifier = Modifier.fillMaxWidth()) { Text(ad + (i.sayfa?.let { " · s. $it" } ?: ""), maxLines = 2) }
            }
        }
        is MimIsi.Ara -> Kart {
            Text(m.metin, style = MaterialTheme.typography.bodyLarge)
            Text("“${i.soru}”", style = MaterialTheme.typography.bodyMedium, color = solgun)
            Button(onClick = { onSor(i.soru) }, modifier = Modifier.padding(top = MehazTokens.Space.S.dp)) { Text("Sor'da ara") }
        }
        is MimIsi.Ders -> Kart {
            Text(m.metin, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { onDers(if (i.ingilizce) "en" else "ar") }) { Text(if (i.ingilizce) "İngilizce dersi" else "Arapça dersi") }
        }
        MimIsi.EzberAc -> Kart {
            Text(m.metin, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onEzber) { Text("Ezber defteri") }
        }
    }
}

@Composable
private fun MesajDugmesi(@DrawableRes simge: Int, ad: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(simge), contentDescription = ad, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/** Yalnız arama ekranını açar; arama izni gerekmez, kendiliğinden aramaz. */
private fun ara(c: Context, no: String) {
    runCatching { c.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$no"))) }
        .onFailure { android.widget.Toast.makeText(c, "Açılamadı. $no numarasını elle ara.", android.widget.Toast.LENGTH_LONG).show() }
}

private fun kopyala(c: Context, metin: String) {
    panoyaKopyala(c, "Mim", metin)
    android.widget.Toast.makeText(c, "Kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
}

/** Mesaja uzun basınca açılan menü (3.7.0, K94). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BasiliMenu(secenekler: List<Pair<String, () -> Unit>>, icerik: @Composable (Modifier) -> Unit) {
    var acik by remember { mutableStateOf(false) }
    Box {
        icerik(Modifier.combinedClickable(interactionSource = null, indication = null, onLongClickLabel = "Seçenekler", onLongClick = { acik = true }, onClick = {}))
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            secenekler.forEach { (ad, is_) -> DropdownMenuItem(text = { Text(ad, color = if (ad == "Sil") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }, onClick = { acik = false; is_() }) }
        }
    }
}

@Composable
private fun BenimMesaj(m: SohbetGecmisi.Mesaj, basili: Modifier) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, LocalMehazColors.current.border),
            modifier = Modifier.widthIn(max = 310.dp).then(basili),
        ) {
            Text(m.metin, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp))
        }
    }
}

@Composable
private fun MimYazisi(metin: String, modifier: Modifier = Modifier) {
    Box(modifier) {
        Text(metin, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(start = MehazTokens.Space.XS.dp, end = MehazTokens.Space.XL.dp))
    }
}

/** "Mülk'ü tekrar ettim": bugünkü mesajsa ve defterde bugün işlenmemişse düğme; nasıl geçtiğini kullanıcı seçer (3.4.0, K90). */
@Composable
private fun DeftereIsle(m: SohbetGecmisi.Mesaj, onIsle: (String) -> Unit) {
    val d = EzberDefteri.durum ?: return
    val yerler = remember(m.id, d) {
        val gun = java.time.Instant.ofEpochMilli(m.zaman).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val biten = d.gun.biten.map { it.first.id }
        if (gun != d.bugun) emptyList()
        else EzberSozu.bul(m.metin, d.hepsi.map { Triple(it.id, it.sure, it.baslik) }).filter { it !in biten }.mapNotNull { id -> d.hepsi.firstOrNull { it.id == id } }.take(3)
    }
    for (b in yerler) OutlinedButton(onClick = { onIsle(b.id) }) {
        Icon(painterResource(MehazIcons.notebook), contentDescription = null, modifier = Modifier.size(18.dp))
        Text("Deftere işle" + if (yerler.size > 1) " · ${b.baslik}" else "", modifier = Modifier.padding(start = MehazTokens.Space.S.dp))
    }
}

@Composable
private fun HafizaKarti(m: SohbetGecmisi.Mesaj) {
    val context = LocalContext.current
    val (o, durum) = KonusServisi.kart(m) ?: return
    when (durum) {
        KonusServisi.BEKLIYOR -> Kart {
            Text("Bunu hatırlayayım mı?", style = MaterialTheme.typography.bodyLarge)
            Text("“${o.soz}”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            IkiDugme("Hatırla", { KonusServisi.oneriCevabi(context, m, true) }, "Gerek yok", { KonusServisi.oneriCevabi(context, m, false) })
        }
        // Küçük satır: açık söz ve hedef sormadan yazılır, tek dokunuşla geri alınır (3.3.2, K87).
        KonusServisi.KABUL -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = MehazTokens.Space.XS.dp)) {
            Icon(painterResource(MehazIcons.hafiza), contentDescription = null, tint = LocalMehazColors.current.accent, modifier = Modifier.size(18.dp))
            Text(
                when (o.tur) { HafizaTuru.SOZ -> "Söz kaydedildi"; HafizaTuru.HEDEF -> "Hedef kaydedildi"; else -> "Hafızama yazdım" },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = MehazTokens.Space.S.dp),
            )
            TextButton(onClick = { KonusServisi.geriAl(context, m) }) { Text("Geri al") }
        }
    }
}

/** Kutu boşken sağda ses dalgası (sesli konuşma), yazınca "Gönder", cevap yazılırken "Durdur". Mikrofon söyleneni kutuya yazar. */
@Composable
private fun YazmaKutusu(yazi: String, onYazi: (String) -> Unit, onGonder: (String) -> Unit, yaziyor: Boolean, onSecenekler: () -> Unit, onSes: () -> Unit, onModeller: () -> Unit) {
    val renkler = MaterialTheme.colorScheme
    val sekil = RoundedCornerShape(28.dp)
    Surface(
        shape = sekil, color = renkler.surface, border = BorderStroke(0.5.dp, LocalMehazColors.current.border.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().klavyeAlani(),
    ) {
        Row(Modifier.padding(MehazTokens.Space.S.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Surface(shape = CircleShape, color = renkler.surfaceVariant, modifier = Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onSecenekler)) {
                Box(contentAlignment = Alignment.Center) { Icon(painterResource(MehazIcons.plus), contentDescription = "Bul, Sor, Mim", tint = renkler.onSurface, modifier = Modifier.size(24.dp)) }
            }
            val (deger, degis) = imlecSonda(yazi) { onYazi(it.take(KonusServisi.EN_UZUN_YAZI)) }
            BasicTextField(
                value = deger, onValueChange = degis,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = renkler.onSurface), cursorBrush = SolidColor(renkler.primary), maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp).padding(vertical = 10.dp),
                decorationBox = { ic ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (yazi.isEmpty()) Text("Mim'e yaz", style = MaterialTheme.typography.bodyLarge, color = renkler.onSurfaceVariant)
                        ic()
                    }
                },
            )
            val dolu = yazi.isNotBlank()
            MikrofonDugmesi("mim", 44.dp, yazi, { onYazi(it.take(KonusServisi.EN_UZUN_YAZI)) }, onModeller)
            Surface(
                shape = CircleShape, color = renkler.primary,
                modifier = Modifier.size(44.dp).clip(CircleShape).semantics { contentDescription = if (yaziyor) "Durdur" else if (dolu) "Gönder" else "Sesli konuşma" }.clickable(role = Role.Button) {
                    if (yaziyor) KonusServisi.durdur() else if (dolu) { Dinleyici.iptal("mim"); onGonder(yazi) } else onSes()
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (yaziyor) Surface(shape = RoundedCornerShape(3.dp), color = renkler.onPrimary, modifier = Modifier.size(14.dp)) {}
                    else Icon(painterResource(if (dolu) MehazIcons.arrowUp else MehazIcons.ses), contentDescription = null, tint = renkler.onPrimary, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Konusmalar(onGeri: () -> Unit) {
    val context = LocalContext.current
    var silinecek by remember { mutableStateOf<SohbetGecmisi.Sohbet?>(null) }
    var adlanan by remember { mutableStateOf<SohbetGecmisi.Sohbet?>(null) }
    var hepsi by remember { mutableStateOf(false) }
    val arama = remember { mutableStateOf("") }
    val l = KonusServisi.gecmis
    var bulunan by remember { mutableStateOf<List<SohbetGecmisi.Sohbet>?>(null) }
    LaunchedEffect(arama.value, l) { KonusServisi.gecmisteAra(context, arama.value) { q, s -> if (q == arama.value) bulunan = s } }
    UstSatir("Konuşmalar", onGeri) {
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { KonusServisi.yeni(); onGeri() }) { Text("Yeni konuşma") }
    }
    val g = if (arama.value.isBlank()) l else bulunan ?: l
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = MehazTokens.Space.L.dp)) {
        item("ara") {
        if (l.isEmpty()) Not("Henüz konuşma yok.")
        else OutlinedTextField(
            arama.value, { arama.value = it.take(100) }, singleLine = true, placeholder = { Text("Konuşmalarda ara") },
            leadingIcon = { Icon(painterResource(MehazIcons.search), contentDescription = null, modifier = Modifier.size(20.dp)) },
            shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth().padding(bottom = MehazTokens.Space.M.dp),
        )
        if (g.isEmpty() && l.isNotEmpty()) Not("Bulunamadı.")
        }
        ayarGrubu(g, { it.id }) { s ->
            AyarSatiri(null, s.baslik, alt = KonusIstemi.tarih(s.guncelleme), onClick = { KonusServisi.sec(context, s); onGeri() }, sag = { Row { SimgeDugmesi(MehazIcons.edit, "“${s.baslik}” adını değiştir") { adlanan = s }; SilDugmesi("“${s.baslik}” konuşmasını sil") { silinecek = s } } })
        }
        if (l.isNotEmpty() && arama.value.isBlank()) item("sil") { Ortada { TextButton(onClick = { hepsi = true }) { Text("Bütün konuşmaları sil", color = MaterialTheme.colorScheme.error) } } }
    }
    adlanan?.let { s ->
        var ad by remember(s.id) { mutableStateOf(s.baslik) }
        AlertDialog(
            onDismissRequest = { adlanan = null }, title = { Text("Konuşmanın adı") },
            text = { OutlinedTextField(ad, { ad = it.take(SohbetGecmisi.BASLIK_UZUNLUGU) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(enabled = ad.isNotBlank(), onClick = { KonusServisi.sohbetAdi(context, s.id, ad); adlanan = null }) { Text("Kaydet") } },
            dismissButton = { TextButton(onClick = { adlanan = null }) { Text("Vazgeç") } },
        )
    }
    silinecek?.let { s -> Onay("Bu konuşma silinsin mi?", "“${s.baslik}”\n\nGeri getirilemez.", "Sil", { silinecek = null }) { KonusServisi.sohbetSil(context, s.id) } }
    if (hepsi) Onay("Bütün konuşmalar silinsin mi?", "${l.size} konuşma silinir, geri gelmez. Hafızam kalır.", "Hepsini sil", { hepsi = false }) { KonusServisi.sohbetleriSil(context) }
}

@Composable
private fun ColumnScope.Hafizam(onGeri: () -> Unit) {
    val context = LocalContext.current
    var duzenlenen by remember { mutableStateOf<Hafiza.Kayit?>(null) }
    var silinecek by remember { mutableStateOf<Hafiza.Kayit?>(null) }
    var silinecekYol by remember { mutableStateOf<MimYolu?>(null) }
    var hepsi by remember { mutableStateOf(false) }
    val l = KonusServisi.hatiralar
    val yollar = KonusServisi.yollar
    UstSatir("Hafızam", onGeri)
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = MehazTokens.Space.M.dp)) {
        item("not") {
            Not("Mim'in senin hakkında bildiği her şey burada. Yalnız bu telefonda durur.")
            if (l.isEmpty() && yollar.isEmpty()) Not("Henüz bir şey yok.")
        }
        for (t in listOf(HafizaTuru.TANI, null, HafizaTuru.HEDEF, HafizaTuru.SOZ, HafizaTuru.SEVDIGI, HafizaTuru.ZORLUK)) {
            if (t == null) {
                // Mim'in önerdiği yollardan hangisi tuttu? Sayıları kod tutar (3.3.2, K87).
                if (yollar.isEmpty()) continue
                item("yol") { Bolum("Bana iyi gelen") }
                ayarGrubu(yollar, { "yol-${it.yol.name}" }) { y -> AyarSatiri(null, y.yol.ad, alt = y.yazi, sag = { SilDugmesi("${y.yol.ad} kaydını sil") { silinecekYol = y.yol } }) }
                continue
            }
            val k = l.filter { it.tur == t.ad }
            if (k.isEmpty()) continue
            item(t.ad) { Bolum(t.baslik) }
            ayarGrubu(k, { it.id }) { h ->
                AyarSatiri(
                    null, h.metin,
                    alt = listOfNotNull(
                        "“${h.soz}”".takeIf { h.metin != h.soz }, KonusIstemi.tarih(h.olusturma),
                        when (h.durum) { "done" -> "Yapıldı"; "failed" -> "Yapılmadı"; else -> null },
                    ).joinToString(" · "),
                    sag = {
                        Row {
                            SimgeDugmesi(MehazIcons.edit, "Düzelt") { duzenlenen = h }
                            SilDugmesi("Sil") { silinecek = h }
                        }
                    },
                )
            }
        }
        if (l.isNotEmpty() || yollar.isNotEmpty()) item("unut") { Ortada { TextButton(onClick = { hepsi = true }) { Text("Hepsini unut", color = MaterialTheme.colorScheme.error) } } }
    }
    duzenlenen?.let { h ->
        var yazi by remember(h.id) { mutableStateOf(h.metin) }
        AlertDialog(
            onDismissRequest = { duzenlenen = null }, title = { Text("Düzelt") },
            text = { OutlinedTextField(yazi, { yazi = it.take(Hafiza.EN_UZUN) }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(enabled = yazi.isNotBlank(), onClick = { KonusServisi.hatiraDuzelt(context, h.id, yazi); duzenlenen = null }) { Text("Kaydet") } },
            dismissButton = { TextButton(onClick = { duzenlenen = null }) { Text("Vazgeç") } },
        )
    }
    silinecek?.let { h -> Onay("Mim bunu unutsun mu?", "“${h.metin}”\n\nEski konuşmada yazıyorsa orada kalır.", "Unut", { silinecek = null }) { KonusServisi.hatiraSil(context, h.id) } }
    silinecekYol?.let { y -> Onay("Bu sayım silinsin mi?", "${y.ad}: sayım sıfırdan başlar.", "Sil", { silinecekYol = null }) { KonusServisi.yolSil(context, y) } }
    if (hepsi) Onay("Mim her şeyi unutsun mu?", "Hafızamdaki her şey silinir, geri getirilemez. Konuşmalar ve ezber defteri kalır.", "Hepsini unut", { hepsi = false }) { KonusServisi.hatiralariSil(context) }
}

@Composable
private fun Bolum(metin: String) = Text(
    metin, style = MaterialTheme.typography.titleSmall, color = LocalMehazColors.current.accent,
    modifier = Modifier.padding(start = MehazTokens.Space.S.dp, top = MehazTokens.Space.L.dp, bottom = MehazTokens.Space.S.dp),
)

@Composable
private fun Ortada(icerik: @Composable () -> Unit) = Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { icerik() }

@Composable
private fun SimgeDugmesi(@DrawableRes simge: Int, ad: String, onClick: () -> Unit) {
    Box(Modifier.size(MehazTokens.Layout.TOUCH_MIN.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = ad, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(simge), contentDescription = ad, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SilDugmesi(ad: String, onClick: () -> Unit) = SimgeDugmesi(MehazIcons.trash, ad, onClick)

@Composable
private fun Onay(baslik: String, metin: String, dugme: String, onKapat: () -> Unit, onOnay: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKapat, title = { Text(baslik) }, text = { Text(metin, maxLines = 8, overflow = TextOverflow.Ellipsis) },
        confirmButton = { TextButton(onClick = { onKapat(); onOnay() }) { Text(dugme, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}
