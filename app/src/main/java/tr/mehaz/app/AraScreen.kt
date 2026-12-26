package tr.mehaz.app

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDirection
import tr.mehaz.app.core.database.anlam.Parcalayici
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/**
 * Bul'un sonuçları (K59, 1.19.0): Araştır › Bul'da yazma kutusunun üstünde, kendi kaydırmasıyla. Arama kutusu
 * yazma kutusudur; seçenekler + menüsündedir. Sonuç okuyucuda o sayfada açılır; geri ile buraya dönülür.
 */
@Composable
fun BulSonuclari(
    state: AraState,
    modifier: Modifier,
    onOpenBulgu: (kitap: String, sayfaNo: Int, terimler: List<String>) -> Unit,
    onAramaAyari: () -> Unit,
    onModeller: () -> Unit,
) {
    val context = LocalContext.current
    val sonuc = state.sonuc
    val satirlar by remember(sonuc) {
        derivedStateOf {
            when (sonuc) {
                is AramaSonucu.Hazir -> SonucDuzeni.satirlar(sonuc.gruplar, state.bulgular, state.yukleniyor.keys, sonuc.ozet.eksikKitaplar)
                is AramaSonucu.Anlam -> SonucDuzeni.satirlar(sonuc.gruplar, state.bulgular, emptySet())
                else -> emptyList()
            }
        }
    }
    // Sor: okuyucuda boyanacak yer, bulunan parçanın kendisidir.
    val parcalar = remember(sonuc) {
        (sonuc as? AramaSonucu.Anlam)?.sor?.yerler?.associate { (it.bulgu.kitap to it.bulgu.sira) to Parcalayici.boyamaTerimleri(it.metin) }.orEmpty()
    }
    val terimler: (LafizArama.Bulgu) -> List<String> = { b -> (sonuc as? AramaSonucu.Hazir)?.sorgu?.terimler ?: parcalar[b.kitap to b.sira].orEmpty() }
    // Topluca kaydedilenler (3.6.0, K93); yeni aramada unutulur.
    var topluca by remember(sonuc) { mutableStateOf(emptyList<String>()) }
    LazyColumn(
        state = state.liste,
        modifier = modifier,
        contentPadding = PaddingValues(top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.XL.dp),
    ) {
        item(key = "kutu") {
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp)) {
                SonucDurumu(sonuc, sor = state.mod == AraModu.SOR, onYenidenAra = { state.ara(context) }, onTumKelimeler = { state.kip = LafizKipi.TUM; state.ara(context) }, onSuzgeciKaldir = { state.suzgeciKaldir(context) }, onAramaAyari = onAramaAyari, onModeller = onModeller)
                if (sonuc is AramaSonucu.Anlam) SorBasligi(sonuc, state.bekleyen != null, state::bekleyeniGoster)
                TopluKaydet(satirlar, terimler, topluca) { topluca = it }
                Spacer(Modifier.height(MehazTokens.Space.XS.dp))
            }
        }
        items(satirlar, key = { it.anahtar }, contentType = { it::class }) { satir ->
            val h = sonuc as? AramaSonucu.Hazir
            if (h != null && satir is SonucDuzeni.Satir.Eser) LaunchedEffect(h.nesil, satir.eser.kitap.id) { state.ilkler(context, satir.eser.kitap.id) }
            SonucSatiri(
                satir,
                terimler = terimler,
                kip = h?.sorgu?.kip,
                onAc = { b -> onOpenBulgu(b.kitap, b.sayfaNo, terimler(b)) },
                onDevam = { state.devam(context, it) },
                altEk = { b ->
                    (sonuc as? AramaSonucu.Anlam)?.let {
                        KopyaYerler(it, b) { y, metin -> onOpenBulgu(y.kitap, y.sayfaNo, Parcalayici.boyamaTerimleri(metin)) }
                    }
                },
            )
        }
        if (sonuc is AramaSonucu.Anlam) item(key = "son") { SorSonu(sonuc, state.dahaYukleniyor) { state.dahaFazla(context) } }
        if (sonuc is AramaSonucu.Anlam) item(key = "elenen") { ElenenYerler(sonuc, state.dahaYukleniyor) { state.elenenleriGoster(context) } }
    }
}

