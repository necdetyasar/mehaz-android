package tr.mehaz.app

import tr.mehaz.app.ag.YalnizWifi
import tr.mehaz.app.core.designsystem.MehazMenuOgesi
import tr.mehaz.app.core.designsystem.MehazMenu
import androidx.compose.ui.layout.layout
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.dizin.Dizinler
import tr.mehaz.app.sor.Hazirlayici
import tr.mehaz.app.sor.HazirlikDurumu
import tr.mehaz.app.core.database.kitap.KitapSonucu
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.DizinDurumu
import tr.mehaz.app.kutuphane.KitapDeposu
import tr.mehaz.app.yz.SaglayiciHali
import tr.mehaz.app.yz.YapayZeka
import tr.mehaz.app.kutuphane.PilKisiti
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.kutuphane.YedekHatirlatma
import tr.mehaz.app.kutuphane.Sistem.mb
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/*
 * Ayarlar düzeni (K72; 4.3.0, K106): her grup tek kart, satırlar arasında içeriden başlayan ince çizgi; simgeler ince çizgili ve
 * tek renk; değer sağda gri. Seçenekler satırın hizasında açılan cam menüyle seçilir, seçili olan ✓ işaretlidir.
 */

/** Grup başlığı: küçük, gri. */
@Composable
internal fun AyarBasligi(metin: String) {
    Text(
        metin,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = MehazTokens.Space.S.dp, top = MehazTokens.Space.S.dp)
            .semantics { heading() },
    )
}

/** Ayar grubu: tek kart. */
@Composable
internal fun AyarGrubu(vararg satirlar: @Composable () -> Unit) = AyarGrubuListe(satirlar.asList()) { it() }

/** Liste için: aynı grup biçimi, satırlar bir listeden. */
@Composable
internal fun <T> AyarGrubuListe(ogeler: List<T>, satir: @Composable (T) -> Unit) {
    if (ogeler.isNotEmpty()) Kart {
        Column {
            ogeler.forEachIndexed { i, o ->
                if (i > 0) KartAyraci()
                satir(o)
            }
        }
    }
}

/** Uzun liste için: aynı grup biçimi, yalnız görünen satırlar çizilir (3.5.0, K92). */
internal fun <T> androidx.compose.foundation.lazy.LazyListScope.ayarGrubu(ogeler: List<T>, anahtar: (T) -> Any, satir: @Composable (T) -> Unit) {
    items(ogeler.size, key = { anahtar(ogeler[it]) }) { i ->
        KartParcasi(i == 0, i == ogeler.lastIndex, if (i > 0) Modifier.bitisik() else Modifier) {
            Column {
                if (i > 0) KartAyraci()
                satir(ogeler[i])
            }
        }
    }
}

/** Listenin öğeler arasına koyduğu boşluğu kapatır: satır bir öncekine bitişir. */
private fun Modifier.bitisik(): Modifier = layout { m, k ->
    val p = m.measure(k)
    val bosluk = MehazTokens.Layout.CARD_GAP.dp.roundToPx()
    layout(p.width, (p.height - bosluk).coerceAtLeast(0)) { p.place(0, -bosluk) }
}

/**
 * Ayar satırı: solda ince çizgili simge (temanın yazı rengi), başlık, altında gri değer ya da açıklama; sağda gri
 * [deger] ya da [sag]. Alt yazı yalnız durum gösterir, açıklama yazılmaz (3.3.1, K86).
 */
