package tr.mehaz.app

import tr.mehaz.app.kutuphane.Kitaplar
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import tr.mehaz.app.core.designsystem.MehazMenuAyraci
import tr.mehaz.app.core.designsystem.MehazMenuOgesi
import tr.mehaz.app.core.designsystem.MehazMenu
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import tr.mehaz.app.core.designsystem.MehazPencere

/**
 * Ayarlar sekmesinin sayfaları (4.3.1, K107): kökte beş konu (Görünüm, Yapay zekâ, Kitaplar, Veriler, Hakkında); diğerleri bunların
 * alt sayfasıdır. Yeni ayar bu konulardan birine girer, kök uzamaz; aynı iş iki sayfada bulunmaz.
 */
enum class MenuSayfa(val title: String) {
    GORUNUM("Görünüm"),
    YAPAY_ZEKA("Yapay zekâ"),
    SAGLAYICI_EKLE("Sağlayıcı ekle"),
    MODEL_BUL("Model bul"),
    /** Başlığı sağlayıcının adıdır ([MenuState.saglayici]). */
    SAGLAYICI("Sağlayıcı"),
    KITAPLAR("Kitaplar"),
    HUGGING_FACE("Hugging Face"),
    YAZI_TANIMA("Yazı tanıma"),
    VERILER("Veriler"),
    YEDEKLEME("Yedekleme"),
    ORIJINALLER("Orijinaller"),
    TEMIZLIK("Temizlik"),
    HAKKINDA("Hakkında"),
    BAKIM("Bakım"),
    KAYITLAR("Kayıtlar"),
    GIZLILIK("Gizlilik"),
    LISANSLAR("Lisanslar"),
}

@Stable
class MenuState {
    /** Açık sayfaların yığını (K60: geri ok ve geri hareketi bir önceki sayfaya döner). */
    private val yigin = mutableStateListOf<MenuSayfa>()
    val sayfa: MenuSayfa? get() = yigin.lastOrNull()
    fun git(s: MenuSayfa) { if (sayfa != s) yigin.add(s) }
    /** Sağlayıcının sayfası; ekleme listesinden gelindiyse geri, listeye değil Yapay zekâ'ya döner. */
    fun saglayiciAc(kimlik: String) { if (sayfa == MenuSayfa.SAGLAYICI_EKLE) geri(); saglayici = kimlik; git(MenuSayfa.SAGLAYICI) }
    fun geri() { if (yigin.isNotEmpty()) yigin.removeAt(yigin.lastIndex) }
    fun sifirla() = yigin.clear()
    /** [MenuSayfa.SAGLAYICI] sayfasında açık olan sağlayıcı. */
    var saglayici by mutableStateOf("")

