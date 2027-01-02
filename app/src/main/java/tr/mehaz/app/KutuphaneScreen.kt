package tr.mehaz.app

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.database.kitap.SamileListesi
import tr.mehaz.app.core.designsystem.MehazCover
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import java.text.NumberFormat
import java.util.Locale

/** Kütüphane sekmesinin durumu (sekme değişince korunur). */
@Stable
class KutuphaneState {
    /** "Tümünü gör" ile açılan raf (ana dal kimliği veya [KutuphaneListesi.DALSIZ_ID]); null ise raflar. */
    var dal by mutableStateOf<String?>(null)
    /** Ciltleri açık olan eser ([Eser.anahtar]). */
    var eser by mutableStateOf<String?>(null)
    var kaldirilanAcik by mutableStateOf(false)
    /** Kütüphane › Arşiv sayfası açık mı (Görev 4.5). */
    var arsivAcik by mutableStateOf(false)
    /** Süren ya da eklenemeyen kitabın ayrıntısı açık mı (3.3.1, K86). */
    var ekleAcik by mutableStateOf(false)
    /** + menüsü açık mı: arkadaki sayfa kararır ([MehazApp]). */
    var ekleMenusu by mutableStateOf(false)
    /** Kütüphane › + › Şamile sayfası (3.8.0, K95). */
    var samileAcik by mutableStateOf(false)
    val samile = SamileState()
    /** Kütüphane › + › Kitaplarım sayfası (4.3.0, K106). */
    var depoAcik by mutableStateOf(false)
    val depo = DepoState()
    var araAcik by mutableStateOf(false)
    var sorgu by mutableStateOf("")
    var sira by mutableStateOf(KutuphaneSirasi.EKLENME)
    var dallar by mutableStateOf(setOf<String>())

    /** Bilgisi düzenlenen kitabın kimliği; null ise düzenleme kapalı. */
    var duzenle by mutableStateOf<String?>(null)

    /** Raflara dön: paylaşılan dosya ve bildirim Kütüphane'yi buradan açar. */
    fun koke() {
        dal = null
        eser = null
        kaldirilanAcik = false
        arsivAcik = false
        ekleAcik = false
        samileAcik = false
        depoAcik = false
        duzenle = null
    }

    /** Son hesaplanan görünüm; sekme değişince kalır, yenisi hazır olunca değişir. */
    internal var gorunum by mutableStateOf<KutuphaneGorunumu?>(null)

    companion object {
        /** Ekran dönünce ve süreç yeniden başlayınca açık sayfa, arama ve süzgeç yerinde kalır (4.3.0). */
        val SAVER: Saver<KutuphaneState, Any> = listSaver(
            save = { s ->
                listOf(
                    s.dal, s.eser, s.kaldirilanAcik, s.arsivAcik, s.ekleAcik, s.samileAcik, s.araAcik, s.sorgu, s.sira.name, ArrayList(s.dallar), s.duzenle,
                    s.samile.sorgu, s.samile.dal, s.samile.sira.name, s.samile.kitap,
                    s.depoAcik, s.depo.araAcik, s.depo.sorgu, s.depo.dil, s.depo.klasor,
                )
            },
            restore = { l ->
                KutuphaneState().apply {
                    dal = l[0] as String?; eser = l[1] as String?; kaldirilanAcik = l[2] as Boolean; arsivAcik = l[3] as Boolean; ekleAcik = l[4] as Boolean
                    samileAcik = l[5] as Boolean; araAcik = l[6] as Boolean; sorgu = l[7] as String; sira = KutuphaneSirasi.valueOf(l[8] as String)
                    dallar = (l[9] as List<*>).filterIsInstance<String>().toSet(); duzenle = l[10] as String?
                    samile.sorgu = l[11] as String; samile.dal = l[12] as Int?; samile.sira = SamileListesi.Sira.valueOf(l[13] as String); samile.kitap = l[14] as Int?
                    depoAcik = l[15] as Boolean; depo.araAcik = l[16] as Boolean; depo.sorgu = l[17] as String; depo.dil = l[18] as String?; depo.klasor = l[19] as String?
                }
            },
        )
    }
}

private val TR = Locale.forLanguageTag("tr")
internal fun sayiYaz(n: Number): String = NumberFormat.getIntegerInstance(TR).format(n)

/** "s. 213" veya birimli kitapta "yazı 213". */
internal fun konumYazisi(k: KitapKaydi, no: Int): String = if (k.birim != null) "${k.birim} $no" else "s. $no"

