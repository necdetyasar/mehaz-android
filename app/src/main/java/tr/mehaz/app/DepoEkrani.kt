package tr.mehaz.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.DepoKitabi
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.KitapDeposu
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.kutuphane.OzgunDosya
import tr.mehaz.app.kutuphane.Sistem.mb
import tr.mehaz.app.yz.Anahtarlik

/** Kitaplarım sayfasının durumu; başka sayfaya gidip dönünce korunur. */
@Stable
class DepoState {
    var araAcik by mutableStateOf(false)
    var sorgu by mutableStateOf("")
    /** Dil süzgeci (`AramaSuzgeci.DILLER`); null hepsi. */
    var dil by mutableStateOf<String?>(null)
    /** Açık ana klasör. */
    var klasor by mutableStateOf<String?>(null)
    internal val yer = LazyListState()

    fun aramayiKapat() { araAcik = false; sorgu = "" }

    /** Geri: önce arama, sonra klasör kapanır; kapanacak bir şey yoksa false. */
    fun geri(): Boolean = when {
        araAcik -> { aramayiKapat(); true }
        klasor != null -> { klasor = null; true }
        else -> false
    }
}

/** Kütüphane › + › Kitaplarım (4.3.0, K106): kendi kitap deposu, klasör klasör; yeni klasör kendiliğinden görünür. */
@Composable
internal fun DepoSayfasi(padding: PaddingValues, state: DepoState, ekleme: KitapEkleme, onAyrinti: () -> Unit, onBagla: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val bagli = remember(KitapDeposu.surum) { KitapDeposu.bagli(app) }
    LaunchedEffect(bagli) { if (bagli) KitapDeposu.ac(app) }
    val liste = KitapDeposu.liste
    val eklenenler by produceState(emptySet<String>(), liste, Kitaplar.liste as? KitapListesi.Hazir) {
        value = withContext(Dispatchers.IO) { runCatching { KitapDeposu.eklenenler(app) }.getOrDefault(emptySet()) }
    }
    val saklanan by produceState(emptySet<String>(), eklenenler) {
        value = withContext(Dispatchers.IO) { runCatching { OzgunDosya.hepsi(app).mapNotNullTo(HashSet()) { it.depo } }.getOrDefault(emptySet()) }
    }
    val sirada = IceAktarma.kuyruk.mapNotNull { it.depo }.toSet()
    val suren = IceAktarma.depoYolu.takeIf { IceAktarma.calisiyor || IceAktarma.duraklatildi }
    fun hal(yol: String) = when (yol) {
        suren -> IndirmeHali.SURUYOR
        in sirada -> IndirmeHali.SIRADA
        in eklenenler -> IndirmeHali.EKLI
        in saklanan -> IndirmeHali.KALDIRILMIS
        else -> IndirmeHali.YOK
    }
    fun al(l: List<DepoKitabi>) = IceAktarma.depoEkle(context, l)
    var toplu by remember { mutableStateOf<List<DepoKitabi>?>(null) }
    val klasor = state.klasor.takeIf { state.sorgu.isBlank() }
    val kitaplar = remember(liste, state.dil, state.sorgu, klasor) {
        liste?.kitaplar.orEmpty().filter { k -> (state.dil == null || k.dil == state.dil) && (klasor == null || k.klasor == klasor) && (state.sorgu.isBlank() || k.uyar(state.sorgu)) }
    }
    LaunchedEffect(klasor, state.dil, state.sorgu) { state.yer.scrollToItem(0) }
    ScreenList(padding, state.yer) {
        item("baslik") {
            SubpageHeader(klasor ?: "Kitaplarım", { if (!state.geri()) onBack() }) {
                if (liste != null) BaslikDugmesi(MehazIcons.search, "Ara", secili = state.araAcik) { if (state.araAcik) state.aramayiKapat() else state.araAcik = true }
            }
        }
        item("ekleme") { EklemeSatiri(ekleme, onAyrinti) }
        if (!bagli) {
            item("bagla") { Button(onClick = onBagla, modifier = Modifier.fillMaxWidth()) { Text("Depoyu bağla") } }
            return@ScreenList
        }
        if (state.araAcik) item("ara") {
            MehazSearchField(state.sorgu, { state.sorgu = it }, "Kitap veya müellif", onSearch = {}, onClear = { state.sorgu = "" }, height = 52.dp)
        }
        KitapDeposu.hata?.let { h ->
            item("hata") { AyarGrubu({ AyarSatiri(null, h, altRenk = null, sag = { TextButton(onClick = { KitapDeposu.yenile(app) }) { Text("Yenile") } }) }) }
        }
        if (liste == null) {
            if (KitapDeposu.suruyor) item("bekle") { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
            return@ScreenList
        }
        item("dil") { HapSekmeler(listOf<Pair<String?, String>>(null to "Tümü") + AramaSuzgeci.DILLER, state.dil) { state.dil = it } }
        if (klasor == null && state.sorgu.isBlank()) {
            val sayilar = kitaplar.groupingBy { it.klasor }.eachCount()
            val klasorler = liste.klasorler.filter { state.dil == null || it in sayilar }
            if (klasorler.isEmpty() && kitaplar.isEmpty()) item("yok") { Bulunamadi() }
            ayarGrubu(klasorler, { "k$it" }) { ad -> AyarSatiri(null, ad, deger = sayilar[ad]?.let { sayiYaz(it) }, onClick = { state.klasor = ad }, ileri = true) }
            // Klasöre konmamış dosyalar.
            val acikta = kitaplar.filter { it.klasor.isEmpty() }
            if (acikta.isNotEmpty()) ayarGrubu(acikta, { it.yol }) { DepoSatiri(it, hal(it.yol)) { al(listOf(it)) } }
            return@ScreenList
        }
        if (kitaplar.isEmpty()) { item("yok") { Bulunamadi() }; return@ScreenList }
        item("sayi") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${sayiYaz(kitaplar.size)} kitap", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (kitaplar.size > 1) TextButton(onClick = { toplu = kitaplar.filter { hal(it.yol) == IndirmeHali.YOK || hal(it.yol) == IndirmeHali.KALDIRILMIS } }) { Text("Hepsini indir") }
            }
        }
        val bolumler = kitaplar.groupBy { if (klasor != null) it.altKlasor else it.klasor.ifEmpty { null } }.toSortedMap(compareBy(nullsFirst(java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr")))) { it })
        for ((ad, l) in bolumler) {
            if (ad != null) item("b$ad") { SectionTitle(ad) }
            ayarGrubu(l.sortedBy { it.ad }, { it.yol }) { DepoSatiri(it, hal(it.yol)) { al(listOf(it)) } }
        }
    }
    toplu?.let { t ->
        AlertDialog(
            onDismissRequest = { toplu = null },
            title = { Text(if (t.isEmpty()) "Hepsi zaten var" else "${sayiYaz(t.size)} kitap indirilsin mi?") },
            text = if (t.isEmpty()) null else ({ Text("${mb(t.sumOf { it.boyut })} · sırayla iner, istediğinde durur") }),
            confirmButton = { TextButton(onClick = { toplu = null; if (t.isNotEmpty()) al(t) }) { Text(if (t.isEmpty()) "Tamam" else "İndir") } },
            dismissButton = if (t.isEmpty()) null else ({ TextButton(onClick = { toplu = null }) { Text("Vazgeç") } }),
        )
    }
}

@Composable
private fun Bulunamadi() = Text("Bulunamadı", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun DepoSatiri(k: DepoKitabi, hal: IndirmeHali, onAl: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(end = MehazTokens.Space.XS.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(start = MehazTokens.Space.XL.dp, top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.M.dp)) {
            Text(k.ad, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(k.muellif, k.uzanti.uppercase(java.util.Locale.ROOT).takeIf { k.uzanti != "jsonl" }, mb(k.boyut).takeIf { k.boyut > 0 }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        IndirmeDugmesi(hal, onAl) { IceAktarma.kuyruk.firstOrNull { it.depo == k.yol }?.let { IceAktarma.kuyruktanCikar(it.no) } }
    }
}

/** Ayarlar › Kitap deposu: salt okunur anahtar. Bağlanınca deponun adı ve kitap sayısı görünür. */
@Composable
internal fun KitapDeposuSayfasi() {
    val context = LocalContext.current
    val app = context.applicationContext
    val adres = LocalUriHandler.current
    val bagli = remember(KitapDeposu.surum) { KitapDeposu.bagli(app) }
    LaunchedEffect(bagli) { if (bagli) KitapDeposu.ac(app) }
    var anahtar by remember { mutableStateOf(false) }
    val bekliyor = KitapDeposu.suruyor
    if (bagli) AyarGrubu(
        { AyarSatiri(null, "Depo", alt = remember(KitapDeposu.surum) { KitapDeposu.ad(app) }) },
        {
            val h = KitapDeposu.hata
            AyarSatiri(
                null, "Kitaplar", alt = if (bekliyor) "Okunuyor…" else h ?: KitapDeposu.liste?.let { sayiYaz(it.kitaplar.size) },
                altRenk = if (h != null && !bekliyor) MaterialTheme.colorScheme.error else null,
                sag = { MehazIconButton(MehazIcons.refresh, "Yenile") { if (!bekliyor) KitapDeposu.yenile(app) } },
            )
        },
        { AyarSatiri(null, "Anahtar", alt = "Kayıtlı", onClick = { anahtar = true }) },
    ) else AyarGrubu(
        {
            AyarSatiri(
                null, "Anahtar", alt = if (bekliyor) "Bağlanıyor…" else KitapDeposu.hata ?: "Yok",
                altRenk = if (KitapDeposu.hata != null && !bekliyor) MaterialTheme.colorScheme.error else null, onClick = if (bekliyor) null else ({ anahtar = true }),
            )
        },
        { AyarSatiri(null, "Anahtar oluştur", alt = "huggingface.co", onClick = { runCatching { adres.openUri(KitapDeposu.ANAHTAR_SAYFASI) } }, ileri = true) },
    )
    Not("Anahtar yalnız okur; depona hiçbir şey yazılmaz", modifier = Modifier)
    if (anahtar) YaziPenceresi(
        "Depo anahtarı", "", "hf_…", gizli = true, not = null,
        sil = if (bagli) ({ KitapDeposu.ayril(app); anahtar = false }) else null, onKapat = { anahtar = false },
    ) { y ->
        val a = Anahtarlik.duzelt(y) ?: return@YaziPenceresi "Anahtar eksik"
        anahtar = false
        KitapDeposu.bagla(app, a)
        null
    }
}
