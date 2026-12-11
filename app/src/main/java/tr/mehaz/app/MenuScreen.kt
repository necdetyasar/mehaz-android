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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import tr.mehaz.app.hifz.KuranMetniIsi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.kutuphane.DefterDurumu
import tr.mehaz.app.kutuphane.Defterim
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazCover
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/** Menü satırları, URUN.md sırasıyla. */
enum class MenuSayfa(val title: String, val subtitle: String, val icon: Int) {
    DEFTERIM("Defterim", "Notlar, vurgular, yer imleri, pasajlar", MehazIcons.notebook),
    GORUNUM("Görünüm", "Tema, yazı ölçeği, cam, hareket", MehazIcons.palette),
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

    /** Defterim süzgeci (Görev 4.4): bölümler arasında korunur. */
    var defterSuzgec by mutableStateOf(DefterSuzgeci())
    var defterSuzgecAcik by mutableStateOf(false)
}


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
    onOpenDefterKaydi: (Defter.Kayit) -> Unit,
) {
    ScreenColumn(padding) {
        val sayfa = state.sayfa
        if (sayfa == null) {
            // Sistem satırındaki sorun sayısı gerçek ölçümden (Görev 4.3).
            val baglam = LocalContext.current
            LaunchedEffect(Unit) { tr.mehaz.app.kutuphane.Sistem.yenile(baglam) }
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
            MenuSayfa.DEFTERIM -> DefterimSayfasi(state, onOpenDefterKaydi)
            MenuSayfa.GORUNUM -> Gorunum(theme, onThemeChange, glassUserEnabled, onGlassUserEnabledChange, glassExplanation)
            MenuSayfa.YONETIM -> Yonetim()
            MenuSayfa.SISTEM -> SistemSayfasi()
            MenuSayfa.HAKKINDA -> Hakkinda(versionText, onOpenLicense)
        }
    }
}