    var defterBolumu by mutableStateOf(DefterBolumu.NOTLAR)
    var defterAraAcik by mutableStateOf(false)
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
                    ArrayList(z.eserler), z.tarih.name, z.bas, z.son, ArrayList(z.renkler), ArrayList(z.etiketler), s.saglayici, s.defterAraAcik,
                )
            },
            restore = { l ->
                fun metinler(i: Int) = (l[i] as List<*>).filterIsInstance<String>()
                MenuState().apply {
                    yigin += metinler(0).mapNotNull { ad -> MenuSayfa.entries.firstOrNull { it.name == ad } }
                    defterBolumu = DefterBolumu.valueOf(l[1] as String); defterSorgu = l[2] as String; defterSira = DefterSirasi.valueOf(l[3] as String)
                    defterSuzgecAcik = l[4] as Boolean
                    defterSuzgec = DefterSuzgeci(metinler(5).toSet(), DefterTarihi.valueOf(l[6] as String), l[7] as Long?, l[8] as Long?, (l[9] as List<*>).filterIsInstance<Int>().toSet(), metinler(10).toSet())
                    saglayici = l[11] as String
                    defterAraAcik = l[12] as Boolean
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
    val context = LocalContext.current
    val sayfa = state.sayfa
    val ac: (MenuSayfa) -> Unit = { state.git(it) }
    ScreenColumn(padding, ust = {
        if (sayfa == null) ScreenTitle("Ayarlar")
        else SubpageHeader(if (sayfa == MenuSayfa.SAGLAYICI) tr.mehaz.app.yz.YzAyari.saglayici(context, state.saglayici).ad else sayfa.title, onBack = { state.geri() })
    }) {
        if (sayfa == null) {
            AyarlarKok(theme, ac)
            return@ScreenColumn
        }
        when (sayfa) {
            MenuSayfa.GORUNUM -> GorunumSayfasi(theme, onThemeChange, glassUserEnabled, onGlassUserEnabledChange, glassExplanation)
            MenuSayfa.YAPAY_ZEKA -> YzSayfasi(state::saglayiciAc, onEkle = { ac(MenuSayfa.SAGLAYICI_EKLE) }, onModelBul = { ac(MenuSayfa.MODEL_BUL) })
            MenuSayfa.SAGLAYICI_EKLE -> SaglayiciEkleSayfasi(state::saglayiciAc)
            MenuSayfa.MODEL_BUL -> ModelBulSayfasi()
            MenuSayfa.SAGLAYICI -> SaglayiciSayfasi(state.saglayici)
            MenuSayfa.KITAPLAR -> KitaplarSayfasi(ac)
            MenuSayfa.HUGGING_FACE -> KitapDeposuSayfasi()
            MenuSayfa.YAZI_TANIMA -> OkumaSayfasi()
            MenuSayfa.VERILER -> VerilerSayfasi(ac)
            MenuSayfa.YEDEKLEME -> YedekKarti()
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
    DefterimListesi(padding, state, onOpenDefterKaydi) { YedekHatirlatmaKarti(onYedek) }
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
private fun DefterimListesi(padding: PaddingValues, state: MenuState, onOpenKayit: (Defter.Kayit) -> Unit, uyari: @Composable () -> Unit) {
    val extra = LocalMehazColors.current
    val context = LocalContext.current
    var silme by remember { mutableStateOf<SilmeIstegi?>(null) }
    // Hata mesajı bölüm değişince kalkar.
    var siliniyor by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf<String?>(null) }
    var bilgi by remember { mutableStateOf<String?>(null) }
    var aktarma by remember { mutableStateOf(false) }
    var etiketlenen by remember { mutableStateOf<Defter.Kayit?>(null) }
    // Dışa aktarılacak dosyanın içi; kullanıcı dosya yerini seçince yazılır.
    var bekleyenAktarim by remember { mutableStateOf<ByteArray?>(null) }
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
                app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(metin) }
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
    val pencereler = DefterAktarimi.Bicim.entries.associateWith {
        androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument(it.mime), dosyayaYaz)
    }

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

    val yer = rememberLazyListState()
    LaunchedEffect(state.defterSuzgecAcik) { if (state.defterSuzgecAcik) yer.animateScrollToItem(0) }
    ScreenList(padding, yer = yer, ust = {
        UstSatir {
            ScreenTitle("Defterim", Modifier.weight(1f))
            if (tumSayisi > 0) {
                CamDugme(MehazIcons.search, "Ara", secili = state.defterAraAcik) {
                    state.defterAraAcik = !state.defterAraAcik
                    if (!state.defterAraAcik) state.defterSorgu = ""
                }
                DefterMenusu(
                    state, suzgecAcik = !suzgecBos, onAktar = { aktarma = true },
                    // Arama veya süzgeç varken yok: yalnız görünenleri değil bölümün hepsini siler.
                    onTumunuSil = if (tur != null && hepsi.isNotEmpty() && !arama && suzgecBos) ({ silme = tumSilme(tur, hepsi.size) }) else null,
                )
            }
        }
        if (state.defterAraAcik && tumSayisi > 0) MehazSearchField(state.defterSorgu, { state.defterSorgu = it }, "Defterimde ara", onSearch = {}, onClear = { state.defterSorgu = "" })
        if (!arama) HapSekmeler(DefterBolumu.entries.map { it to it.label }, state.defterBolumu) { state.defterBolumu = it }
    }) {
        item("ust") { Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp)) {
            uyari()
            when (d) {
                DefterDurumu.Yukleniyor -> Text("Yükleniyor…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                is DefterDurumu.Hata -> Text(d.mesaj, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                is DefterDurumu.Hazir -> Unit
            }
            hata?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            bilgi?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = extra.altinYazi) }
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
            // Süzgeç (Görev 4.4): eser, tarih, renk; arama ve sıralamayla birlikte.
            if (hepsi.isNotEmpty() && state.defterSuzgecAcik) CardColumn { DefterSuzgecBolumu(state.defterSuzgec, hepsi, renkVar, onChange = { state.defterSuzgec = it }) }
            if (hepsi.isNotEmpty() && (!suzgecBos || arama)) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (gorunen > 0) "$gorunen kayıt" else if (!suzgecBos) "Süzgece uyan kayıt yok" else "Bulunamadı",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                )
                if (!suzgecBos) TextButton(onClick = { state.defterSuzgec = DefterSuzgeci() }) { Text("Süzgeci kaldır") }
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
            bekleyenAktarim = DefterAktarimi.dosya(bolumler, bicim, simdi) { k -> Kitaplar.kitap(k.kitapId)?.let(KutuphaneListesi::kunye) ?: listOfNotNull(k.muellif, DefterListesi.kitapAdi(k)).joinToString(", ") }
            hata = null
            bilgi = null
            pencereler.getValue(bicim).launch(DefterAktarimi.dosyaAdi(bicim, simdi))
        },
    )
    etiketlenen?.let { k ->
        EtiketPenceresi(k, hazir?.let { DefterListesi.etiketler(it.vurgular + it.yerImleri + it.pasajlar).map { e -> e.second } }.orEmpty(), onKapat = { etiketlenen = null }) { adlar ->
            etiketlenen = null
            Defterim.etiketle(context, k, adlar) { hata = it }
        }
    }
    silme?.let { s ->
        MehazPencere(
            onKapat = { if (!siliniyor) silme = null },
            baslik = s.baslik,
            icerik = { Text(s.aciklama) },
            onay = {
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
            vazgec = {
                TextButton(enabled = !siliniyor, onClick = { silme = null }) { Text("Vazgeç") }
            },
        )
    }
}

