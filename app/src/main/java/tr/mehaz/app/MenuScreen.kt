package tr.mehaz.app

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.kutuphane.DefterDurumu
import tr.mehaz.app.kutuphane.Defterim
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazCover
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.kalin

/**
 * Ayarlar sekmesinin sayfaları (3.3.1, K86): kökte Görünüm · Yapay zekâ, Arama, Okuma · Yedekleme, Depolama, Bakım ·
 * Hakkında; diğerleri bunların alt sayfasıdır. Yeni ayar bu gruplardan birine girer; aynı iş iki sayfada bulunmaz.
 */
enum class MenuSayfa(val title: String) {
    GORUNUM("Görünüm"),
    YAPAY_ZEKA("Yapay zekâ"),
    ARAMA("Arama"),
    OKUMA("Okuma"),
    YEDEKLEME("Yedekleme"),
    DEPOLAMA("Depolama"),
    ORIJINALLER("Orijinaller"),
    TEMIZLIK("Temizlik"),
    BAKIM("Bakım"),
    KAYITLAR("Kayıtlar"),
    HAKKINDA("Hakkında"),
    GIZLILIK("Gizlilik"),
    LISANSLAR("Lisanslar"),
}

@Stable
class MenuState {
    /** Açık sayfaların yığını (K60: geri ok ve geri hareketi bir önceki sayfaya döner). */
    private val yigin = mutableStateListOf<MenuSayfa>()
    val sayfa: MenuSayfa? get() = yigin.lastOrNull()
    fun git(s: MenuSayfa) { if (sayfa != s) yigin.add(s) }
    fun geri() { if (yigin.isNotEmpty()) yigin.removeAt(yigin.lastIndex) }
    fun sifirla() = yigin.clear()

    var defterBolumu by mutableStateOf(DefterBolumu.NOTLAR)
    var defterSorgu by mutableStateOf("")
    var defterSira by mutableStateOf(DefterSirasi.ESERE_GORE)

    /** Defterim süzgeci (Görev 4.4): bölümler arasında korunur. */
    var defterSuzgec by mutableStateOf(DefterSuzgeci())
    var defterSuzgecAcik by mutableStateOf(false)

    companion object {
        /** Ekran dönünce ve süreç yeniden başlayınca açık ayar sayfası ve Defterim'in hâli kalır (4.3.0). */
        val SAVER: Saver<MenuState, Any> = listSaver(
            save = { s ->
                val z = s.defterSuzgec
                listOf(
                    ArrayList(s.yigin.map { it.name }), s.defterBolumu.name, s.defterSorgu, s.defterSira.name, s.defterSuzgecAcik,
                    ArrayList(z.eserler), z.tarih.name, z.bas, z.son, ArrayList(z.renkler), ArrayList(z.etiketler),
                )
            },
            restore = { l ->
                fun metinler(i: Int) = (l[i] as List<*>).filterIsInstance<String>()
                MenuState().apply {
                    yigin += metinler(0).map(MenuSayfa::valueOf)
                    defterBolumu = DefterBolumu.valueOf(l[1] as String); defterSorgu = l[2] as String; defterSira = DefterSirasi.valueOf(l[3] as String)
                    defterSuzgecAcik = l[4] as Boolean
                    defterSuzgec = DefterSuzgeci(metinler(5).toSet(), DefterTarihi.valueOf(l[6] as String), l[7] as Long?, l[8] as Long?, (l[9] as List<*>).filterIsInstance<Int>().toSet(), metinler(10).toSet())
                }
            },
        )
    }
}

/**
 * Ayarlar sekmesi (K60): bütün ayarlar tek yerde; her alt sayfada sol üstte yuvarlak geri oku.
 */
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
) {
    ScreenColumn(padding) {
        val sayfa = state.sayfa
        val ac: (MenuSayfa) -> Unit = { state.git(it) }
        if (sayfa == null) {
            AyarlarKok(theme, ac)
            return@ScreenColumn
        }
        SubpageHeader(sayfa.title, onBack = { state.geri() })
        when (sayfa) {
            MenuSayfa.GORUNUM -> GorunumSayfasi(theme, onThemeChange, glassUserEnabled, onGlassUserEnabledChange, glassExplanation)
            MenuSayfa.YAPAY_ZEKA -> YzSayfasi()
            MenuSayfa.ARAMA -> AramaAyarSayfasi(onYapayZeka = { ac(MenuSayfa.YAPAY_ZEKA) })
            MenuSayfa.OKUMA -> OkumaSayfasi()
            MenuSayfa.YEDEKLEME -> YedekKarti()
            MenuSayfa.DEPOLAMA -> DepolamaSayfasi(ac)
            MenuSayfa.ORIJINALLER -> OrijinalDosyalarSayfasi()
            MenuSayfa.TEMIZLIK -> TemizlikSayfasi()
            MenuSayfa.BAKIM -> BakimSayfasi(versionText, ac)
            MenuSayfa.KAYITLAR -> KayitlarSayfasi()
            MenuSayfa.HAKKINDA -> HakkindaSayfasi(versionText, ac)
            MenuSayfa.GIZLILIK -> GizlilikMetni()
            MenuSayfa.LISANSLAR -> LisanslarSayfasi(onOpenLicense)
        }
    }
}

