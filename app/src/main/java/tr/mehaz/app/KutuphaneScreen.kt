package tr.mehaz.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
    /** Kütüphane › Arşiv sayfası açık mı (Görev 4.5). */
    var arsivAcik by mutableStateOf(false)
    /** Kütüphane ⚙ (K42): kitap ekle, depolama, önizlemeler. */
    var ayarAcik by mutableStateOf(false)
    /** Kütüphane ⚙ › İşlem Merkezi önizlemesi (v3.0). */
    var islemAcik by mutableStateOf(false)
    var araAcik by mutableStateOf(false)
    var sorgu by mutableStateOf("")
    var sira by mutableStateOf(KutuphaneSirasi.EKLENME)
    var dallar by mutableStateOf(setOf<String>())

    /** Bilgisi düzenlenen kitabın kimliği; null ise düzenleme kapalı. */
    var duzenle by mutableStateOf<String?>(null)

    fun gorunenKitaplar(hepsi: List<KitapKaydi>): List<KitapKaydi> =
        KutuphaneListesi.sirala(KutuphaneListesi.dalaGore(KutuphaneListesi.ara(hepsi, sorgu), dallar), sira)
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
    onOpenSort: () -> Unit,
    /** Uzun basış: kitap bilgileri paneli. */
    onOpenKitap: (String) -> Unit,
    /** Dokunuş: okuyucu (kaldığı yerden; hiç açılmadıysa kitap kapağıyla). */
    onOku: (String) -> Unit,
    onKitapEkle: () -> Unit,
) {
    KitapSilmePenceresi()
    ScreenColumn(padding) {
        if (state.ayarAcik && !state.arsivAcik) {
            if (state.islemAcik) {
                IslemMerkeziOnizlemesi(onBack = { state.islemAcik = false })
            } else {
                KutuphaneAyarSayfasi(
                    arsivSayisi = (liste as? KitapListesi.Hazir)?.arsiv?.size ?: 0,
                    onBack = { state.ayarAcik = false },
                    onArsiv = { state.arsivAcik = true },
                    onIslemMerkezi = { state.islemAcik = true },
                )
            }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScreenTitle("Kütüphane")
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.width(MehazTokens.Space.XS.dp))
            YuvarlakDugme(MehazIcons.settings, "Kütüphane ayarları") { state.ayarAcik = true }
                }
                Text(liste.mesaj, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                return@ScreenColumn
            }
            is KitapListesi.Hazir -> liste.kitaplar
        }
        val arsiv = (liste as KitapListesi.Hazir).arsiv
        if (state.arsivAcik) {
            ArsivSayfasi(arsiv, onBack = { state.arsivAcik = false }, onOku = onOku)
            return@ScreenColumn
        }
        if (hepsi.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle("Kütüphane")
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(MehazTokens.Space.XS.dp))
            YuvarlakDugme(MehazIcons.settings, "Kütüphane ayarları") { state.ayarAcik = true }
            }
            ArsivBildirimi()
            BosKutuphane(onKitapEkle)
            if (arsiv.isNotEmpty()) TextButton(onClick = { state.arsivAcik = true }) { Text("Arşiv (${sayiYaz(arsiv.size)})") }
            return@ScreenColumn
        }

        val duzenlenen = state.duzenle?.let { id -> hepsi.firstOrNull { it.id == id } }
        if (duzenlenen != null) {
            // Kayıt gecikip bu arada başka kitabın düzenlemesi açıldıysa o kapanmaz.
            KitapDuzenleme(duzenlenen, onBitti = { if (state.duzenle == duzenlenen.id) state.duzenle = null })
            return@ScreenColumn
        }

        val kitaplar = state.gorunenKitaplar(hepsi)
        val rafId = state.dal
        if (rafId != null) {
            val raf = KutuphaneListesi.raflar(kitaplar).firstOrNull { it.id == rafId }
            val baslik = if (rafId == KutuphaneListesi.DALSIZ_ID) KutuphaneListesi.DALSIZ else IlimDallari.all.firstOrNull { it.id == rafId }?.title ?: ""
            SubpageHeader(baslik, onBack = { state.dal = null })
            if (rafId == KutuphaneListesi.DALSIZ_ID) DalsizAciklamasi()
            if (raf == null) {
                Text("Bu rafta kitap kalmadı.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                KapakIzgarasi(raf.kitaplar, onOku, onOpenKitap)
            }
            return@ScreenColumn
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("Kütüphane")
            Spacer(Modifier.weight(1f))
            MehazIconButton(MehazIcons.search, "Kütüphanede ara") {
                state.araAcik = !state.araAcik
                if (!state.araAcik) state.sorgu = ""
            }
            MehazIconButton(MehazIcons.filter, "Filtre", onOpenFilter)
            MehazIconButton(MehazIcons.sort, "Sırala", onOpenSort)
            Spacer(Modifier.width(MehazTokens.Space.XS.dp))
            YuvarlakDugme(MehazIcons.settings, "Kütüphane ayarları") { state.ayarAcik = true }
        }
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

        if (state.sorgu.isBlank() && state.dallar.isEmpty()) {
            KutuphaneListesi.devam(hepsi)?.let { DevamKarti(it, onOku) }
        }

        val raflar = KutuphaneListesi.raflar(kitaplar)
        if (raflar.isEmpty()) {
            Text(
                "Sonuç yok.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (hepsi.any { it.dal == null }) {
            Text(
                "Kapağa dokununca kitap açılır; uzun basınca bilgileri ve \"Bilgileri düzenle\" (ilim dalı, cilt) açılır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        raflar.forEach { raf ->
            RafGorunumu(raf, onSeeAll = { state.dal = raf.id }, onOku = onOku, onOpenKitap = onOpenKitap)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${sayiYaz(hepsi.size)} kitap · ${sayiYaz(hepsi.sumOf { it.sayfaSayisi })} sayfa",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (arsiv.isNotEmpty()) TextButton(onClick = { state.arsivAcik = true }) { Text("Arşiv (${sayiYaz(arsiv.size)})") }
        }
    }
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
private fun ArsivSayfasi(arsiv: List<KitapKaydi>, onBack: () -> Unit, onOku: (String) -> Unit) {
    val baglam = LocalContext.current
    SubpageHeader("Arşiv", onBack = onBack)
    Text(
        "Arşivdeki kitaplar raflarda ve aramada görünmez. Notları, vurguları, yer imleri ve okuma konumu silinmez; geri alınınca hepsiyle döner.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (arsiv.isEmpty()) {
        Text("Arşiv boş.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    CardColumn {
        arsiv.forEach { k ->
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

@Composable
private fun BosKutuphane(onKitapEkle: () -> Unit) {
    CardColumn {
        Column(
            Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
        ) {
            Text("Henüz kitap yok", style = MaterialTheme.typography.titleMedium)
            Text(
                "Kütüphane.html dosyanı sağ üstteki ⚙ › Kitap Ekle bölümünden ekleyebilirsin. Dosya telefonda kalır, hiçbir yere gönderilmez.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onKitapEkle, modifier = Modifier.fillMaxWidth()) { Text("Kitap ekle") }
        }
    }
}

@Composable
private fun DalsizAciklamasi() {
    Text(
        "Bu kitapların ilim dalı henüz seçilmedi. Kapağa uzun basıp \"Bilgileri düzenle\" ile dalını seçebilirsin; kapak rengi dala göre değişir.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
                        LinearProgressIndicator(progress = { y / 100f }, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(MehazTokens.Space.S.dp))
                        Text("%$y", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun RafGorunumu(raf: Raf, onSeeAll: () -> Unit, onOku: (String) -> Unit, onOpenKitap: (String) -> Unit) {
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
                items(raf.kitaplar, key = { it.id }) { k -> KapakOgesi(k, w, onOku, onOpenKitap) }
            }
        }
    }
}

@Composable
private fun KapakIzgarasi(kitaplar: List<KitapKaydi>, onOku: (String) -> Unit, onOpenKitap: (String) -> Unit) {
    val columns = kapakSutunu()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = MehazTokens.Layout.CARD_GAP.dp
        val w = (maxWidth - gap * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            kitaplar.chunked(columns).forEach { satir ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    satir.forEach { KapakOgesi(it, w, onOku, onOpenKitap) }
                }
            }
        }
    }
}

/** Kapak + altında ilerleme (okunduysa). Dokunuş kitabı açar, uzun basış bilgileri (REHBER "Kütüphane"). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KapakOgesi(k: KitapKaydi, width: Dp, onOku: (String) -> Unit, onOpenKitap: (String) -> Unit) {
    Column(
        modifier = Modifier
            .width(width)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Oku",
                onLongClickLabel = "Kitap bilgileri",
                onLongClick = { onOpenKitap(k.id) },
                onClick = { onOku(k.id) },
            ),
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp),
    ) {
        KitapKapagi(k, Modifier.fillMaxWidth())
        val y = k.yuzde
        if (y != null) {
            LinearProgressIndicator(progress = { y / 100f }, modifier = Modifier.fillMaxWidth())
        }
        Text(
            if (y != null) "%$y · ${boyutYazisi(k)}" else boyutYazisi(k),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