/** "5.285 sayfa" veya "1.551 yazı". */
internal fun boyutYazisi(k: KitapKaydi): String = "${sayiYaz(k.sayfaSayisi)} ${k.birim ?: "sayfa"}"

@Composable
fun KutuphaneScreen(
    padding: PaddingValues,
    state: KutuphaneState,
    liste: KitapListesi,
    onOpenFilter: () -> Unit,
    /** Uzun basış: kitap bilgileri paneli. */
    onOpenKitap: (String) -> Unit,
    /** Dokunuş: okuyucu (kaldığı yerden; hiç açılmadıysa kitap kapağıyla). */
    onOku: (String) -> Unit,
    /** Ayarlar'da kitap deposu. */
    onDepoBagla: () -> Unit,
) {
    KitapSilmePenceresi()
    val ekleme = rememberKitapEkleme()
    if (state.samileAcik && !state.ekleAcik) {
        SamileSayfasi(padding, state.samile, ekleme, onAyrinti = { state.ekleAcik = true }) { state.samileAcik = false }
        return
    }
    if (state.depoAcik && !state.ekleAcik) {
        DepoSayfasi(padding, state.depo, ekleme, onAyrinti = { state.ekleAcik = true }, onBagla = onDepoBagla) { state.depoAcik = false }
        return
    }
    val app = LocalContext.current.applicationContext
    val kaldirilan by produceState(emptyList<Orijinal>(), liste) {
        value = withContext(Dispatchers.IO) { runCatching { orijinalleriOku(app).filter { !it.kitapVar }.sortedBy { it.baslik } }.getOrDefault(emptyList()) }
    }
    LaunchedEffect(liste, state.sorgu, state.dallar, state.sira) {
        if (liste is KitapListesi.Hazir) state.gorunum = withContext(Dispatchers.Default) { KutuphaneGorunumu.hazirla(liste.kitaplar, state.sorgu, state.dallar, state.sira) }
    }
    if (liste is KitapListesi.Hazir && !state.ekleAcik && state.arsivAcik) return ArsivSayfasi(padding, liste.arsiv, onBack = { state.arsivAcik = false }, onOku = onOku)
    if (liste is KitapListesi.Hazir && !state.ekleAcik && state.kaldirilanAcik) return KaldirilanlarSayfasi(padding, kaldirilan) { state.kaldirilanAcik = false }
    val altSayfa = liste is KitapListesi.Hazir && liste.kitaplar.isNotEmpty() && !state.ekleAcik && liste.kitaplar.none { it.id == state.duzenle }
    val eserId = state.eser
    if (eserId != null && altSayfa) {
        val eser = remember(liste, eserId) { KutuphaneListesi.eserler((liste as KitapListesi.Hazir).kitaplar.filter { KutuphaneListesi.eserAnahtari(it) == eserId }).firstOrNull() }
        LaunchedEffect(eser == null) { if (eser == null) state.eser = null }
        if (eser != null) EserSayfasi(padding, eser, onBack = { state.eser = null }, onOku, onOpenKitap)
        return
    }
    val rafId = state.dal
    if (rafId != null && altSayfa) {
        RafSayfasi(padding, rafId, state.gorunum, onBack = { state.dal = null }, onOku, onOpenKitap) { state.eser = it }
        return
    }
    ScreenColumn(padding) {
        if (state.ekleAcik) {
            KitapEkleSayfasi(ekleme, onBack = { state.ekleAcik = false }, onOku = onOku)
            return@ScreenColumn
        }
        val hepsi = when (liste) {
            KitapListesi.Yukleniyor -> {
                ScreenTitle("Kütüphane")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.width(24.dp).height(24.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                    Text("Kitaplar okunuyor…", style = MaterialTheme.typography.bodyLarge)
                }
                return@ScreenColumn
            }
            is KitapListesi.Hata -> {
                ScreenTitle("Kütüphane")
                Text(liste.mesaj, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                return@ScreenColumn
            }
            is KitapListesi.Hazir -> liste.kitaplar
        }
        val arsiv = (liste as KitapListesi.Hazir).arsiv
        if (hepsi.isEmpty()) {
            ScreenTitle("Kütüphane")
            EklemeSatiri(ekleme) { state.ekleAcik = true }
            ArsivBildirimi()
            BosKutuphane(ekleme, state)
            ArsivSatiri(arsiv.size, kaldirilan.size, state)
            return@ScreenColumn
        }

        val duzenlenen = state.duzenle?.let { id -> hepsi.firstOrNull { it.id == id } }
        if (duzenlenen != null) {
            // Kayıt gecikip bu arada başka kitabın düzenlemesi açıldıysa o kapanmaz.
            KitapDuzenleme(duzenlenen, onBitti = { if (state.duzenle == duzenlenen.id) state.duzenle = null })
            return@ScreenColumn
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("Kütüphane")
            Spacer(Modifier.weight(1f))
            BaslikDugmesi(MehazIcons.search, "Kütüphanede ara", secili = state.araAcik) {
                state.araAcik = !state.araAcik
                if (!state.araAcik) state.sorgu = ""
            }
            BaslikDugmesi(MehazIcons.filter, "Filtre", secili = state.dallar.isNotEmpty() || state.sira != KutuphaneSirasi.EKLENME, onClick = onOpenFilter)
            EkleDugmesi(ekleme, state)
        }
        EklemeSatiri(ekleme) { state.ekleAcik = true }
        ArsivBildirimi()
        if (state.araAcik) {
            MehazSearchField(
                value = state.sorgu,
                onValueChange = { state.sorgu = it },
                placeholder = "Eser veya müellif",
                onSearch = {},
                onClear = { state.sorgu = "" },
                height = 48.dp,
            )
        }
        val ozet = listOfNotNull(
            state.dallar.takeIf { it.isNotEmpty() }?.let { KapsamSecimi.ozet(it) },
            state.sira.takeIf { it != KutuphaneSirasi.EKLENME }?.label,
        )
        if (ozet.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ozet.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    state.dallar = emptySet()
                    state.sira = KutuphaneSirasi.EKLENME
                }) { Text("Temizle") }
            }
        }

        val g = state.gorunum ?: return@ScreenColumn
        g.devam?.let { DevamKarti(it, onOku) }
        val raflar = g.raflar
        if (raflar.isEmpty()) {
            Text(
                "Bulunamadı",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        raflar.forEach { raf ->
            RafGorunumu(raf, onSeeAll = { state.dal = raf.id }, onOku = onOku, onOpenKitap = onOpenKitap, onEser = { state.eser = it })
        }
        ArsivSatiri(arsiv.size, kaldirilan.size, state)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${sayiYaz(g.eserSayisi)} kitap · ${sayiYaz(g.sayfaSayisi)} sayfa",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Yeşil yuvarlak + (3.3.1, K86): menü yerinde açılır, açıkken × olur. */
@Composable
private fun EkleDugmesi(ekleme: KitapEkleme, state: KutuphaneState) {
    val acik = state.ekleMenusu
    DisposableEffect(Unit) { onDispose { state.ekleMenusu = false } }
    Box {
        Box(Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = "Kitap ekle") { state.ekleMenusu = !acik }, contentAlignment = Alignment.Center) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(if (acik) MehazIcons.close else MehazIcons.plus), contentDescription = "Kitap ekle", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                }
            }
        }
        EkleMenusu(acik, { state.ekleMenusu = false }, ekleme, state)
    }
}