/** Defterim sekmesi (K60): okurken biriktirilen notlar, vurgular, yer imleri ve pasajlar. */
@Composable
fun DefterimScreen(padding: PaddingValues, state: MenuState, onYedek: () -> Unit, onOpenDefterKaydi: (Defter.Kayit) -> Unit) {
    DefterimListesi(padding, state, onOpenDefterKaydi) {
        ScreenTitle("Defterim")
        YedekHatirlatmaKarti(onYedek)
    }
}

internal val THEME_OPTIONS = listOf(
    AppTheme.SYSTEM to "Sistem",
    AppTheme.LIGHT to "Açık",
    AppTheme.DARK to "Koyu",
    AppTheme.SEPIA to "Sepya",
)

/** Kayıt sayıları: veritabanından (Defterim). Pasajlar Araştır sonucundan kaydedilir (Görev 4.1). */
private fun DefterBolumu.sayi(d: DefterDurumu.Hazir?): Int? = when (this) {
    DefterBolumu.NOTLAR -> d?.notlar?.size
    DefterBolumu.VURGULAR -> d?.vurgular?.size
    DefterBolumu.YER_IMLERI -> d?.yerImleri?.size
    DefterBolumu.PASAJLAR -> d?.pasajlar?.size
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
    Defterim.Silme.NOT -> SilmeIstegi("Not silinsin mi?", "Vurgu kalır.", "Notu sil") { c, s -> Defterim.sil(c, tur, k.id, s) }
    Defterim.Silme.VURGU -> SilmeIstegi(
        "Vurgu silinsin mi?",
        if (k.not.isNotBlank()) "Vurgu ve notu birlikte silinir." else "Vurgu okuyucudan da kalkar.",
        "Sil",
    ) { c, s -> Defterim.sil(c, tur, k.id, s) }
    Defterim.Silme.YER_IMI -> SilmeIstegi("Yer imi silinsin mi?", "Yer imi okuyucudan da kalkar.", "Sil") { c, s -> Defterim.sil(c, tur, k.id, s) }
    Defterim.Silme.PASAJ -> SilmeIstegi("Pasaj silinsin mi?", "Kitaptaki metin değişmez.", "Sil") { c, s -> Defterim.sil(c, tur, k.id, s) }
}

private fun tumSilme(tur: Defterim.Silme, sayi: Int): SilmeIstegi = when (tur) {
    Defterim.Silme.NOT -> SilmeIstegi(
        "Bütün notlar silinsin mi?",
        "$sayi not silinir; vurgular kalır. Önce kopya alınır.",
        "Hepsini sil",
    ) { c, s -> Defterim.tumunuSil(c, tur, s) }
    Defterim.Silme.VURGU -> SilmeIstegi(
        "Bütün vurgular silinsin mi?",
        "$sayi vurgu ve bunlara yazılmış bütün notlar silinir. Önce kopya alınır.",
        "Hepsini sil",
    ) { c, s -> Defterim.tumunuSil(c, tur, s) }
    Defterim.Silme.YER_IMI -> SilmeIstegi(
        "Bütün yer imleri silinsin mi?",
        "$sayi yer imi silinir. Önce kopya alınır.",
        "Hepsini sil",
    ) { c, s -> Defterim.tumunuSil(c, tur, s) }
    Defterim.Silme.PASAJ -> SilmeIstegi(
        "Bütün pasajlar silinsin mi?",
        "$sayi pasaj silinir. Önce kopya alınır.",
        "Hepsini sil",
    ) { c, s -> Defterim.tumunuSil(c, tur, s) }
}