/** Ekrana gelmiş yerleri tek dokunuşla Defterim'e alır (3.6.0, K93); zaten kayıtlı olanlar sayılmaz. "Geri al" yalnız az önce eklenenleri siler. */
@Composable
private fun TopluKaydet(satirlar: List<SonucDuzeni.Satir>, terimler: (LafizArama.Bulgu) -> List<String>, topluca: List<String>, onTopluca: (List<String>) -> Unit) {
    val context = LocalContext.current
    var isleniyor by remember { mutableStateOf(false) }
    val kayitli = (tr.mehaz.app.kutuphane.Defterim.durum as? tr.mehaz.app.kutuphane.DefterDurumu.Hazir)?.pasajlar ?: return
    val anahtarlar = remember(kayitli) { kayitli.mapTo(HashSet()) { Triple(it.kitapId, it.sayfa, it.alinti) } }
    val yeni = satirlar.filterIsInstance<SonucDuzeni.Satir.Pasaj>().map { s ->
        val (alinti, isaretler) = DefterListesi.pasajAlintisi(s.bulgu.pasaj)
        tr.mehaz.app.core.database.kitap.Defter.YeniPasaj(s.eser.kitap.id, s.bulgu.sayfaNo, alinti, isaretler, terimler(s.bulgu))
    }.filter { Triple(it.kitapId, it.sayfa, it.alinti) !in anahtarlar }
    val bitti: (List<String>, String?) -> Unit = { idler, hata ->
        isleniyor = false
        if (hata == null) onTopluca(idler) else android.widget.Toast.makeText(context, hata, android.widget.Toast.LENGTH_LONG).show()
    }
    if (topluca.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${sayi(topluca.size)} yer kaydedildi", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(enabled = !isleniyor, onClick = { isleniyor = true; tr.mehaz.app.kutuphane.Defterim.pasajlariGeriAl(context, topluca, bitti) }) { Text("Geri al") }
    } else if (yeni.size > 1) TextButton(enabled = !isleniyor, onClick = { isleniyor = true; tr.mehaz.app.kutuphane.Defterim.pasajlariKaydet(context, yeni, bitti) }) {
        Icon(painterResource(MehazIcons.bookmark), contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Text("${sayi(yeni.size)} yeri kaydet")
    }
}

/** Sonuç başlığı: sayı, kısmî uyarı, boş sonuç sebebi, arama sürüyor. */
@Composable
private fun SonucDurumu(sonuc: AramaSonucu, sor: Boolean, onYenidenAra: () -> Unit, onTumKelimeler: () -> Unit, onSuzgeciKaldir: () -> Unit, onAramaAyari: () -> Unit, onModeller: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    when (sonuc) {
        AramaSonucu.Yok, is AramaSonucu.Anlam -> Unit
        is AramaSonucu.Calisiyor -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Text(if (sonuc.sayfa > 0) "Aranıyor… ${sayi(sonuc.sayfa)} sayfa" else "Aranıyor…", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            // Sor modelle çalışır, telefonu ısıtır; Bul ısıtmaz.
            if (sor) PilIsisi(Modifier.padding(start = MehazTokens.Space.M.dp))
        }
        is AramaSonucu.Uyari -> Column {
            Text(sonuc.mesaj, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            if (sonuc.suzgeciKaldir) TextButton(onClick = onSuzgeciKaldir) { Text("Süzgeci kaldır") }
            when (sonuc.ayar) {
                UyariAyari.MODELLER -> TextButton(onClick = onModeller) { Text("Modeller") }
                UyariAyari.ARAMA -> TextButton(onClick = onAramaAyari) { Text("Tarama") }
                null -> Unit
            }
        }
        is AramaSonucu.Hazir -> {
            val o = sonuc.ozet
            val q = "“${sonuc.sorgu.ham.trim()}”"
            if (o.toplamSayfa > 0) {
                Text(
                    "$q için ${o.kitaplar.size} eserde ${sayi(o.toplamSayfa)} sayfa" + if (o.kismi) " (kısmî)" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            val dizin = AramaDizinleyici.durum
            if (o.kismi) {
                val eksikAdlar = o.eksikKitaplar.mapNotNull { id -> sonuc.kitaplar.firstOrNull { it.id == id }?.baslik }
                CardColumn {
                    Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
                        Text(
                            if (o.toplamSayfa == 0) "Dizin hazır değil" else "Kısmî sonuç",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            buildString {
                                append("Eksik: ")
                                append(eksikAdlar.take(4).joinToString(", "))
                                if (eksikAdlar.size > 4) append(" +${eksikAdlar.size - 4}")
                                append(". ")
                                when (dizin) {
                                    is DizinDurumu.Hazirlaniyor -> append("${sayi(dizin.hazirSayfa)} / ${sayi(dizin.toplamSayfa)} sayfa hazır.")
                                    is DizinDurumu.YerYok -> append("Yer yetmiyor.")
                                    is DizinDurumu.Hata -> append(dizin.mesaj).append(' ')
                                    else -> Unit
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        if (dizin is DizinDurumu.Hazir) {
                            TextButton(onClick = onYenidenAra) { Text("Yeniden ara") }
                        }
                    }
                }
            } else if (o.toplamSayfa == 0 && (sonuc.suzgecsizSayfa ?: 0) > 0) {
                // Görev 4.4: sonuç süzgeç yüzünden yok.
                Column {
                    Text(
                        "$q süzgeçte bulunamadı; süzgeçsiz ${sayi(sonuc.suzgecsizSayfa!!)} sayfada var.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                    TextButton(onClick = onSuzgeciKaldir) { Text("Süzgeci kaldır") }
                }
            } else if (o.toplamSayfa == 0) {
                Text(
                    buildString {
                        append("$q ")
                        append(if (sonuc.kapsamBoyutu == 1) "bu kitapta" else "aranan ${sonuc.kapsamBoyutu} kitapta")
                        append(" bulunamadı.")
                        if (sonuc.kapsamBoyutu < sonuc.kitaplar.size) append(" Kapsam dar.")
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
                if (sonuc.sorgu.kip == AramaNormu.Kip.TAM_IFADE && ' ' in sonuc.sorgu.ifade) TextButton(onClick = onTumKelimeler) { Text("Tüm kelimelerle ara") }
            }
        }
    }
}

private fun sayi(n: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("tr")).format(n)

/** Kart satırlarının köşeleri: kartın başı üstten, sonu alttan yuvarlak; aradakiler düz. */
@Composable
private fun KartParcasi(ust: Boolean, alt: Boolean, content: @Composable () -> Unit) {
    val r = MehazTokens.Radius.CARD.dp
    Surface(
        shape = RoundedCornerShape(topStart = if (ust) r else 0.dp, topEnd = if (ust) r else 0.dp, bottomStart = if (alt) r else 0.dp, bottomEnd = if (alt) r else 0.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun SonucSatiri(
    satir: SonucDuzeni.Satir,
    terimler: (LafizArama.Bulgu) -> List<String>,
    /** null: Sor (anlam araması; kelime sayısı gösterilmez, parça bütün görünür). */
    kip: AramaNormu.Kip?,
    onAc: (LafizArama.Bulgu) -> Unit,
    onDevam: (String) -> Unit,
    altEk: @Composable (LafizArama.Bulgu) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalMehazColors.current
    val yatay = MehazTokens.Space.L.dp
    when (satir) {
        is SonucDuzeni.Satir.AnaBaslik -> Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.S.dp),
        ) {
            SectionTitle(satir.grup.baslik, Modifier.weight(1f))
            Text("${sayi(satir.grup.toplam)} sonuç", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        is SonucDuzeni.Satir.KartBasi -> if (!satir.baslikli) KartParcasi(ust = true, alt = false) {
            Spacer(Modifier.height(MehazTokens.Space.XS.dp))
        } else KartParcasi(ust = true, alt = false) {
            Row(
                modifier = Modifier.padding(start = yatay, end = yatay, top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.XS.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(satir.grup.baslik ?: "Kitaplar", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("${sayi(satir.grup.toplam)} sonuç", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        is SonucDuzeni.Satir.Eser -> KartParcasi(ust = false, alt = false) {
            Column(Modifier.padding(start = yatay, end = yatay, top = if (satir.ilk) MehazTokens.Space.S.dp else MehazTokens.Space.L.dp)) {
                if (!satir.ilk) HorizontalDivider(color = extra.border, modifier = Modifier.padding(bottom = MehazTokens.Space.M.dp))
                val k = satir.eser.kitap
                Text(
                    k.baslik,
                    style = MaterialTheme.typography.titleSmall,
                    color = extra.accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        k.muellif,
                        k.cilt,
                        // Dizini bitmemiş kitapta sayı kesin değildir (ARAMA.md 5).
                        (if (satir.kismi) "en az " else "") + "${sayi(satir.eser.sayfa)} ${k.birim ?: "sayfa"}",
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        is SonucDuzeni.Satir.Pasaj -> KartParcasi(ust = false, alt = false) {
            val b = satir.bulgu
            val p = b.pasaj
            val k = satir.eser.kitap
            // Sor: karma kitapta parçanın kendi dili belirler.
            val arapca = if (kip == null) Parcalayici.dil(p.metin) == "ar" else k.dil == "ar"
            // Görev 4.1: pasajı Defterim'e kaydet / kaldır (gösterilen kesit olduğu gibi kaydedilir).
            val context = androidx.compose.ui.platform.LocalContext.current
            val (alinti, isaretler) = DefterListesi.pasajAlintisi(p)
            val kayitli = (tr.mehaz.app.kutuphane.Defterim.durum as? tr.mehaz.app.kutuphane.DefterDurumu.Hazir)
                ?.let { DefterListesi.kayitliPasaj(it.pasajlar, k.id, b.sayfaNo, alinti) }
            var isleniyor by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Kitapta bu sayfayı aç") { onAc(b) }
                    .padding(start = yatay, end = MehazTokens.Space.XS.dp, bottom = MehazTokens.Space.S.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = listOfNotNull(
                        "${k.birim ?: "s."} ${b.sayfaNo}",
                        // K75: kontrol edilmemiş OCR metni etiketini taşır (CLAUDE.md).
                        if (b.ocr == 1) "OCR – kontrol edilmedi" else null,
                        b.bolum?.let { if (it.length > 40) it.take(39) + "…" else it },
                        if (kip == AramaNormu.Kip.TAM_IFADE && p.gecis > 1) "${p.gecis}${if (p.gecis >= tr.mehaz.app.core.database.arama.Pasaj.EN_COK_GECIS) "+" else ""} geçiş" else null,
                    ).joinToString(" · "),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                )
                androidx.compose.material3.IconButton(
                    enabled = !isleniyor,
                    onClick = {
                        isleniyor = true
                        // Kayıt aynı kesitte tekrarlanmaz; iş bitince düğme yeniden etkin olur.
                        val bitti: (String?) -> Unit = { hata ->
                            isleniyor = false
                            if (hata != null) android.widget.Toast.makeText(context, hata, android.widget.Toast.LENGTH_LONG).show()
                        }
                        if (kayitli != null) {
                            tr.mehaz.app.kutuphane.Defterim.sil(context, tr.mehaz.app.kutuphane.Defterim.Silme.PASAJ, kayitli, bitti)
                        } else {
                            tr.mehaz.app.kutuphane.Defterim.pasajKaydet(context, k.id, b.sayfaNo, alinti, isaretler, terimler(b), bitti)
                        }
                    },
                ) {
                    Icon(
                        painterResource(if (kayitli != null) MehazIcons.bookmarkFilled else MehazIcons.bookmark),
                        contentDescription = if (kayitli != null) "Pasajı Defterim'den kaldır" else "Pasajı Defterim'e kaydet",
                        tint = if (kayitli != null) extra.accent else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
              }
                Text(
                    modifier = Modifier.padding(end = yatay - MehazTokens.Space.XS.dp),
                    text = buildAnnotatedString {
                        if (p.basKesik) append("… ")
                        val bas = length
                        append(p.metin)
                        if (p.sonKesik) append(" …")
                        p.vurgular.forEach { v ->
                            addStyle(SpanStyle(background = extra.accent.copy(alpha = 0.30f)), bas + v.first, bas + v.last + 1)
                        }
                    },
                    style = (if (arapca) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium)
                        .copy(textDirection = if (arapca) TextDirection.Rtl else TextDirection.Content),
                    maxLines = if (kip == null) 8 else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                altEk(b)
            }
        }
        is SonucDuzeni.Satir.Devami -> KartParcasi(ust = false, alt = false) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .clickable(role = Role.Button, enabled = !satir.yukleniyor) { onDevam(satir.eser.kitap.id) }
                    .padding(horizontal = yatay),
            ) {
                Text(
                    "Devamı (${sayi(satir.kalan)})",
                    style = MaterialTheme.typography.labelLarge,
                    color = extra.accent,
                    modifier = Modifier.weight(1f),
                )
                if (satir.yukleniyor) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        }
        is SonucDuzeni.Satir.KartSonu -> Column {
            KartParcasi(ust = false, alt = true) { Spacer(Modifier.height(MehazTokens.Space.S.dp)) }
            Spacer(Modifier.height(MehazTokens.Layout.CARD_GAP.dp))
        }
    }
}