@Composable
internal fun AyarSatiri(
    @DrawableRes icon: Int?,
    baslik: String,
    alt: String? = null,
    deger: String? = null,
    altRenk: Color? = null,
    onClick: (() -> Unit)? = null,
    /** Başka sayfa açan satır: en sağda ›. */
    ileri: Boolean = false,
    /** Uzun ad tek satırda kesilir (model adları). */
    tekSatir: Boolean = false,
    sag: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.M.dp),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(MehazTokens.Space.L.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(baslik, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = if (tekSatir) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
            if (!alt.isNullOrBlank()) {
                Text(alt, style = MaterialTheme.typography.bodyMedium, color = altRenk ?: MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (deger != null) {
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            Text(deger, style = MaterialTheme.typography.bodyMedium, color = altRenk ?: MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (sag != null) {
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            sag()
        }
        if (ileri) {
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            Icon(painterResource(MehazIcons.chevronRight), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

/** Etiket solda, değer sağda gri (Cihaz bilgileri gibi). */
@Composable
internal fun DegerSatiri(etiket: String, deger: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.S.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(etiket, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Text(deger, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** Açılır menüde bir seçenek; [icon] isteğe bağlı (solda). */
internal data class Secenek<T>(val deger: T, val ad: String, @DrawableRes val icon: Int? = null, val aciklama: String? = null)

/** Bütün seçim menüleri: cam kutu, seçili satır ✓ işaretli. */
@Composable
internal fun <T> SecimMenusu(acik: Boolean, onKapat: () -> Unit, secenekler: List<Secenek<T>>, secili: T, onSec: (T) -> Unit) =
    MehazMenu(acik, onKapat) { SecimOgeleri(secenekler, secili) { onKapat(); onSec(it) } }

/** Menünün içinde bir seçim grubu. */
@Composable
internal fun <T> SecimOgeleri(secenekler: List<Secenek<T>>, secili: T, onSec: (T) -> Unit) =
    secenekler.forEach { s -> MehazMenuOgesi(s.ad, { onSec(s.deger) }, s.icon, secili = s.deger == secili, aciklama = s.aciklama) }

/** Açılır seçim satırı: başlık ve altında seçili değer; dokununca menü satırın altında açılır. */
@Composable
internal fun <T> AcilirSecim(
    baslik: String,
    secili: T,
    secenekler: List<Secenek<T>>,
    onSec: (T) -> Unit,
    @DrawableRes icon: Int? = null,
    etkin: Boolean = true,
) {
    var acik by remember { mutableStateOf(false) }
    Box {
        AyarSatiri(
            icon = icon,
            baslik = baslik,
            alt = secenekler.firstOrNull { it.deger == secili }?.ad,
            onClick = if (etkin) ({ acik = true }) else null,
        )
        SecimMenusu(acik, { acik = false }, secenekler, secili, onSec)
    }
}

// ───────────────────────────── Kök ─────────────────────────────

/**
 * Ayarlar'ın kökü (4.3.1, K107): beş konu, sağda o anki değer. Günlük işler kendi sekmesindedir; burada yalnız ayar durur ve hiçbir iş
 * iki yerde bulunmaz. İlgi isteyen bir şey varsa en üstte kırmızı satır olarak görünür.
 */
@Composable
internal fun AyarlarKok(tema: AppTheme, onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        Sistem.yenile(context)
    }
    val sorun = Sistem.sorunSayisi
    val hata = MaterialTheme.colorScheme.error
    @Composable fun satir(@DrawableRes icon: Int, s: MenuSayfa, deger: String?, renk: Color? = null) =
        AyarSatiri(icon, s.title, deger = deger, altRenk = renk, onClick = { onAc(s) }, ileri = true)
    val kisit = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState().value.let { remember(it) { PilKisiti.isVar(context) } }
    AyarGrubu(
        *listOfNotNull<@Composable () -> Unit>(
            if (sorun > 0) ({ satir(MehazIcons.pulse, MenuSayfa.BAKIM, "$sorun sorun", hata) }) else null,
            if (kisit) ({ AyarSatiri(MehazIcons.pulse, "Pil kısıtı", deger = "Var", altRenk = hata, onClick = { PilKisiti.ac(context) }, ileri = true) }) else null,
        ).toTypedArray(),
    )
    AyarGrubu(
        { satir(MehazIcons.palette, MenuSayfa.GORUNUM, THEME_OPTIONS.first { it.first == tema }.second) },
        {
            val h = remember(YapayZeka.surum) { YapayZeka.haller(context) }
            satir(MehazIcons.research, MenuSayfa.YAPAY_ZEKA, h.firstOrNull { it.hal == SaglayiciHali.ETKIN }?.tarif?.ad ?: if (h.all { it.hal == SaglayiciHali.ANAHTAR_YOK }) "Anahtar yok" else null)
        },
        { satir(MehazIcons.library, MenuSayfa.KITAPLAR, null) },
        { satir(MehazIcons.refresh, MenuSayfa.VERILER, if (YedekHatirlatma.son(context) == null) "Yedek yok" else null, if (YedekHatirlatma.gecikti(context)) hata else null) },
        { satir(MehazIcons.info, MenuSayfa.HAKKINDA, BuildConfig.VERSION_NAME) },
    )
}

// ───────────────────────────── Görünüm ─────────────────────────────

private fun Long.renk(): Color = Color(0xFF000000L or this)

/** Renk modu kutucuğu: temanın zemini, iki yazı çizgisi ve ana renkte nokta; Sistem çapraz yarı açık yarı koyu. */
@Composable
private fun TemaKutucugu(tema: AppTheme, secili: Boolean, ad: String, onSec: () -> Unit) {
    val sekil = RoundedCornerShape(10.dp)
    val cerceve = if (secili) MaterialTheme.colorScheme.primary else LocalMehazColors.current.border
    Box(
        Modifier
            .size(width = 42.dp, height = 40.dp)
            .clip(sekil)
            .border(BorderStroke(if (secili) 2.5.dp else 1.dp, cerceve), sekil)
            .selectable(selected = secili, role = Role.RadioButton, onClick = onSec)
            .semantics { contentDescription = ad },
    ) {
        val acik = MehazTokens.light
        val koyu = when (tema) {
            AppTheme.DARK, AppTheme.SYSTEM -> MehazTokens.dark
            AppTheme.SEPIA -> MehazTokens.sepia
            AppTheme.LIGHT -> MehazTokens.light
        }
        val ilk = if (tema == AppTheme.SYSTEM) acik else koyu
        Canvas(Modifier.matchParentSize()) {
            drawRect(ilk.background.renk())
            if (tema == AppTheme.SYSTEM) {
                val p = Path().apply {
                    moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close()
                }
                drawPath(p, koyu.background.renk())
            }
            val c = size.height / 40f
            drawRoundRect(ilk.text.renk(), topLeft = androidx.compose.ui.geometry.Offset(8 * c, 9 * c), size = androidx.compose.ui.geometry.Size(22 * c, 3 * c), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2 * c))
            drawRoundRect(ilk.secondary.renk(), topLeft = androidx.compose.ui.geometry.Offset(8 * c, 15 * c), size = androidx.compose.ui.geometry.Size(15 * c, 3 * c), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2 * c))
            drawCircle(koyu.accent.renk(), radius = 4 * c, center = androidx.compose.ui.geometry.Offset(size.width - 10 * c, size.height - 10 * c))
        }
    }
}

@Composable
internal fun GorunumSayfasi(
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    glassUserEnabled: Boolean,
    onGlassUserEnabledChange: (Boolean) -> Unit,
    glassExplanation: String?,
) {
    val context = LocalContext.current
    AyarGrubu(
        {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.M.dp),
            ) {
                Text("Renk modu", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    listOf(AppTheme.LIGHT, AppTheme.DARK, AppTheme.SEPIA, AppTheme.SYSTEM).forEach { t ->
                        TemaKutucugu(t, t == theme, THEME_OPTIONS.first { it.first == t }.second) { onThemeChange(t) }
                    }
                }
            }
        },
        {
            AcilirSecim(
                "Yazı tipi",
                ArayuzAyari.yaziTipi,
                listOf(
                    Secenek(YaziTipi.VARSAYILAN, "Varsayılan", aciklama = "Google Sans"),
                    Secenek(YaziTipi.SISTEM, "Sistem"),
                ),
                { ArayuzAyari.yaziTipiYap(context, it) },
            )
        },
    )
    AyarGrubu(
        {
            AcilirSecim(
                "Yazı boyutu",
                ArayuzAyari.olcek,
                YaziOlcegi.SECENEKLER.map { (y, ad) -> Secenek(y, ad) },
                { ArayuzAyari.olcekYap(context, it) },
            )
        },
        {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .toggleable(value = glassUserEnabled, role = Role.Switch, onValueChange = onGlassUserEnabledChange)
                    .padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.M.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Cam efekti", style = MaterialTheme.typography.bodyLarge)
                    if (glassExplanation != null) {
                        Text(glassExplanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                AnahtarDugmesi("Cam efekti", glassUserEnabled, null)
            }
        },
    )

    AyarGrubu(
        {
            AcilirSecim(
                "Hareketi azalt",
                ArayuzAyari.hareket,
                HareketAyari.entries.map { Secenek(it, it.label) },
                { ArayuzAyari.hareketYap(context, it) },
            )
        },
    )

}

// ───────────────────────────── Kitaplar ─────────────────────────────

/** Ayarlar › Kitaplar (4.3.1, K107): kitabın geldiği yer, taranmış sayfanın okunması, kelime dizini, indirme. */
@Composable
internal fun KitaplarSayfasi(onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        Dizinler.baslat(context)
    }
    AyarGrubu(
        {
            val bagli = remember(KitapDeposu.surum) { KitapDeposu.bagli(context) }
            AyarSatiri(MehazIcons.indir, MenuSayfa.HUGGING_FACE.title, deger = if (bagli) "Bağlı" else "Bağlı değil", onClick = { onAc(MenuSayfa.HUGGING_FACE) }, ileri = true)
        },
        {
            val nuqta = remember { tr.mehaz.app.kutuphane.NuqtaMotoru.kurulu(context) != null && tr.mehaz.app.kutuphane.OcrAyarlari.aktif(context) }
            AyarSatiri(MehazIcons.fotograf, MenuSayfa.YAZI_TANIMA.title, deger = if (nuqta) "Nuqta" else null, onClick = { onAc(MenuSayfa.YAZI_TANIMA) }, ileri = true)
        },
        { KelimeDizini() },
    )
    AyarBasligi("İndirme")
    AyarGrubu({
        var wifi by remember { mutableStateOf(YalnizWifi.acik(context)) }
        val degis = { yeni: Boolean -> wifi = yeni; YalnizWifi.yap(context, yeni) }
        AyarSatiri(MehazIcons.indir, "Yalnız Wi-Fi", onClick = { degis(!wifi) }, sag = { AnahtarDugmesi("Yalnız Wi-Fi", wifi, degis) })
    })
}

/** Bul'un kelime dizini: sayfa sayısı, sürerken ilerleme. */
@Composable
private fun KelimeDizini() {
    val d = tr.mehaz.app.kutuphane.AramaDizinleyici.durum
    Column {
        AyarSatiri(
            MehazIcons.search, "Kelime dizini",
            when (d) {
                is DizinDurumu.Hazir -> "${sayiYaz(d.toplamSayfa)} sayfa"
                is DizinDurumu.Hazirlaniyor -> "${sayiYaz(d.hazirSayfa)} / ${sayiYaz(d.toplamSayfa)} sayfa"
                is DizinDurumu.YerYok -> "Yer yetmiyor"
                is DizinDurumu.Hata -> "Durdu"
                DizinDurumu.Bilinmiyor -> null
            },
            altRenk = if (d is DizinDurumu.YerYok || d is DizinDurumu.Hata) MaterialTheme.colorScheme.error else null,
            sag = when (d) {
                is DizinDurumu.Hazir -> ({ Icon(painterResource(MehazIcons.check), contentDescription = "Hazır", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) })
                is DizinDurumu.Hazirlaniyor -> ({ PilIsisi() })
                else -> null
            },
        )
        if (d is DizinDurumu.Hazirlaniyor) {
            DuzCubuk(
                d.hazirSayfa.toFloat() / d.toplamSayfa.coerceAtLeast(1),
                Modifier.padding(start = 60.dp, end = MehazTokens.Space.XL.dp, bottom = MehazTokens.Space.M.dp),
            )
        }
    }
}

/** Sor hazırlığının satırı (Ayarlar › Yapay zekâ): yüzde, bekleme sebebi, Durdur / Devam. */
@Composable
internal fun HazirlikSatiri(d: HazirlikDurumu) {
    val context = LocalContext.current
    val durdur: @Composable () -> Unit = { TextButton(onClick = { Hazirlayici.durdur(context) }) { Text("Durdur") } }
    @Composable fun satir(alt: String, sag: (@Composable () -> Unit)? = null) = AyarSatiri(MehazIcons.pulse, "İyileştirme", alt = alt, sag = sag)
    when (d) {
        HazirlikDurumu.Yok -> Unit
        is HazirlikDurumu.Suruyor -> satir(Dizinler.iyilestirme(d.hazir, d.toplam, ""), durdur)
        is HazirlikDurumu.Bekliyor -> satir(Dizinler.iyilestirme(d.hazir, d.toplam, d.sebep), durdur)
        is HazirlikDurumu.Durduruldu -> satir(Dizinler.iyilestirme(d.hazir, d.toplam, "Durdu")) { TextButton(onClick = { Hazirlayici.surdur(context) }) { Text("Devam") } }
        is HazirlikDurumu.Hazir -> satir("${sayiYaz(d.sayfa)} sayfa") {
            Icon(painterResource(MehazIcons.check), contentDescription = "Hazır", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

// ───────────────────────────── Veriler ─────────────────────────────

private data class Dilim(val ad: String, val bayt: Long, val renk: Color)

/** Ayarlar › Veriler (4.3.1, K107): yedekleme; uygulamanın kapladığı bütün yer (gerçek ölçüm), orijinaller, temizlik. */
@Composable
internal fun VerilerSayfasi(onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val o = ozet?.depolama
    val ekstra = LocalMehazColors.current
    val renkler = MaterialTheme.colorScheme

    AyarGrubu({
        AyarSatiri(
            MehazIcons.refresh, MenuSayfa.YEDEKLEME.title, deger = YedekHatirlatma.kisa(context),
            altRenk = if (YedekHatirlatma.gecikti(context)) renkler.error else null, onClick = { onAc(MenuSayfa.YEDEKLEME) }, ileri = true,
        )
    })
    AyarBasligi("Alan")
    val temizlenebilir = ozet?.kategoriler?.filter { it.varsayilan }?.sumOf { it.bayt } ?: 0L
    AyarGrubu(
        {
            Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.L.dp)) {
                if (o == null) {
                    Text("Ölçülüyor…", style = MaterialTheme.typography.titleLarge)
                } else {
                    // Renkler temanın kendi tonlarından: ana renk, altın, yeşil, kenarlık.
                    val dilimler = listOf(
                        Dilim("Kitaplar", o.kitaplar, ekstra.accent),
                        Dilim("Orijinaller", o.orijinaller, ekstra.success.copy(alpha = 0.6f)),
                        Dilim("Modeller", o.modeller, renkler.primary),
                        Dilim("Diğer", o.diger, ekstra.border),
                    )
                    val toplam = o.toplam.coerceAtLeast(1)
                    Text(mb(toplam), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(MehazTokens.Space.S.dp))
                    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(ekstra.border.copy(alpha = 0.5f))) {
                        dilimler.filter { it.bayt > 0 }.forEach { s ->
                            Box(Modifier.weight(s.bayt.toFloat() / toplam).fillMaxHeight().background(s.renk))
                        }
                    }
                    Spacer(Modifier.height(MehazTokens.Space.S.dp))
                    dilimler.filter { it.bayt > 0 }.forEach { s ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(s.renk))
                            Spacer(Modifier.width(MehazTokens.Space.S.dp))
                            Text(s.ad, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(mb(s.bayt), style = MaterialTheme.typography.bodyMedium, color = renkler.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        { DegerSatiri("Boş alan", o?.let { mb(it.bosYer) } ?: "…") },
        { AyarSatiri(MehazIcons.copy, MenuSayfa.ORIJINALLER.title, deger = o?.let { sayiYaz(it.orijinalSayisi) }, onClick = { onAc(MenuSayfa.ORIJINALLER) }, ileri = true) },
        { AyarSatiri(MehazIcons.trash, MenuSayfa.TEMIZLIK.title, deger = ozet?.let { mb(temizlenebilir) }, onClick = { onAc(MenuSayfa.TEMIZLIK) }, ileri = true) },
    )
}

// ───────────────────────────── Hakkında ─────────────────────────────

@Composable
internal fun HakkindaSayfasi(versionText: String, onAc: (MenuSayfa) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.M.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(88.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface),
        ) {
            Image(
                painterResource(if (LocalMehazColors.current.isDark) MehazIcons.markDark else MehazIcons.markLight),
                contentDescription = null,
                modifier = Modifier.size(60.dp),
            )
        }
        Spacer(Modifier.height(MehazTokens.Space.M.dp))
        Text(AppInfo.NAME, style = MaterialTheme.typography.headlineSmall)
        Text(versionText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    AyarGrubu(
        {
            val sorun = Sistem.sorunSayisi
            AyarSatiri(
                MehazIcons.pulse, MenuSayfa.BAKIM.title, deger = if (Sistem.ozet == null) null else if (sorun > 0) "$sorun sorun" else "Sorun yok",
                altRenk = if (sorun > 0) MaterialTheme.colorScheme.error else null, onClick = { onAc(MenuSayfa.BAKIM) }, ileri = true,
            )
        },
        { AyarSatiri(MehazIcons.info, MenuSayfa.GIZLILIK.title, onClick = { onAc(MenuSayfa.GIZLILIK) }, ileri = true) },
        { AyarSatiri(MehazIcons.copy, MenuSayfa.LISANSLAR.title, deger = "${Licenses.entries.size}", onClick = { onAc(MenuSayfa.LISANSLAR) }, ileri = true) },
    )
}

@Composable
internal fun LisanslarSayfasi(onOpenLicense: (Int) -> Unit) {
    AyarGrubuListe(Licenses.entries.withIndex().toList()) { (i, entry) ->
        AyarSatiri(null, entry.name, "${entry.version} · ${entry.license}", onClick = { onOpenLicense(i) })
    }
}

@Composable
internal fun TemizlikSayfasi() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val islem = Sistem.islem
    LaunchedEffect(islem) {
        if (islem is Sistem.Islem.Bitti && islem.basarili) {
            kotlinx.coroutines.delay(4_000)
            Sistem.islemiKapat()
        }
    }
    when (islem) {
        is Sistem.Islem.Suruyor -> IlerlemeDugmesi(islem.yazi, null, null)
        is Sistem.Islem.Bitti -> SonucSatiri(islem.yazi, islem.basarili)
        Sistem.Islem.Bos -> Unit
    }
    if (ozet == null) {
        Not("Ölçülüyor…", Modifier)
        return
    }
    TemizlikKarti(ozet, islem)
}


/** Her kitap bir satır: eklendiyse yeşil tik, eklenemediyse kırmızı çarpı ve sebep. */
@Composable
internal fun KitapRaporu(rapor: tr.mehaz.app.core.database.kitap.IceAktarmaRaporu) {
    val satirlar = rapor.kitaplar.filter { it.durum != KitapSonucu.Durum.IPTAL }
    if (satirlar.isEmpty()) return
    CardColumn {
        val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp)
        satirlar.forEach { k ->
            val basarili = k.durum == KitapSonucu.Durum.EKLENDI || k.durum == KitapSonucu.Durum.ZATEN_VAR || k.durum == KitapSonucu.Durum.YENILENDI
            val ek = when (k.durum) {
                KitapSonucu.Durum.EKLENDI -> "${sayiYaz(k.sayfaSayisi)} sayfa"
                KitapSonucu.Durum.ZATEN_VAR -> "zaten vardı"
                KitapSonucu.Durum.YENILENDI -> "yenilendi · ${sayiYaz(k.sayfaSayisi)} sayfa"
                else -> k.aciklama ?: "eklenemedi"
            }
            SonucSatiri("${k.baslik} · $ek", basarili, modifier = bosluk)
        }
        val notlar = listOfNotNull(
            rapor.temizlenenOge.takeIf { it > 0 }?.let { "${sayiYaz(it)} izinsiz öğe atıldı" },
            rapor.bilinmeyenBlok.takeIf { it > 0 }?.let { "${sayiYaz(it)} tanınmayan blok" },
        )
        if (notlar.isNotEmpty()) Not(notlar.joinToString(" · "))
    }
}