internal val THEME_OPTIONS = listOf(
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

    // Görev 4.5: uygulama arayüzünün yazı ölçeği; okuyucunun kendi yazı ayarı ayrıdır.
    val context = LocalContext.current
    SectionTitle("Yazı ölçeği")
    CardColumn {
        Column(Modifier.selectableGroup()) {
            YaziOlcegi.SECENEKLER.forEach { (yuzde, ad) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .selectable(selected = ArayuzAyari.olcek == yuzde, role = Role.RadioButton, onClick = { ArayuzAyari.olcekYap(context, yuzde) })
                        .padding(horizontal = MehazTokens.Space.L.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = ArayuzAyari.olcek == yuzde, onClick = null)
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                    Text(ad, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text("%$yuzde", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            "Menüler, düğmeler ve listeler büyür. Kitap yazısı okuyucunun kendi ayarından değişir.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        )
    }

    SectionTitle("Hareket azaltma")
    CardColumn {
        Column(Modifier.selectableGroup()) {
            HareketAyari.entries.forEach { h ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .selectable(selected = ArayuzAyari.hareket == h, role = Role.RadioButton, onClick = { ArayuzAyari.hareketYap(context, h) })
                        .padding(horizontal = MehazTokens.Space.L.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = ArayuzAyari.hareket == h, onClick = null)
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                    Column {
                        Text(h.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            when (h) {
                                HareketAyari.SISTEM -> "Telefonun \"animasyonları kaldır\" ayarına uyar"
                                HareketAyari.ACIK -> "Geçişler anında olur; kayma ve solma yok"
                                HareketAyari.KAPALI -> "Geçişler her zaman yumuşak"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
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
    KuranMetniBildirimi()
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

/** Kayıt sayıları: veritabanından (Defterim). Pasajlar Araştır sonucundan kaydedilir (Görev 4.1). */
private fun DefterBolumu.sayi(d: DefterDurumu.Hazir?): Int? = when (this) {
    DefterBolumu.NOTLAR -> d?.notlar?.size
    DefterBolumu.VURGULAR -> d?.vurgular?.size
    DefterBolumu.YER_IMLERI -> d?.yerImleri?.size
    DefterBolumu.PASAJLAR -> d?.pasajlar?.size
}

/** Menünün başında Defterim: kendi alanı gibi büyük kart, dört bölüme doğrudan geçiş. */
@Composable
private fun DefterimKarti(onOpen: (DefterBolumu) -> Unit) {
    val extra = LocalMehazColors.current
    val hazir = Defterim.durum as? DefterDurumu.Hazir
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
                                // Sayı okunana dek boş kalır (uydurma sayı gösterilmez).
                                Text(bolum.sayi(hazir)?.toString() ?: "–", style = MaterialTheme.typography.titleLarge)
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
                        val sorun = if (s == MenuSayfa.SISTEM) tr.mehaz.app.kutuphane.Sistem.sorunSayisi else 0
                        if (sorun > 0) {
                            Text("$sorun sorun", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text(s.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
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

/** Okuyucudaki vurgu renkleri: 1 sarı, 2 yeşil, 3 pembe (reader.css `.d1`–`.d3`). */
private fun vurguRengi(c: Int): Color = when (c) {
    2 -> Color(0xFF4FB67B)
    3 -> Color(0xFFE8607E)
    else -> Color(0xFFF2B531)
}

private fun dalRengi(dal: String?): Long =
    MehazTokens.Cover.categoryColors[dal?.take(6)] ?: MehazTokens.Cover.categoryColors.getValue("cat-12")

/** Silme onayı bekleyen iş. */
private data class SilmeIstegi(val baslik: String, val aciklama: String, val onay: String, val yap: (android.content.Context, (String?) -> Unit) -> Unit)

private fun DefterBolumu.silme(): Defterim.Silme? = when (this) {
    DefterBolumu.NOTLAR -> Defterim.Silme.NOT
    DefterBolumu.VURGULAR -> Defterim.Silme.VURGU
    DefterBolumu.YER_IMLERI -> Defterim.Silme.YER_IMI
    DefterBolumu.PASAJLAR -> Defterim.Silme.PASAJ
}

private fun tekSilme(tur: Defterim.Silme, k: Defter.Kayit): SilmeIstegi = when (tur) {
    Defterim.Silme.NOT -> SilmeIstegi("Not silinsin mi?", "Yalnız not silinir; vurgu okuyucuda kalır.", "Notu sil") { c, s -> Defterim.sil(c, tur, k.id, s) }
    Defterim.Silme.VURGU -> SilmeIstegi(
        "Vurgu silinsin mi?",
        if (k.not.isNotBlank()) "Vurgu ve ona yazdığınız not birlikte silinir." else "Vurgu okuyucudan da kalkar.",
        "Sil",
    ) { c, s -> Defterim.sil(c, tur, k.id, s) }
    Defterim.Silme.YER_IMI -> SilmeIstegi("Yer imi silinsin mi?", "Yer imi okuyucudan da kalkar.", "Sil") { c, s -> Defterim.sil(c, tur, k.id, s) }
    Defterim.Silme.PASAJ -> SilmeIstegi("Pasaj silinsin mi?", "Pasaj Defterim'den kalkar; kitaptaki metin değişmez.", "Sil") { c, s -> Defterim.sil(c, tur, k.id, s) }
}

private fun tumSilme(tur: Defterim.Silme, sayi: Int): SilmeIstegi = when (tur) {
    Defterim.Silme.NOT -> SilmeIstegi(
        "Bütün notlar silinsin mi?",
        "$sayi not silinir; vurgular kalır. Silmeden önce bir kopya alınır.",
        "Hepsini sil",
    ) { c, s -> Defterim.tumunuSil(c, tur, s) }
    Defterim.Silme.VURGU -> SilmeIstegi(
        "Bütün vurgular silinsin mi?",
        "$sayi vurgu ve bunlara yazılmış bütün notlar silinir. Silmeden önce bir kopya alınır.",
        "Hepsini sil",
    ) { c, s -> Defterim.tumunuSil(c, tur, s) }
    Defterim.Silme.YER_IMI -> SilmeIstegi(
        "Bütün yer imleri silinsin mi?",
        "$sayi yer imi silinir. Silmeden önce bir kopya alınır.",
        "Hepsini sil",
    ) { c, s -> Defterim.tumunuSil(c, tur, s) }
    Defterim.Silme.PASAJ -> SilmeIstegi(
        "Bütün pasajlar silinsin mi?",
        "$sayi pasaj silinir. Silmeden önce bir kopya alınır.",
        "Hepsini sil",
    ) { c, s -> Defterim.tumunuSil(c, tur, s) }
}

@Composable
private fun DefterimSayfasi(state: MenuState, onOpenKayit: (Defter.Kayit) -> Unit) {
    val extra = LocalMehazColors.current
    val context = LocalContext.current
    var silme by remember { mutableStateOf<SilmeIstegi?>(null) }
    // Hata mesajı bölüm değişince kalkar.
    var siliniyor by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf<String?>(null) }
    var bilgi by remember { mutableStateOf<String?>(null) }
    var aktarma by remember { mutableStateOf(false) }
    // Dışa aktarılacak metin; kullanıcı dosya yerini seçince yazılır.
    var bekleyenAktarim by remember { mutableStateOf<String?>(null) }
    val dosyayaYaz: (android.net.Uri?) -> Unit = yaz@{ uri ->
        val metin = bekleyenAktarim
        bekleyenAktarim = null
        if (uri == null) return@yaz
        if (metin == null) {
            // Dosya seçiliyken uygulama yeniden kurulduysa metin kaybolmuş olabilir; boş dosya yazılmaz.
            hata = "Dışa aktarma yarım kaldı; lütfen yeniden deneyin."
            return@yaz
        }
        val app = context.applicationContext
        val ana = android.os.Handler(android.os.Looper.getMainLooper())
        Thread {
            val sonuc = try {
                app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(metin.toByteArray(Charsets.UTF_8)) }
                    ?: throw java.io.IOException("dosya açılamadı")
                null
            } catch (t: Throwable) {
                android.util.Log.e("Defterim", "Dışa aktarılamadı", t)
                "Dışa aktarılamadı; dosya yazılamadı. Başka bir klasör seçip yeniden deneyin."
            }
            ana.post {
                hata = sonuc
                bilgi = if (sonuc == null) "Dışa aktarıldı." else null
            }
        }.start()
    }
    // Her biçim kendi türüyle: dosya seçici uzantıyı değiştirmesin.
    val metinPenceresi = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument(DefterAktarimi.Bicim.METIN.mime),
        dosyayaYaz,
    )
    val markdownPenceresi = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument(DefterAktarimi.Bicim.MARKDOWN.mime),
        dosyayaYaz,
    )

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

    val d = Defterim.durum
    val bolum = state.defterBolumu
    androidx.compose.runtime.LaunchedEffect(bolum) {
        hata = null
        bilgi = null
    }
    val tur = bolum.silme()
    // Renk süzgeci yalnız vurgu ve notlarda (yer imi ve pasajın rengi yok).
    val renkVar = bolum == DefterBolumu.NOTLAR || bolum == DefterBolumu.VURGULAR
    val suzgecBos = state.defterSuzgec.bos(renkVar)
    val hepsi: List<Defter.Kayit> = when {
        d !is DefterDurumu.Hazir -> emptyList()
        bolum == DefterBolumu.NOTLAR -> d.notlar
        bolum == DefterBolumu.VURGULAR -> d.vurgular
        bolum == DefterBolumu.YER_IMLERI -> d.yerImleri
        else -> d.pasajlar
    }

    when (d) {
        DefterDurumu.Yukleniyor -> {
            Text("Yükleniyor…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return
        }
        is DefterDurumu.Hata -> {
            Text(d.mesaj, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
            return
        }
        is DefterDurumu.Hazir -> Unit
    }
    hata?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
    bilgi?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = extra.accent) }
    // Dışa aktarma bütün Defterim'i de kapsar; bu bölüm boş olsa da diğerlerinde kayıt varsa görünür.
    if (d is DefterDurumu.Hazir && (d.vurgular.size + d.yerImleri.size + d.pasajlar.size) > 0) {
        TextButton(onClick = { aktarma = true }) { Text("Dışa aktar") }
    }
    if (aktarma && d is DefterDurumu.Hazir) {
        // "Bu bölüm": arama ve süzgece uyan kayıtlar (Görev 4.4).
        val gorunen = state.defterSuzgec.uygula(DefterListesi.ara(hepsi, state.defterSorgu), renkVar)
        DisaAktarmaPenceresi(
            bolumAdi = bolum.label,
            bolumSayisi = gorunen.size,
            aramaVar = state.defterSorgu.isNotBlank() || !suzgecBos,
            tumSayisi = d.vurgular.size + d.yerImleri.size + d.pasajlar.size,
            onVazgec = { aktarma = false },
            onAktar = { tumu, bicim ->
                aktarma = false
                val simdi = System.currentTimeMillis()
                val bolumler = if (tumu) {
                    listOf(
                        DefterAktarimi.Bolum("Vurgular ve notlar", d.vurgular),
                        DefterAktarimi.Bolum("Yer İmleri", d.yerImleri),
                        DefterAktarimi.Bolum("Pasajlar", d.pasajlar),
                    )
                } else {
                    listOf(DefterAktarimi.Bolum(bolum.label, gorunen))
                }
                bekleyenAktarim = DefterAktarimi.yaz(bolumler, bicim, simdi)
                hata = null
                bilgi = null
                val pencere = if (bicim == DefterAktarimi.Bicim.MARKDOWN) markdownPenceresi else metinPenceresi
                pencere.launch(DefterAktarimi.dosyaAdi(bicim, simdi))
            },
        )
    }
    if (hepsi.isEmpty()) {
        Text(
            when (bolum) {
                DefterBolumu.NOTLAR -> "Henüz not yok. Okurken bir vurguya dokunup not yazınca burada görünür."
                DefterBolumu.VURGULAR -> "Henüz vurgu yok. Okurken metni seçip bir renge dokununca burada görünür."
                DefterBolumu.PASAJLAR -> "Henüz pasaj yok. Araştır'da bir sonucun yanındaki kaydet düğmesine dokununca burada görünür."
                else -> "Henüz yer imi yok. Okurken üstteki yer imi düğmesine dokununca burada görünür."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    MehazSearchField(
        value = state.defterSorgu,
        onValueChange = { state.defterSorgu = it },
        placeholder = "${bolum.label} içinde ara",
        onSearch = {},
        onClear = { state.defterSorgu = "" },
        height = 48.dp,
    )
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DefterSirasi.entries.forEach { sira ->
            KucukSecim(sira.label, selected = state.defterSira == sira, onClick = { state.defterSira = sira })
        }
        Spacer(Modifier.weight(1f))
        // Arama veya süzgeç varken gizli: "Tümünü sil" yalnız görünenleri değil bölümün hepsini siler.
        if (tur != null && state.defterSorgu.isBlank() && suzgecBos) {
            TextButton(
                onClick = { silme = tumSilme(tur, hepsi.size) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Tümünü sil") }
        }
    }

    // Süzgeç (Görev 4.4): eser, tarih, renk; arama ve sıralamayla birlikte.
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { state.defterSuzgecAcik = !state.defterSuzgecAcik }) {
            Text((if (state.defterSuzgecAcik) "Süzgeç ▴" else "Süzgeç ▾") + if (suzgecBos) "" else " · açık")
        }
        Spacer(Modifier.weight(1f))
        if (!suzgecBos) TextButton(onClick = { state.defterSuzgec = DefterSuzgeci() }) { Text("Süzgeci kaldır") }
    }
    if (state.defterSuzgecAcik) {
        DefterSuzgecBolumu(state.defterSuzgec, hepsi, renkVar, onChange = { state.defterSuzgec = it })
    }

    val aranan = DefterListesi.ara(hepsi, state.defterSorgu)
    val kayitlar = state.defterSuzgec.uygula(aranan, renkVar)
    if (!suzgecBos || state.defterSorgu.isNotBlank()) {
        Text(
            "${kayitlar.size} / ${hepsi.size} kayıt",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (kayitlar.isEmpty()) {
        Text(
            if (aranan.isNotEmpty() && !suzgecBos) "Süzgece uyan kayıt yok." else "Sonuç yok.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else when (state.defterSira) {
        DefterSirasi.EN_YENI -> DefterListesi.enYeni(kayitlar).forEach { k ->
            DefterKarti(k, bolum, eserAdiyla = true, onOpen = { onOpenKayit(k) }, onSil = { tur?.let { silme = tekSilme(it, k) } })
        }
        DefterSirasi.ESERE_GORE -> DefterListesi.esereGore(kayitlar).forEach { (_, liste) ->
            val ilk = liste.first()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = MehazTokens.Space.S.dp),
            ) {
                MehazCover(
                    title = DefterListesi.kitapAdi(ilk),
                    author = ilk.muellif.orEmpty(),
                    volume = null,
                    categoryColor = dalRengi(ilk.dal),
                    showText = false,
                    modifier = Modifier.width(28.dp),
                )
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                Column(Modifier.weight(1f)) {
                    Text(DefterListesi.kitapAdi(ilk), style = MaterialTheme.typography.titleSmall)
                    Text(
                        listOfNotNull(ilk.muellif?.takeIf { it.isNotBlank() }, "${liste.size} kayıt").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            liste.forEach { k ->
                DefterKarti(k, bolum, eserAdiyla = false, onOpen = { onOpenKayit(k) }, onSil = { tur?.let { silme = tekSilme(it, k) } })
            }
        }
    }

    silme?.let { s ->
        AlertDialog(
            onDismissRequest = { if (!siliniyor) silme = null },
            title = { Text(s.baslik) },
            text = { Text(s.aciklama) },
            confirmButton = {
                TextButton(
                    enabled = !siliniyor,
                    onClick = {
                        siliniyor = true
                        hata = null
                        s.yap(context) { sonuc ->
                            siliniyor = false
                            silme = null
                            hata = sonuc
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(if (siliniyor) "Siliniyor…" else s.onay) }
            },
            dismissButton = {
                TextButton(enabled = !siliniyor, onClick = { silme = null }) { Text("Vazgeç") }
            },
        )
    }
}

/** Dışa aktarma seçimi: bu bölüm (görünen kayıtlar) veya tüm Defterim; Metin veya Markdown. */
@Composable
private fun DisaAktarmaPenceresi(
    bolumAdi: String,
    bolumSayisi: Int,
    aramaVar: Boolean,
    tumSayisi: Int,
    onVazgec: () -> Unit,
    onAktar: (tumu: Boolean, bicim: DefterAktarimi.Bicim) -> Unit,
) {
    var tumu by remember { mutableStateOf(bolumSayisi == 0) }
    var bicim by remember { mutableStateOf(DefterAktarimi.Bicim.METIN) }
    AlertDialog(
        onDismissRequest = onVazgec,
        title = { Text("Dışa aktar") },
        text = {
            Column(Modifier.selectableGroup()) {
                Text("Ne aktarılsın?", style = MaterialTheme.typography.titleSmall)
                SecimSatiri(
                    "Bu bölüm: $bolumAdi ($bolumSayisi kayıt${if (aramaVar) ", arama ve süzgece uyanlar" else ""})",
                    secili = !tumu,
                    etkin = bolumSayisi > 0,
                ) { tumu = false }
                SecimSatiri("Tüm Defterim ($tumSayisi kayıt)", secili = tumu, etkin = true) { tumu = true }
                Spacer(Modifier.height(MehazTokens.Space.M.dp))
                Text("Biçim", style = MaterialTheme.typography.titleSmall)
                DefterAktarimi.Bicim.entries.forEach { b ->
                    SecimSatiri(b.label + " (.${b.uzanti})", secili = bicim == b, etkin = true) { bicim = b }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onAktar(tumu, bicim) }) { Text("Dosyaya kaydet") } },
        dismissButton = { TextButton(onClick = onVazgec) { Text("Vazgeç") } },
    )
}

@Composable
private fun SecimSatiri(metin: String, secili: Boolean, etkin: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .selectable(selected = secili, enabled = etkin, role = Role.RadioButton, onClick = onClick),
    ) {
        RadioButton(selected = secili, onClick = null, enabled = etkin)
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Text(
            metin,
            style = MaterialTheme.typography.bodyMedium,
            color = if (etkin) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DefterKarti(k: Defter.Kayit, bolum: DefterBolumu, eserAdiyla: Boolean, onOpen: () -> Unit, onSil: () -> Unit) {
    val extra = LocalMehazColors.current
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.S.dp, top = MehazTokens.Space.M.dp)) {
            Box(Modifier.padding(end = MehazTokens.Space.S.dp)) {
                when (bolum) {
                    DefterBolumu.NOTLAR -> Column {
                        SolSeritli(extra.border) {
                            Text(
                                "“${k.alinti}”",
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                            )
                        }
                        Spacer(Modifier.height(MehazTokens.Space.S.dp))
                        Text(k.not, style = MaterialTheme.typography.bodyLarge)
                    }
                    DefterBolumu.VURGULAR -> SolSeritli(vurguRengi(k.renk)) {
                        Column {
                            Text(k.alinti, style = MaterialTheme.typography.bodyLarge, maxLines = 8)
                            if (k.not.isNotBlank()) {
                                Text(
                                    "Not: ${k.not}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                    DefterBolumu.PASAJLAR -> SolSeritli(extra.accent) {
                        Text(
                            androidx.compose.ui.text.buildAnnotatedString {
                                append(k.alinti)
                                k.isaretler.forEach { v ->
                                    addStyle(androidx.compose.ui.text.SpanStyle(background = extra.accent.copy(alpha = 0.30f)), v.first, v.last + 1)
                                }
                            },
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content),
                            maxLines = 8,
                        )
                    }
                    else -> Text(k.bolum?.takeIf { it.isNotBlank() } ?: "Sayfa ${k.sayfa}", style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (k.konumBelirsiz) {
                Text(
                    "Konum belirsiz: kitabın metni veya sayfası değişmiş. Kayıt korunuyor; sayfa yaklaşık yerde açılır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = MehazTokens.Space.S.dp, end = MehazTokens.Space.S.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    DefterListesi.altSatir(k, eserAdiyla),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onSil,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(if (bolum == DefterBolumu.NOTLAR) "Notu sil" else "Sil") }
            }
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
    KitapEkleBolumu()
    YedekKarti()
    DepolamaKarti()
}

private fun veritabaniMotoru(): String = runCatching {
    val fts5 = if (Veritabani.derlemeAyariVar("ENABLE_FTS5")) "FTS5 açık" else "FTS5 yok"
    "Veritabanı: SQLite ${Veritabani.motorSurumu} · $fts5"
}.getOrElse { "Veritabanı motoru yüklenemedi" }

/** Hakkında: Kur'an metni yüklüyse Tanzil kaynak ve lisans bildirimi (HIFZ.md §1; metnin kendi telif bloğu). */
@Composable
private fun KuranMetniBildirimi() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { KuranMetniIsi.yenile(context) }
    val baski = KuranMetniIsi.baski ?: return
    var acik by rememberSaveable { mutableStateOf(false) }
    SectionTitle("Kur'an metni")
    CardColumn {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = if (acik) "Bildirimi gizle" else "Bildirimin tamamı") { acik = !acik }
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
        ) {
            Text(baski.baslik, style = MaterialTheme.typography.bodyLarge)
            Text(
                "Kaynak: Tanzil Project (tanzil.net) · CC BY 3.0 · Metin değiştirilmeden gösterilir. " +
                    "Güncellemeler için tanzil.net/updates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (acik) {
                Text(
                    baski.lisansBildirimi,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = MehazTokens.Space.S.dp),
                )
            } else {
                Text("Bildirimin tamamı ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
