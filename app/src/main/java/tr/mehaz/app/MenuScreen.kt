package tr.mehaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazCover
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazSampleBadge
import tr.mehaz.app.core.designsystem.MehazTokens

/** Menü satırları, URUN.md sırasıyla. */
enum class MenuSayfa(val title: String, val subtitle: String, val icon: Int) {
    DEFTERIM("Defterim", "Notlar, vurgular, yer imleri", MehazIcons.notebook),
    GORUNUM("Görünüm", "Tema ve cam", MehazIcons.palette),
    YONETIM("Yönetim", "Kitap ekle, depolama ve yedek", MehazIcons.sliders),
    SISTEM("Sistem", "Sağlık ve kayıtlar", MehazIcons.pulse),
    HAKKINDA("Hakkında", "Sürüm ve lisanslar", MehazIcons.info),
}

@Stable
class MenuState {
    var sayfa by mutableStateOf<MenuSayfa?>(null)
    var defterBolumu by mutableStateOf(DefterBolumu.NOTLAR)
    var defterSorgu by mutableStateOf("")
    var defterSira by mutableStateOf(DefterSirasi.ESERE_GORE)
}

/** Defterim bölümleri (URUN.md Adlandırma). Araştırmalar v2.0'da eklenir. */
enum class DefterBolumu(val label: String) { NOTLAR("Notlar"), VURGULAR("Vurgular"), YER_IMLERI("Yer İmleri"), PASAJLAR("Pasajlar") }

enum class DefterSirasi(val label: String) { ESERE_GORE("Esere göre"), EN_YENI("En yeni") }

@Composable
fun MenuScreen(
    padding: PaddingValues,
    state: MenuState,
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    glassUserEnabled: Boolean,
    onGlassUserEnabledChange: (Boolean) -> Unit,
    glassExplanation: String?,
    versionText: String,
    onOpenLicense: (Int) -> Unit,
    onOpenEser: (String) -> Unit,
) {
    ScreenColumn(padding) {
        val sayfa = state.sayfa
        if (sayfa == null) {
            ScreenTitle("Menü")
            DefterimKarti(onOpen = { bolum ->
                state.defterBolumu = bolum
                state.sayfa = MenuSayfa.DEFTERIM
            })
            MenuGrubu(listOf(MenuSayfa.GORUNUM, MenuSayfa.YONETIM, MenuSayfa.SISTEM)) { state.sayfa = it }
            MenuGrubu(listOf(MenuSayfa.HAKKINDA)) { state.sayfa = it }
            return@ScreenColumn
        }

        SubpageHeader(sayfa.title, onBack = { state.sayfa = null })
        when (sayfa) {
            MenuSayfa.DEFTERIM -> Defterim(state, onOpenEser)
            MenuSayfa.GORUNUM -> Gorunum(theme, onThemeChange, glassUserEnabled, onGlassUserEnabledChange, glassExplanation)
            MenuSayfa.YONETIM -> Yonetim()
            MenuSayfa.SISTEM -> Sistem()
            MenuSayfa.HAKKINDA -> Hakkinda(versionText, onOpenLicense)
        }
    }
}

private val THEME_OPTIONS = listOf(
    AppTheme.SYSTEM to "Sistem",
    AppTheme.LIGHT to "Açık",
    AppTheme.DARK to "Koyu",
    AppTheme.SEPIA to "Sepya",
)