/** Defterim'in ⋮ menüsü (4.3.0, K106): sıralama, süzgeç, dışa aktarma, bölümü silme. */
@Composable
private fun DefterMenusu(state: MenuState, suzgecAcik: Boolean, onAktar: () -> Unit, onTumunuSil: (() -> Unit)?) {
    var acik by remember { mutableStateOf(false) }
    Box {
        CamDugme(MehazIcons.more, "Diğer", secili = suzgecAcik) { acik = true }
        MehazMenu(acik, { acik = false }) {
            SecimOgeleri(DefterSirasi.entries.map { Secenek(it, it.label) }, state.defterSira) { acik = false; state.defterSira = it }
            MehazMenuAyraci()
            MehazMenuOgesi("Süzgeç", { acik = false; state.defterSuzgecAcik = !state.defterSuzgecAcik }, MehazIcons.filter, secili = state.defterSuzgecAcik)
            // Dışa aktarma bütün Defterim'i de kapsar; bu bölüm boş olsa da vardır.
            MehazMenuOgesi("Dışa aktar", { acik = false; onAktar() }, MehazIcons.dosya)
            if (onTumunuSil != null) {
                MehazMenuAyraci()
                MehazMenuOgesi("Tümünü sil", { acik = false; onTumunuSil() }, MehazIcons.trash, renk = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Renk süzgeci yalnız vurgu ve notlarda (yer imi ve pasajın rengi yok). */
private fun DefterBolumu.renkVar() = this == DefterBolumu.NOTLAR || this == DefterBolumu.VURGULAR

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
    var tumu by rememberSaveable { mutableStateOf(bolumSayisi == 0) }
    var bicim by rememberSaveable { mutableStateOf(DefterAktarimi.Bicim.METIN) }
    MehazPencere(
        onKapat = onVazgec,
        baslik = "Dışa aktar",
        icerik = {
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
        onay = { TextButton(onClick = { onAktar(tumu, bicim) }) { Text("Dosyaya kaydet") } },
        vazgec = { TextButton(onClick = onVazgec) { Text("Vazgeç") } },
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
    Kart {
        Column(Modifier.clickable(role = Role.Button, onClickLabel = "Kitapta aç", onClick = onOpen).padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.S.dp, top = MehazTokens.Space.M.dp)) {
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
                color = extra.altinYazi,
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
