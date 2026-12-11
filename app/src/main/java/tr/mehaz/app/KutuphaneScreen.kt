package tr.mehaz.app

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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazCover
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazSampleBadge
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.okuyucu.KitapPaketi

/** Kütüphane sekmesinin durumu (sekme değişince korunur). */
@Stable
class KutuphaneState {
    /** "Tümünü gör" ile açılan ilim dalı; null ise raflar. */
    var dal by mutableStateOf<String?>(null)
    var araAcik by mutableStateOf(false)
    var sorgu by mutableStateOf("")
    var sira by mutableStateOf(KutuphaneSirasi.EKLENME)
    var dallar by mutableStateOf(setOf<String>())

    fun gorunenEserler(): List<OrnekEser> =
        KutuphaneListesi.sirala(
            KutuphaneListesi.dalaGore(KutuphaneListesi.ara(OrnekVeri.eserler, sorgu), dallar),
            sira,
        )
}

@Composable
fun KutuphaneScreen(
    padding: PaddingValues,
    state: KutuphaneState,
    onOpenFilter: () -> Unit,
    onOpenSort: () -> Unit,
    onOpenEser: (String) -> Unit,
    ornekKitaplar: List<KitapPaketi.KitapBilgisi> = emptyList(),
    onOpenKitap: (String) -> Unit = {},
) {
    val eserler = state.gorunenEserler()
    ScreenColumn(padding) {
        val dalId = state.dal
        if (dalId != null) {
            SubpageHeader(IlimDallari.byId(dalId).title, onBack = { state.dal = null })
            MehazSampleBadge()
            KapakIzgarasi(eserler.filter { it.branchId == dalId }, onOpenEser)
            return@ScreenColumn
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("Kütüphane")
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            MehazSampleBadge()
            Spacer(Modifier.weight(1f))
            MehazIconButton(MehazIcons.search, "Kütüphanede ara") {
                state.araAcik = !state.araAcik
                if (!state.araAcik) state.sorgu = ""
            }
            MehazIconButton(MehazIcons.filter, "Filtre", onOpenFilter)
            MehazIconButton(MehazIcons.sort, "Sırala", onOpenSort)
        }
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
            state.dallar.takeIf { it.isNotEmpty() }?.let { IlimDallari.ozet(it) },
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
            OkuyucuDenemesi(ornekKitaplar, onOpenKitap)
            DevamKarti(onOpenEser)
        }

        val raflar = OrnekVeri.raflar(eserler)
        if (raflar.isEmpty()) {
            Text(
                "Sonuç yok.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        raflar.forEach { (dal, rafEserleri) ->
            Raf(dal, rafEserleri, onSeeAll = { state.dal = dal.id }, onOpenEser = onOpenEser)
        }
    }
}

/** 360dp'de üç eşit kapak; büyük yazıda iki. */
@Composable
private fun kapakSutunu(): Int = if (LocalDensity.current.fontScale >= 1.3f) 2 else 3

@Composable
private fun DevamKarti(onOpenEser: (String) -> Unit) {
    val d = OrnekVeri.devam
    val eser = OrnekVeri.eser(d.eserId)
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
                .selectable(selected = false, role = Role.Button, onClick = { onOpenEser(eser.id) })
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MehazCover(
                title = eser.title,
                author = eser.author,
                volume = "Cilt ${d.volume}",
                categoryColor = coverColor(eser.branchId),
                showText = false,
                modifier = Modifier.width(56.dp),
            )
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(eser.title, style = MaterialTheme.typography.titleMedium)
                Text(eser.author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Cilt ${d.volume} · s. ${d.page}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(MehazTokens.Space.XS.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { d.percent / 100f },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    Text("%${d.percent}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun Raf(dal: IlimDali, eserler: List<OrnekEser>, onSeeAll: () -> Unit, onOpenEser: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(dal.title, Modifier.weight(1f))
            TextButton(onClick = onSeeAll) { Text("Tümünü gör") }
        }
        val columns = kapakSutunu()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = MehazTokens.Layout.CARD_GAP.dp
            val w = (maxWidth - gap * (columns - 1)) / columns
            LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                items(eserler, key = { it.id }) { eser -> KapakOgesi(eser, w, onOpenEser) }
            }
        }
    }
}

@Composable
private fun KapakIzgarasi(eserler: List<OrnekEser>, onOpenEser: (String) -> Unit) {
    val columns = kapakSutunu()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = MehazTokens.Layout.CARD_GAP.dp
        val w = (maxWidth - gap * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            eserler.chunked(columns).forEach { satir ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    satir.forEach { KapakOgesi(it, w, onOpenEser) }
                }
            }
        }
    }
}

@Composable
private fun KapakOgesi(eser: OrnekEser, width: Dp, onOpenEser: (String) -> Unit) {
    MehazCover(
        title = eser.title,
        author = eser.author,
        volume = if (eser.volumes > 1) "${eser.volumes} cilt" else null,
        categoryColor = coverColor(eser.branchId),
        arabicTitle = eser.arabicTitle,
        modifier = Modifier
            .width(width)
            .selectable(selected = false, role = Role.Button, onClick = { onOpenEser(eser.id) }),
    )
}

/**
 * Görev 2.1: okuyucuyu APK içindeki uydurma örnek kitaplarla denemek için.
 * Gerçek kitaplar Görev 2.2'de içe aktarılınca raflarda açılır.
 */
@Composable
private fun OkuyucuDenemesi(kitaplar: List<KitapPaketi.KitapBilgisi>, onOpen: (String) -> Unit) {
    if (kitaplar.isEmpty()) return
    CardColumn {
        Row(
            Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Okuyucu denemesi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            MehazSampleBadge()
        }
        kitaplar.forEach { k ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = false, role = Role.Button, onClick = { onOpen(k.id) })
                    .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            ) {
                Text(k.baslik, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${k.muellif} · ${k.sayfaSayisi} ${k.birim ?: "sayfa"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