@Composable
private fun Gorunum(
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    glassUserEnabled: Boolean,
    onGlassUserEnabledChange: (Boolean) -> Unit,
    glassExplanation: String?,
) {
    SectionTitle("Tema")
    CardColumn {
        Column(Modifier.selectableGroup()) {
            THEME_OPTIONS.forEach { (option, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .selectable(selected = option == theme, role = Role.RadioButton, onClick = { onThemeChange(option) })
                        .padding(horizontal = MehazTokens.Space.L.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = option == theme, onClick = null)
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
    CardColumn {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                .toggleable(value = glassUserEnabled, role = Role.Switch, onValueChange = onGlassUserEnabledChange)
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Cam görünümü", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = glassExplanation ?: "Alt çubuk ve panellerde arka plan bulanık görünür.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Switch(checked = glassUserEnabled, onCheckedChange = null)
        }
    }
}

@Composable
private fun Hakkinda(versionText: String, onOpenLicense: (Int) -> Unit) {
    CardColumn {
        Text(
            text = "${AppInfo.NAME} · $versionText",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
        )
        // Paketli SQLite'ın gerçekten yüklendiğini gösterir (Görev 2.2a); sürüm kütüphanenin kendisinden okunur.
        val motor = remember { veritabaniMotoru() }
        Text(
            text = motor,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = MehazTokens.Space.L.dp,
                end = MehazTokens.Space.L.dp,
                bottom = MehazTokens.Space.M.dp,
            ),
        )
    }
    SectionTitle("Lisanslar")
    CardColumn {
        Licenses.entries.forEachIndexed { index, entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .clickable(role = Role.Button) { onOpenLicense(index) }
                    .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
            ) {
                Text(entry.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "${entry.version} · ${entry.license}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Kayıt sayıları; şimdilik örnek veriden (Görev 4.1'de veritabanından). */
private fun DefterBolumu.sayi(): Int = when (this) {
    DefterBolumu.NOTLAR -> OrnekVeri.notlar.size
    DefterBolumu.VURGULAR -> OrnekVeri.vurgular.size
    DefterBolumu.YER_IMLERI -> OrnekVeri.yerImleri.size
    DefterBolumu.PASAJLAR -> OrnekVeri.kayitliPasajlar.size
}

/** Menünün başında Defterim: kendi alanı gibi büyük kart, dört bölüme doğrudan geçiş. */
@Composable
private fun DefterimKarti(onOpen: (DefterBolumu) -> Unit) {
    val extra = LocalMehazColors.current
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(MehazTokens.Space.L.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .clickable(role = Role.Button) { onOpen(DefterBolumu.NOTLAR) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(MehazIcons.notebook), contentDescription = null, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                Column(Modifier.weight(1f)) {
                    Text("Defterim", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Okurken biriktirdikleriniz",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MehazSampleBadge()
            }
            DefterBolumu.entries.chunked(2).forEach { satir ->
                Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    satir.forEach { bolum ->
                        Surface(
                            onClick = { onOpen(bolum) },
                            shape = RoundedCornerShape(MehazTokens.Radius.FIELD.dp),
                            color = extra.selected,
                            modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                        ) {
                            Column(Modifier.padding(horizontal = MehazTokens.Space.M.dp, vertical = MehazTokens.Space.S.dp)) {
                                Text("${bolum.sayi()}", style = MaterialTheme.typography.titleLarge)
                                Text(bolum.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Ayrı kutulu grup: kutular arası ince boşluk, grubun dış köşeleri yuvarlak (Android 16 ayar düzeni). */
@Composable
private fun MenuGrubu(sayfalar: List<MenuSayfa>, onOpen: (MenuSayfa) -> Unit) {
    val dis = MehazTokens.Radius.CARD.dp
    val ic = 6.dp
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        sayfalar.forEachIndexed { i, s ->
            val ust = if (i == 0) dis else ic
            val alt = if (i == sayfalar.lastIndex) dis else ic
            Surface(
                onClick = { onOpen(s) },
                shape = RoundedCornerShape(topStart = ust, topEnd = ust, bottomStart = alt, bottomEnd = alt),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 64.dp)
                        .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(s.icon), contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(MehazTokens.Space.L.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = MaterialTheme.typography.bodyLarge)
                        Text(s.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        painterResource(MehazIcons.chevronRight),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** Defterim'de tek kayıt (dört türün ortak biçimi). */
private data class DefterKaydi(
    val eserId: String,
    val gun: Int,
    val tarih: String,
    val konum: String,
    val aranacak: String,
    val icerik: @Composable () -> Unit,
)

@Composable
private fun defterKayitlari(bolum: DefterBolumu): List<DefterKaydi> {
    val extra = LocalMehazColors.current
    fun konum(volume: Int?, page: Int) = listOfNotNull(volume?.let { "Cilt $it" }, "s. $page").joinToString(" · ")
    return when (bolum) {
        DefterBolumu.NOTLAR -> OrnekVeri.notlar.map { n ->
            DefterKaydi(n.eserId, n.gun, n.tarih, konum(null, n.page), n.alinti + " " + n.text) {
                SolSeritli(extra.border) {
                    Text(
                        "“${n.alinti}”",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(MehazTokens.Space.S.dp))
                Text(n.text, style = MaterialTheme.typography.bodyLarge)
            }
        }
        DefterBolumu.VURGULAR -> OrnekVeri.vurgular.map { v ->
            DefterKaydi(v.eserId, v.gun, v.tarih, konum(null, v.page), v.text) {
                SolSeritli(if (v.renk == VurguRengi.ALTIN) extra.accent else extra.success) {
                    Text(v.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        DefterBolumu.YER_IMLERI -> OrnekVeri.yerImleri.map { y ->
            DefterKaydi(y.eserId, y.gun, y.tarih, konum(y.volume, y.page), y.baslik) {
                Text(y.baslik, style = MaterialTheme.typography.bodyLarge)
            }
        }
        DefterBolumu.PASAJLAR -> OrnekVeri.kayitliPasajlar.map { k ->
            DefterKaydi(k.eserId, k.gun, k.tarih, konum(k.volume, k.page), k.text) {
                SolSeritli(extra.accent) {
                    Text("“${k.text}”", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun SolSeritli(renk: Color, content: @Composable () -> Unit) {
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(renk, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun Defterim(state: MenuState, onOpenEser: (String) -> Unit) {
    val extra = LocalMehazColors.current
    MehazSampleBadge()
    // Tek sırada eşit dört bölüm; büyük yazıda yazı küçülür, taşmaz.
    Surface(
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(4.dp).selectableGroup()) {
            DefterBolumu.entries.forEach { bolum ->
                val on = state.defterBolumu == bolum
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .background(if (on) extra.selected else Color.Transparent, RoundedCornerShape(percent = 50))
                        .selectable(selected = on, role = Role.Tab, onClick = { state.defterBolumu = bolum })
                        .padding(horizontal = 4.dp),
                ) {
                    BasicText(
                        bolum.label,
                        style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                    )
                }
            }
        }
    }
    MehazSearchField(
        value = state.defterSorgu,
        onValueChange = { state.defterSorgu = it },
        placeholder = "${state.defterBolumu.label} içinde ara",
        onSearch = {},
        onClear = { state.defterSorgu = "" },
        height = 48.dp,
    )
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        DefterSirasi.entries.forEach { sira ->
            KucukSecim(sira.label, selected = state.defterSira == sira, onClick = { state.defterSira = sira })
        }
    }

    val tr = java.util.Locale.forLanguageTag("tr")
    val q = state.defterSorgu.trim().lowercase(tr)
    val kayitlar = defterKayitlari(state.defterBolumu).filter {
        q.isEmpty() || q in it.aranacak.lowercase(tr) || q in OrnekVeri.eser(it.eserId).title.lowercase(tr)
    }
    if (kayitlar.isEmpty()) {
        Text(
            if (q.isEmpty()) "Bu bölümde henüz kayıt yok." else "Sonuç yok.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    when (state.defterSira) {
        DefterSirasi.EN_YENI -> kayitlar.sortedByDescending { it.gun }.forEach { k ->
            DefterKarti(k, eserAdiyla = true, onOpenEser)
        }
        DefterSirasi.ESERE_GORE -> kayitlar.groupBy { it.eserId }.forEach { (eserId, liste) ->
            val eser = OrnekVeri.eser(eserId)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = MehazTokens.Space.S.dp),
            ) {
                MehazCover(
                    title = eser.title,
                    author = eser.author,
                    volume = null,
                    categoryColor = coverColor(eser.branchId),
                    arabicTitle = eser.arabicTitle,
                    showText = false,
                    modifier = Modifier.width(28.dp),
                )
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                Column(Modifier.weight(1f)) {
                    Text(eser.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${eser.author} · ${liste.size} kayıt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            liste.sortedByDescending { it.gun }.forEach { k -> DefterKarti(k, eserAdiyla = false, onOpenEser) }
        }
    }
}

@Composable
private fun DefterKarti(kayit: DefterKaydi, eserAdiyla: Boolean, onOpenEser: (String) -> Unit) {
    Surface(
        onClick = { onOpenEser(kayit.eserId) },
        shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp)) {
            kayit.icerik()
            Spacer(Modifier.height(MehazTokens.Space.S.dp))
            Text(
                listOfNotNull(if (eserAdiyla) OrnekVeri.eser(kayit.eserId).title else null, kayit.konum, kayit.tarih)
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Yalnız bilgi satırı (düğme değil): henüz çalışmayan işlevi açıkça söyler. */
@Composable
private fun BilgiSatiri(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Yonetim() {
    MehazSampleBadge()
    SectionTitle("Kitap Ekle")
    CardColumn {
        BilgiSatiri("Kütüphane.html içe aktar", "Sonraki sürümde. Dosya telefondan seçilir, depoya girmez.")
    }
    SectionTitle("Depolama ve Yedek")
    CardColumn {
        BilgiSatiri("Depolama", "Kitapların ve dizinin kapladığı yer burada görünecek.")
        BilgiSatiri("Yedek al", "Sonraki sürümde.")
        BilgiSatiri("Yedekten geri yükle", "Sonraki sürümde.")
    }
}

@Composable
private fun Sistem() {
    val extra = LocalMehazColors.current
    MehazSampleBadge()
    CardColumn {
        Row(
            Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(MehazIcons.check), contentDescription = null, tint = extra.success, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Column {
                Text("Sorun görünmüyor", style = MaterialTheme.typography.bodyLarge)
                Text("0 uyarı", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    CardColumn {
        listOf("Cihaz", "Hatalar", "İşlem kayıtları", "Veritabanı sağlığı", "Performans", "Temizlik").forEach {
            BilgiSatiri(it, "Sonraki sürümde.")
        }
    }
}

private fun veritabaniMotoru(): String = runCatching {
    val fts5 = if (Veritabani.derlemeAyariVar("ENABLE_FTS5")) "FTS5 açık" else "FTS5 yok"
    "Veritabanı: SQLite ${Veritabani.motorSurumu} · $fts5"
}.getOrElse { "Veritabanı motoru yüklenemedi" }