@Composable
private fun EkleMenusu(acik: Boolean, onKapat: () -> Unit, ekleme: KitapEkleme, state: KutuphaneState) {
    DropdownMenu(
        expanded = acik, onDismissRequest = onKapat, shape = RoundedCornerShape(24.dp), containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp, shadowElevation = 8.dp, offset = DpOffset(0.dp, 4.dp),
    ) {
        for ((icon, ad, is_) in listOf(
            Triple(MehazIcons.dosya, "Dosya", ekleme.dosya),
            Triple(MehazIcons.library, "Klasör", ekleme.klasor),
            Triple(MehazIcons.fotograf, "Fotoğraf", ekleme.fotograf),
            Triple(MehazIcons.kamera, "Kamera", ekleme.kamera),
            Triple(MehazIcons.indir, "Kitaplarım", { state.depoAcik = true }),
            Triple(MehazIcons.indir, "Şamile", { state.samileAcik = true }),
        )) DropdownMenuItem(
            text = { Text(ad, style = MaterialTheme.typography.bodyLarge) },
            leadingIcon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp)) },
            contentPadding = PaddingValues(horizontal = MehazTokens.Space.XL.dp),
            modifier = Modifier.width(200.dp).heightIn(min = 54.dp),
            onClick = { onKapat(); is_() },
        )
    }
}

