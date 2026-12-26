package tr.mehaz.app

import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.ag.Yardimci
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

/** Kütüphane › + › Şamile (3.8.0, K95): arşivdeki kitapları arama, süzme ve indirme. */
@Composable
internal fun SamileSayfasi(padding: PaddingValues, state: SamileState, ekleme: KitapEkleme, onAyrinti: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val liste by produceState<SamileListesi?>(null) { value = withContext(Dispatchers.IO) { SamileKatalogu.liste(app) } }
    // Kitap eklenince (Kütüphane listesi yenilenince) işaretler de yenilenir.
    val eklenenler by produceState(emptySet<Int>(), (Kitaplar.liste as? KitapListesi.Hazir)) {
        value = withContext(Dispatchers.IO) { runCatching { SamileKatalogu.eklenenler(app) }.getOrDefault(emptySet()) }
    }
    val saklanan by produceState(emptySet<Int>(), eklenenler) { value = withContext(Dispatchers.IO) { runCatching { SamileKatalogu.saklananlar(app) }.getOrDefault(emptySet()) } }
    val sirada = IceAktarma.kuyruk.mapNotNull { it.samile }.toSet()
    val suren = IceAktarma.samileNo.takeIf { IceAktarma.calisiyor || IceAktarma.duraklatildi }
    fun hal(no: Int) = when (no) {
        suren -> SamileHali.SURUYOR
        in sirada -> SamileHali.SIRADA
        in eklenenler -> SamileHali.EKLI
        in saklanan -> SamileHali.KALDIRILMIS
        else -> SamileHali.YOK
    }
    fun al(l: List<SamileKitabi>) {
        val yardimci = Yardimci.durum(context)
        if (yardimci != Yardimci.Durum.HAZIR && l.any { it.no !in saklanan }) {
            android.widget.Toast.makeText(context, if (yardimci == Yardimci.Durum.YOK) "Önce Me'haz Yardımcı'yı kur" else "Me'haz Yardımcı başka imzalı", android.widget.Toast.LENGTH_LONG).show()
        } else IceAktarma.samileEkle(context, l)
    }
    var toplu by remember { mutableStateOf<List<SamileKitabi>?>(null) }
    val l = liste
    val secili = l?.let { state.kitap?.let(it::bul) }
    if (secili != null) {
        SamileKitapSayfasi(padding, secili, hal(secili.no), ekleme, onAyrinti, onAl = { al(listOf(secili)) }, onMuellif = {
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
        item("ekleme") { EklemeSatiri(ekleme, onAyrinti) }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (s.isEmpty()) "Bulunamadı" else "${sayiYaz(s.size)} kitap",
                        style = if (s.isEmpty()) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (s.size > 1 && (state.sorgu.isNotBlank() || state.dal != null)) TextButton(onClick = { toplu = s.filter { hal(it.no) == SamileHali.YOK || hal(it.no) == SamileHali.KALDIRILMIS } }) { Text("Hepsini indir") }
                }
            }
            items(s, key = { it.no }) { k -> SamileSatiri(k, hal(k.no), onAl = { al(listOf(k)) }) { state.kitap = k.no } }
        }
    }
    toplu?.let { t ->
        AlertDialog(
            onDismissRequest = { toplu = null },
            title = { Text(if (t.isEmpty()) "Hepsi zaten var" else "${sayiYaz(t.size)} kitap indirilsin mi?") },
            text = if (t.isEmpty()) null else ({ Text(listOfNotNull(t.sumOf { it.sayfa.toLong() }.takeIf { it > 0 }?.let { "En az ${sayiYaz(it)} sayfa" }, "sırayla iner, istediğinde durur").joinToString(" · ")) }),
            confirmButton = { TextButton(onClick = { toplu = null; if (t.isNotEmpty()) al(t) }) { Text(if (t.isEmpty()) "Tamam" else "İndir") } },
            dismissButton = if (t.isEmpty()) null else ({ TextButton(onClick = { toplu = null }) { Text("Vazgeç") } }),
        )
    }
}

/** Şamile kitabının telefondaki hâli. */
internal enum class SamileHali { YOK, SIRADA, SURUYOR, EKLI, KALDIRILMIS }

@Composable
private fun SamileSatiri(k: SamileKitabi, hal: SamileHali, onAl: () -> Unit, onAc: () -> Unit) {
    Surface(shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.clickable(role = Role.Button, onClick = onAc).padding(end = MehazTokens.Space.XS.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).padding(start = MehazTokens.Space.L.dp, top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.M.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            k.turkceAd?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            Text(k.ad, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
            val alt = samileAlti(k)
            if (alt.isNotEmpty()) Text(alt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
            when (hal) {
                SamileHali.YOK -> MehazIconButton(MehazIcons.indir, "İndir", onClick = onAl)
                SamileHali.KALDIRILMIS -> MehazIconButton(MehazIcons.refresh, "Geri yükle", onClick = onAl)
                SamileHali.SIRADA -> MehazIconButton(MehazIcons.close, "Sıradan çıkar") { IceAktarma.kuyruk.firstOrNull { it.samile == k.no }?.let { IceAktarma.kuyruktanCikar(it.no) } }
                SamileHali.SURUYOR -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
                SamileHali.EKLI -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(painterResource(MehazIcons.check), contentDescription = "Kütüphanede", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) }
            }
        }
    }
}

/** Kitabın bilgisi; indirme ya da geri yükleme. */
@Composable
private fun SamileKitapSayfasi(padding: PaddingValues, k: SamileKitabi, hal: SamileHali, ekleme: KitapEkleme, onAyrinti: () -> Unit, onAl: () -> Unit, onMuellif: (String) -> Unit, onBack: () -> Unit) {
    ScreenColumn(padding) {
        SubpageHeader(k.turkceAd ?: "Kitap", onBack)
        EklemeSatiri(ekleme, onAyrinti)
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
        when (hal) {
            SamileHali.EKLI -> Text("Kütüphanede", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            SamileHali.SIRADA -> Text("Sırada", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SamileHali.SURUYOR -> Unit
            else -> Button(onClick = onAl, modifier = Modifier.fillMaxWidth()) { Text(if (hal == SamileHali.YOK) "İndir" else "Geri yükle") }
        }
        Not("Kişisel kullanım içindir", modifier = Modifier)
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