@Composable
private fun DefterimListesi(padding: PaddingValues, state: MenuState, onOpenKayit: (Defter.Kayit) -> Unit, ust: @Composable () -> Unit) {
    val extra = LocalMehazColors.current
    val context = LocalContext.current
    var silme by remember { mutableStateOf<SilmeIstegi?>(null) }
    // Hata mesajı bölüm değişince kalkar.
    var siliniyor by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf<String?>(null) }
    var bilgi by remember { mutableStateOf<String?>(null) }
    var aktarma by remember { mutableStateOf(false) }
    var etiketlenen by remember { mutableStateOf<Defter.Kayit?>(null) }
    // Dışa aktarılacak metin; kullanıcı dosya yerini seçince yazılır.
    var bekleyenAktarim by remember { mutableStateOf<String?>(null) }
    val dosyayaYaz: (android.net.Uri?) -> Unit = yaz@{ uri ->
        val metin = bekleyenAktarim
        bekleyenAktarim = null
        if (uri == null) return@yaz
        if (metin == null) {
            // Dosya seçiliyken uygulama yeniden kurulduysa metin kaybolmuş olabilir; boş dosya yazılmaz.
            hata = "Dışa aktarma yarım kaldı."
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
                "Dosya yazılamadı."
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

    val d = Defterim.durum
    val hazir = d as? DefterDurumu.Hazir
    val bolum = state.defterBolumu
    LaunchedEffect(bolum) {
        hata = null
        bilgi = null
    }
    val tur = bolum.silme()
    // Arama bütün bölümlerde birden yapılır (3.5.0, K92); bölüm sekmeleri o sırada gizlenir.
    val arama = state.defterSorgu.isNotBlank()
    val renkVar = arama || bolum.renkVar()
    val suzgecBos = state.defterSuzgec.bos(renkVar)
    val hepsi: List<Defter.Kayit> = when {
        hazir == null -> emptyList()
        arama -> hazir.vurgular + hazir.yerImleri + hazir.pasajlar
        bolum == DefterBolumu.NOTLAR -> hazir.notlar
        bolum == DefterBolumu.VURGULAR -> hazir.vurgular
        bolum == DefterBolumu.YER_IMLERI -> hazir.yerImleri
        else -> hazir.pasajlar
    }
    val tumSayisi = hazir?.let { it.vurgular.size + it.yerImleri.size + it.pasajlar.size } ?: 0
    val gruplar = remember(hazir, bolum, state.defterSorgu, state.defterSuzgec) {
        if (hazir == null) emptyList()
        else (if (arama) DefterListesi.heryerde(hazir.vurgular, hazir.yerImleri, hazir.pasajlar, state.defterSorgu) else listOf(bolum to hepsi))
            .map { (b, l) -> b to state.defterSuzgec.uygula(l, b.renkVar()) }.filter { it.second.isNotEmpty() }
    }
    val gorunen = gruplar.sumOf { it.second.size }

    ScreenList(padding) {
        item("ust") { Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp)) {
            ust()
            when (d) {
                DefterDurumu.Yukleniyor -> Text("Yükleniyor…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                is DefterDurumu.Hata -> Text(d.mesaj, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                is DefterDurumu.Hazir -> Unit
            }
            hata?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            bilgi?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = extra.accent) }
            if (tumSayisi > 0) MehazSearchField(
                value = state.defterSorgu,
                onValueChange = { state.defterSorgu = it },
                placeholder = "Defterimde ara",
                onSearch = {},
                onClear = { state.defterSorgu = "" },
                height = 48.dp,
            )
            if (!arama) BolumSekmeleri(state)
            if (hazir != null && hepsi.isEmpty() && !arama) Text(
                when (bolum) {
                    DefterBolumu.NOTLAR -> "Henüz not yok"
                    DefterBolumu.VURGULAR -> "Henüz vurgu yok"
                    DefterBolumu.PASAJLAR -> "Henüz pasaj yok"
                    else -> "Henüz yer imi yok"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Dışa aktarma bütün Defterim'i de kapsar; bu bölüm boş olsa da diğerlerinde kayıt varsa görünür.
            if (tumSayisi > 0) TextButton(onClick = { aktarma = true }) { Text("Dışa aktar") }
            if (hepsi.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // K72: sıralama Claude tipi açılır menü.
                    Box {
                        var siraAcik by remember { mutableStateOf(false) }
                        TextButton(onClick = { siraAcik = true }) {
                            Icon(painterResource(MehazIcons.sort), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(MehazTokens.Space.S.dp))
                            Text(state.defterSira.label)
                        }
                        SecimMenusu(siraAcik, { siraAcik = false }, DefterSirasi.entries.map { Secenek(it, it.label) }, state.defterSira, { state.defterSira = it })
                    }
                    Spacer(Modifier.weight(1f))
                    // Arama veya süzgeç varken gizli: "Tümünü sil" yalnız görünenleri değil bölümün hepsini siler.
                    if (tur != null && !arama && suzgecBos) {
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
                if (state.defterSuzgecAcik) DefterSuzgecBolumu(state.defterSuzgec, hepsi, renkVar, onChange = { state.defterSuzgec = it })
                if (!suzgecBos || arama) Text(
                    if (gorunen > 0) "$gorunen kayıt" else if (!suzgecBos) "Süzgece uyan kayıt yok." else "Bulunamadı.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } }
        for ((b, l) in gruplar) {
            if (arama) item("b-${b.name}") { SectionTitle("${b.label} · ${l.size}") }
            val sil: (Defter.Kayit) -> Unit = { k -> b.silme()?.let { silme = tekSilme(it, k) } }
            when (state.defterSira) {
                DefterSirasi.EN_YENI -> items(DefterListesi.enYeni(l), key = { "${b.name}-${it.id}" }) { k -> DefterKarti(k, b, eserAdiyla = true, onOpen = { onOpenKayit(k) }, onEtiket = { etiketlenen = k }, onSil = { sil(k) }) }
                DefterSirasi.ESERE_GORE -> for ((kitap, liste) in DefterListesi.esereGore(l)) {
                    item("${b.name}-kitap-$kitap") { EserBasligi(liste) }
                    items(liste, key = { "${b.name}-${it.id}" }) { k -> DefterKarti(k, b, eserAdiyla = false, onOpen = { onOpenKayit(k) }, onEtiket = { etiketlenen = k }, onSil = { sil(k) }) }
                }
            }
        }
    }

    if (aktarma && hazir != null) DisaAktarmaPenceresi(
        // "Bu bölüm": arama ve süzgece uyan kayıtlar (Görev 4.4).
        bolumAdi = if (arama) "Bulunanlar" else bolum.label,
        bolumSayisi = gorunen,
        aramaVar = !arama && !suzgecBos,
        tumSayisi = tumSayisi,
        onVazgec = { aktarma = false },
        onAktar = { tumu, bicim ->
            aktarma = false
            val simdi = System.currentTimeMillis()
            val bolumler = if (tumu) {
                listOf(
                    DefterAktarimi.Bolum("Vurgular ve notlar", hazir.vurgular),
                    DefterAktarimi.Bolum("Yer İmleri", hazir.yerImleri),
                    DefterAktarimi.Bolum("Pasajlar", hazir.pasajlar),
                )
            } else {
                gruplar.map { (b, l) -> DefterAktarimi.Bolum(b.label, l) }
            }
            bekleyenAktarim = DefterAktarimi.yaz(bolumler, bicim, simdi)
            hata = null
            bilgi = null
            val pencere = if (bicim == DefterAktarimi.Bicim.MARKDOWN) markdownPenceresi else metinPenceresi
            pencere.launch(DefterAktarimi.dosyaAdi(bicim, simdi))
        },
    )
    etiketlenen?.let { k ->
        EtiketPenceresi(k, hazir?.let { DefterListesi.etiketler(it.vurgular + it.yerImleri + it.pasajlar).map { e -> e.second } }.orEmpty(), onKapat = { etiketlenen = null }) { adlar ->
            etiketlenen = null
            Defterim.etiketle(context, k, adlar) { hata = it }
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

/** Renk süzgeci yalnız vurgu ve notlarda (yer imi ve pasajın rengi yok). */
private fun DefterBolumu.renkVar() = this == DefterBolumu.NOTLAR || this == DefterBolumu.VURGULAR

@Composable
private fun BolumSekmeleri(state: MenuState) {
    val extra = LocalMehazColors.current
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
                        style = MaterialTheme.typography.labelLarge.kalin().copy(color = MaterialTheme.colorScheme.onSurface),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                    )
                }
            }
        }
    }
}

@Composable
private fun EserBasligi(liste: List<Defter.Kayit>) {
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
private fun DefterKarti(k: Defter.Kayit, bolum: DefterBolumu, eserAdiyla: Boolean, onOpen: () -> Unit, onEtiket: () -> Unit, onSil: () -> Unit) {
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
            if (k.ocrKontrolsuz) {
                Text(
                    "OCR – kontrol edilmedi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = MehazTokens.Space.S.dp),
                )
            }
            if (k.konumBelirsiz) {
                Text(
                    "Yeri yaklaşık: metin değişmiş",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = MehazTokens.Space.S.dp, end = MehazTokens.Space.S.dp),
                )
            }
            if (k.etiketler.isNotEmpty()) Text(
                k.etiketler.joinToString("  ") { "#$it" },
                style = MaterialTheme.typography.labelLarge,
                color = extra.accent,
                modifier = Modifier.padding(top = MehazTokens.Space.S.dp, end = MehazTokens.Space.S.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    DefterListesi.altSatir(k, eserAdiyla),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onEtiket) { Text("Etiket") }
                TextButton(
                    onClick = onSil,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(if (bolum == DefterBolumu.NOTLAR) "Notu sil" else "Sil") }
            }
        }
    }
}
