package tr.mehaz.app

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.database.kitap.SamileKitabi
import tr.mehaz.app.core.database.kitap.SamileListesi
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.kutuphane.SamileKatalogu

/** Şamile sayfasının durumu; kitaba girip çıkınca arama ve yer korunur. */
@Stable
class SamileState {
    var sorgu by mutableStateOf("")
    var dal by mutableStateOf<Int?>(null)
    var sira by mutableStateOf(SamileListesi.Sira.ILGI)
    /** Bilgisi açık kitap. */
    var kitap by mutableStateOf<Int?>(null)
    val yer = LazyListState()
    /** Son gösterilen arama; değişince liste başa döner. */
    internal var gosterilen: Any? = null
}

/** Kitabın alt satırı: "إبراهيم الحلبي · ö. 956 h. · 4 cilt". */
internal fun samileAlti(k: SamileKitabi): String = listOfNotNull(
    k.muellif,
    k.vefat.takeIf { it > 0 }?.let { "ö. $it h." },
    if (k.cilt > 1) "${sayiYaz(k.cilt)} cilt" else k.sayfa.takeIf { it > 0 }?.let { "${sayiYaz(it)} s." },
).joinToString(" · ")

/** Kütüphane › + › Şamile (3.8.0, K95): arşivdeki kitapları arama, süzme ve tarayıcıyla indirme. */
@Composable
internal fun SamileSayfasi(padding: PaddingValues, state: SamileState, ekleme: KitapEkleme, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val liste by produceState<SamileListesi?>(null) { value = withContext(Dispatchers.IO) { SamileKatalogu.liste(app) } }
    // Kitap eklenince (Kütüphane listesi yenilenince) işaretler de yenilenir.
    val eklenenler by produceState(emptySet<Int>(), (Kitaplar.liste as? KitapListesi.Hazir)) {
        value = withContext(Dispatchers.IO) { runCatching { SamileKatalogu.eklenenler(app) }.getOrDefault(emptySet()) }
    }
    val l = liste
    val secili = l?.let { state.kitap?.let(it::bul) }
    if (secili != null) {
        SamileKitapSayfasi(padding, secili, secili.no in eklenenler, ekleme, onMuellif = {
            state.sorgu = it
            state.dal = null
            state.kitap = null
        }) { state.kitap = null }
        return
    }
    val arama = Triple(state.sorgu, state.dal, state.sira)
    val sonuc by produceState<List<SamileKitabi>?>(null, l, arama) {
        if (l == null) return@produceState
        // Yazarken her harfte değil, kısa bir duraksamada aranır.
        if (value != null && state.sorgu.isNotBlank()) delay(120)
        value = withContext(Dispatchers.Default) { l.ara(arama.first, arama.second, arama.third) { !isActive } }
    }
    LaunchedEffect(sonuc) {
        if (sonuc == null || state.gosterilen == arama) return@LaunchedEffect
        if (state.gosterilen != null) state.yer.scrollToItem(0)
        state.gosterilen = arama
    }
    ScreenList(padding, state.yer) {
        item("baslik") { SubpageHeader("Şamile", onBack) }
        item("ara") {
            MehazSearchField(
                value = state.sorgu, onValueChange = { state.sorgu = it }, placeholder = "Kitap veya müellif",
                onSearch = {}, onClear = { state.sorgu = "" }, height = 52.dp,
            )
        }
        item("suz") {
            Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                SecimHapi(
                    MehazIcons.filter, state.dal?.let { SamileListesi.DALLAR.getValue(it).ad } ?: "Bütün dallar",
                    listOf(Secenek<Int?>(null, "Bütün dallar")) + SamileListesi.DALLAR.map { (no, d) -> Secenek<Int?>(no, d.ad, aciklama = l?.dalSayilari?.get(no)?.let { "${sayiYaz(it)} kitap" }) },
                    state.dal, { state.dal = it }, Modifier.weight(1f, fill = false),
                )
                SecimHapi(MehazIcons.sort, state.sira.ad, SamileListesi.Sira.entries.map { Secenek(it, it.ad) }, state.sira, { state.sira = it })
            }
        }
        val s = sonuc
        if (s == null) {
            item("bekle") { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
        } else {
            item("sayi") {
                Text(
                    if (s.isEmpty()) "Bulunamadı" else "${sayiYaz(s.size)} kitap",
                    style = if (s.isEmpty()) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(s, key = { it.no }) { k -> SamileSatiri(k, k.no in eklenenler) { state.kitap = k.no } }
        }
    }
}

@Composable
private fun SamileSatiri(k: SamileKitabi, ekli: Boolean, onAc: () -> Unit) {
    Surface(shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.clickable(role = Role.Button, onClick = onAc).padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            k.turkceAd?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            Text(k.ad, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
            val alt = samileAlti(k)
            if (alt.isNotEmpty()) Text(alt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ekli) Text("Kütüphanede", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Kitabın bilgisi, indirme ve inen dosyayı ekleme. */
@Composable
private fun SamileKitapSayfasi(padding: PaddingValues, k: SamileKitabi, ekli: Boolean, ekleme: KitapEkleme, onMuellif: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var indirildi by remember(k.no) { mutableStateOf(false) }
    ScreenColumn(padding) {
        SubpageHeader(k.turkceAd ?: "Kitap", onBack)
        Text(k.ad, style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
        AyarGrubu(
            *listOfNotNull<@Composable () -> Unit>(
                k.muellif?.let { m -> { AyarSatiri(null, m, alt = k.vefat.takeIf { it > 0 }?.let { "ö. $it h." }, onClick = { onMuellif(m) }, ileri = true) } },
                { DegerSatiri("Dal", SamileListesi.DALLAR.getValue(k.dal).ad) },
                if (k.cilt > 0 || k.sayfa > 0) {
                    { DegerSatiri("Boy", listOfNotNull(k.cilt.takeIf { it > 0 }?.let { "${sayiYaz(it)} cilt" }, k.sayfa.takeIf { it > 0 }?.let { "${sayiYaz(it)} sayfa" }).joinToString(" · ")) }
                } else null,
            ).toTypedArray(),
        )
        if (k.kart.isNotEmpty()) CardColumn {
            Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
                k.kart.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth()) }
            }
        }
        if (ekli) Text("Kütüphanede", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        val indir = {
            if (SamileKatalogu.indir(context, k)) indirildi = true
            else android.widget.Toast.makeText(context, "Tarayıcı açılamadı", android.widget.Toast.LENGTH_LONG).show()
        }
        // İndirmeyi tarayıcı yapar; dönünce sıradaki iş dosyayı eklemektir.
        if (indirildi) {
            Button(onClick = ekleme.dosya, modifier = Modifier.fillMaxWidth()) { Text("İnen dosyayı ekle") }
            OutlinedButton(onClick = indir, modifier = Modifier.fillMaxWidth()) { Text("Yeniden indir") }
        } else {
            Button(onClick = indir, modifier = Modifier.fillMaxWidth()) { Text("İndir") }
            OutlinedButton(onClick = ekleme.dosya, modifier = Modifier.fillMaxWidth()) { Text("İnen dosyayı ekle") }
        }
        Not("Tarayıcıda iner · kişisel kullanım içindir", modifier = Modifier)
    }
}

/** Seçili değeri gösteren hap; dokununca seçim menüsü açılır. */
@Composable
internal fun <T> SecimHapi(@DrawableRes icon: Int, ad: String, secenekler: List<Secenek<T>>, secili: T, onSec: (T) -> Unit, modifier: Modifier = Modifier) {
    var acik by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(
            shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, LocalMehazColors.current.border),
            modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { acik = true },
        ) {
            Row(
                Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
            ) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(ad, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        SecimMenusu(acik, { acik = false }, secenekler, secili, onSec)
    }
}