/** Rafta olmayan kitaplar: arşivdekiler ve kaldırılıp dosyası duranlar. */
@Composable
private fun ArsivSatiri(arsiv: Int, kaldirilan: Int, state: KutuphaneState) {
    val l = listOfNotNull<@Composable () -> Unit>(
        if (arsiv > 0) ({ AyarSatiri(MehazIcons.library, "Arşiv", deger = sayiYaz(arsiv), onClick = { state.arsivAcik = true }, ileri = true) }) else null,
        if (kaldirilan > 0) ({ AyarSatiri(MehazIcons.refresh, "Kaldırılanlar", deger = sayiYaz(kaldirilan), onClick = { state.kaldirilanAcik = true }, ileri = true) }) else null,
    )
    if (l.isNotEmpty()) AyarGrubu(*l.toTypedArray())
}

/** "«X» arşive kaldırıldı · Geri al" (Görev 4.5); kapatılınca veya geri alınınca kaybolur. */
@Composable
private fun ArsivBildirimi() {
    val (id, baslik) = Kitaplar.arsivBildirimi ?: return
    val baglam = LocalContext.current
    CardColumn {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.XS.dp),
        ) {
            Text("“$baslik” arşive kaldırıldı.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { Kitaplar.arsivle(baglam, id, arsivde = false) }) { Text("Geri al") }
            TextButton(onClick = { Kitaplar.arsivBildirimi = null }) { Text("Tamam") }
        }
    }
}

/** Kütüphane › Arşiv (Görev 4.5): arşivdeki kitaplar; dokununca okunur, "Geri al" rafa döndürür. */
@Composable
internal fun ArsivSayfasi(padding: PaddingValues, arsiv: List<KitapKaydi>, onBack: () -> Unit, onOku: (String) -> Unit) {
    val baglam = LocalContext.current
    ScreenList(padding) {
        item("baslik") { SubpageHeader("Arşiv", onBack = onBack) }
        if (arsiv.isEmpty()) item("bos") { Text("Arşiv boş", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        ayarGrubu(arsiv, { it.id }) { k ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Oku", onClick = { onOku(k.id) })
                    .padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.XS.dp, top = MehazTokens.Space.S.dp, bottom = MehazTokens.Space.S.dp),
            ) {
                KitapKapagi(k, showText = false, modifier = Modifier.width(40.dp))
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                Column(Modifier.weight(1f)) {
                    Text(k.baslik, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(k.muellif, k.cilt).joinToString(" · ").ifEmpty { KutuphaneListesi.dalAdi(k) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = { Kitaplar.arsivle(baglam, k.id, arsivde = false) }) { Text("Geri al") }
            }
        }
    }
}

/** Boş Kütüphane: ortada tek düğme (3.3.1, K86). */
@Composable
private fun BosKutuphane(ekleme: KitapEkleme, state: KutuphaneState) {
    var acik by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = (LocalConfiguration.current.screenHeightDp * 0.2f).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.L.dp),
    ) {
        Icon(painterResource(MehazIcons.library), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(56.dp))
        Text("Henüz kitap yok", style = MaterialTheme.typography.titleMedium)
        Box {
            Button(onClick = { acik = true }) { Text("Kitap ekle") }
            EkleMenusu(acik, { acik = false }, ekleme, state)
        }
    }
}

/** 360dp'de üç eşit kapak; büyük yazıda iki. */
@Composable
private fun kapakSutunu(): Int = if (LocalDensity.current.fontScale >= 1.3f) 2 else 3

@Composable
fun KitapKapagi(k: KitapKaydi, modifier: Modifier = Modifier, showText: Boolean = true) {
    MehazCover(
        title = k.baslik,
        author = k.muellif ?: "",
        volume = k.cilt,
        categoryColor = KutuphaneListesi.kapakRengi(k),
        arabicTitle = KutuphaneListesi.arapcaMi(k.baslik),
        showText = showText,
        modifier = modifier,
    )
}

@Composable
private fun DevamKarti(k: KitapKaydi, onOku: (String) -> Unit) {
    val no = k.konum ?: return
    CardColumn {
        Text(
            "Kaldığın yerden devam et",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = { onOku(k.id) })
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KitapKapagi(k, showText = false, modifier = Modifier.width(56.dp))
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(k.baslik, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                k.muellif?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    listOfNotNull(k.cilt, "${konumYazisi(k, no)} / ${sayiYaz(k.sonSayfa)}").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                )
                k.yuzde?.let { y ->
                    Spacer(Modifier.height(MehazTokens.Space.XS.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DuzCubuk(y / 100f, Modifier.weight(1f))
                        Spacer(Modifier.width(MehazTokens.Space.S.dp))
                        Text("%$y", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun RafGorunumu(raf: Raf, onSeeAll: () -> Unit, onOku: (String) -> Unit, onOpenKitap: (String) -> Unit, onEser: (String) -> Unit) {
    val eserler = remember(raf) { KutuphaneListesi.eserler(raf.kitaplar) }
    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(raf.baslik, Modifier.weight(1f))
            TextButton(onClick = onSeeAll) { Text("Tümünü gör") }
        }
        val columns = kapakSutunu()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = MehazTokens.Layout.CARD_GAP.dp
            val w = (maxWidth - gap * (columns - 1)) / columns
            LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                items(eserler, key = { it.anahtar }) { e -> KapakOgesi(e, w, onOku, onOpenKitap, onEser) }
            }
        }
    }
}

@Composable
private fun RafSayfasi(padding: PaddingValues, rafId: String, g: KutuphaneGorunumu?, onBack: () -> Unit, onOku: (String) -> Unit, onOpenKitap: (String) -> Unit, onEser: (String) -> Unit) {
    val columns = kapakSutunu()
    val satirlar = remember(g, rafId, columns) { g?.let { KutuphaneListesi.eserler(it.raflar.firstOrNull { r -> r.id == rafId }?.kitaplar.orEmpty()).chunked(columns) } }
    val baslik = if (rafId == KutuphaneListesi.DALSIZ_ID) KutuphaneListesi.DALSIZ else IlimDallari.all.firstOrNull { it.id == rafId }?.title ?: ""
    ScreenList(padding) {
        item("baslik") { SubpageHeader(baslik, onBack) }
        if (satirlar?.isEmpty() == true) item("bos") { Text("Raf boş", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(satirlar.orEmpty(), key = { it.first().anahtar }) { satir ->
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = MehazTokens.Layout.CARD_GAP.dp
                val w = (maxWidth - gap * (columns - 1)) / columns
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) { satir.forEach { KapakOgesi(it, w, onOku, onOpenKitap, onEser) } }
            }
        }
    }
}

/** Çok ciltli eser (K97): ciltler sırayla; eser bütün ciltleriyle kaldırılır. */
@Composable
private fun EserSayfasi(padding: PaddingValues, eser: Eser, onBack: () -> Unit, onOku: (String) -> Unit, onOpenKitap: (String) -> Unit) {
    val context = LocalContext.current
    ScreenList(padding) {
        item("baslik") { SubpageHeader(eser.ilk.baslik, onBack) }
        eser.ilk.muellif?.let { m -> item("muellif") { Text(m, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        ayarGrubu(eser.ciltler, { it.id }) { k ->
            AyarSatiri(
                null, k.cilt ?: k.baslik, alt = listOfNotNull(boyutYazisi(k), k.konum?.let { konumYazisi(k, it) }).joinToString(" · "),
                onClick = { onOku(k.id) }, sag = { MehazIconButton(MehazIcons.info, "Kitap bilgileri") { onOpenKitap(k.id) } },
            )
        }
        item("kaldir") {
            TextButton(onClick = { tr.mehaz.app.kutuphane.KitapSilmeIsi.sor(context, eser.ciltler.map { it.id }) }, modifier = Modifier.fillMaxWidth()) {
                Text("Kaldır", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Kapak + altında ilerleme (okunduysa). Dokunuş kitabı açar, uzun basış bilgileri (REHBER "Kütüphane"). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KapakOgesi(e: Eser, width: Dp, onOku: (String) -> Unit, onOpenKitap: (String) -> Unit, onEser: (String) -> Unit) {
    val k = if (e.tek) e.ilk else e.ilk.copy(cilt = "${e.ciltler.size} cilt", sayfaSayisi = e.ciltler.sumOf { it.sayfaSayisi }, konum = null, konumSirasi = null)
    Column(
        modifier = Modifier
            .width(width)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Oku",
                onLongClickLabel = "Kitap bilgileri",
                onLongClick = { if (e.tek) onOpenKitap(k.id) else onEser(e.anahtar) },
                onClick = { if (e.tek) onOku(k.id) else onEser(e.anahtar) },
            ),
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp),
    ) {
        KitapKapagi(k, Modifier.fillMaxWidth())
        val y = k.yuzde
        if (y != null) {
            DuzCubuk(y / 100f)
        }
        Text(
            if (y != null) "%$y · ${boyutYazisi(k)}" else boyutYazisi(k),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
