package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.kitap.KitapSonucu
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.ThemeTokens
import tr.mehaz.app.kutuphane.DizinDurumu
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.IceAktarmaDurumu
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.kutuphane.YedekHatirlatma
import tr.mehaz.app.kutuphane.Sistem.mb
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.DpOffset
import androidx.compose.material3.MenuDefaults
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/*
 * 2.3.0 (K72): Ayarlar Claude düzeninde. Satırlar ayrı kutularda (aralarında ince boşluk, grubun yalnız dış köşeleri
 * yuvarlak); simgeler ince çizgili ve tek renk (temanın yazı rengi); kökte ok ve alt yazı yok, değer sağda gri.
 * Seçenekler satırın hizasında açılan yuvarlak menüyle seçilir; seçili satır tema renginin açık tonunda ve ✓ işaretli.
 */

private val GRUP_DIS = 24.dp
private val GRUP_IC = 6.dp

/** Bölüm başlığı: küçük, gri, kalın değil (Claude'daki "Sohbet", "Code"). */
@Composable
internal fun AyarBasligi(metin: String) {
    Text(
        metin,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = MehazTokens.Space.L.dp, top = MehazTokens.Space.S.dp)
            .semantics { heading() },
    )
}

/**
 * Ayar grubu: her satır kendi kutusunda, aralarında 2dp boşluk; ilk satırın üst, son satırın alt köşeleri büyük
 * yuvarlak, aradakiler az yuvarlak.
 */
@Composable
internal fun AyarGrubu(vararg satirlar: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        satirlar.forEachIndexed { i, satir ->
            val ust = if (i == 0) GRUP_DIS else GRUP_IC
            val alt = if (i == satirlar.lastIndex) GRUP_DIS else GRUP_IC
            Surface(
                shape = RoundedCornerShape(topStart = ust, topEnd = ust, bottomStart = alt, bottomEnd = alt),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) { satir() }
        }
    }
}

/** Uzun liste için: aynı grup biçimi, yalnız görünen satırlar çizilir (3.5.0, K92). */
internal fun <T> androidx.compose.foundation.lazy.LazyListScope.ayarGrubu(ogeler: List<T>, anahtar: (T) -> Any, satir: @Composable (T) -> Unit) {
    items(ogeler.size, key = { anahtar(ogeler[it]) }) { i ->
        val ust = if (i == 0) GRUP_DIS else GRUP_IC
        val alt = if (i == ogeler.lastIndex) GRUP_DIS else GRUP_IC
        Surface(
            shape = RoundedCornerShape(topStart = ust, topEnd = ust, bottomStart = alt, bottomEnd = alt),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else 2.dp),
        ) { satir(ogeler[i]) }
    }
}

/** Liste için: aynı grup biçimi, satırlar bir listeden. */
@Composable
internal fun <T> AyarGrubuListe(ogeler: List<T>, satir: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ogeler.forEachIndexed { i, o ->
            val ust = if (i == 0) GRUP_DIS else GRUP_IC
            val alt = if (i == ogeler.lastIndex) GRUP_DIS else GRUP_IC
            Surface(
                shape = RoundedCornerShape(topStart = ust, topEnd = ust, bottomStart = alt, bottomEnd = alt),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) { satir(o) }
        }
    }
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
            Text(baslik, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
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

/**
 * Claude tipi açılır menü: yuvarlak köşeli kutu; seçili satır tema renginin açık tonunda hap içinde, yazısı tema
 * renginde ve ✓ işaretli. Bütün seçim menüleri bununla (Görünüm, Yedekleme, Kütüphane › Sırala, Defterim, Eşleşme).
 */
@Composable
internal fun <T> SecimMenusu(
    acik: Boolean,
    onKapat: () -> Unit,
    secenekler: List<Secenek<T>>,
    secili: T,
    onSec: (T) -> Unit,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
) {
    val ana = MaterialTheme.colorScheme.primary
    DropdownMenu(
        expanded = acik,
        onDismissRequest = onKapat,
        offset = offset,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.widthIn(min = 200.dp),
    ) {
        secenekler.forEach { s ->
            val on = s.deger == secili
            val renk = if (on) ana else MaterialTheme.colorScheme.onSurface
            DropdownMenuItem(
                text = {
                    Column {
                        Text(s.ad, style = MaterialTheme.typography.bodyLarge, color = renk)
                        if (s.aciklama != null) Text(s.aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                leadingIcon = s.icon?.let { ic -> { Icon(painterResource(ic), contentDescription = null, tint = renk, modifier = Modifier.size(22.dp)) } },
                trailingIcon = if (on) {
                    { Icon(painterResource(MehazIcons.check), contentDescription = "Seçili", tint = ana, modifier = Modifier.size(20.dp)) }
                } else null,
                colors = MenuDefaults.itemColors(),
                contentPadding = PaddingValues(horizontal = MehazTokens.Space.L.dp),
                modifier = Modifier
                    .padding(horizontal = MehazTokens.Space.S.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) ana.copy(alpha = 0.12f) else Color.Transparent)
                    .heightIn(min = 52.dp),
                onClick = {
                    onKapat()
                    onSec(s.deger)
                },
            )
        }
    }
}

/** Açılır seçim satırı: başlık ve altında seçili değer; dokununca menü satırın hizasında açılır (yer yoksa üstte). */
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
        SecimMenusu(acik, { acik = false }, secenekler, secili, onSec, offset = DpOffset(MehazTokens.Space.L.dp, (-8).dp))
    }
}

// ───────────────────────────── Kök ─────────────────────────────

/**
 * Ayarlar'ın kökü (3.3.1, K86): dört grup, tek kelimelik adlar, sağda o anki değer. Günlük işler kendi sekmesindedir;
 * burada yalnız ayar durur ve hiçbir iş iki yerde bulunmaz.
 */
@Composable
internal fun AyarlarKok(tema: AppTheme, onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        Sistem.yenile(context)
        tr.mehaz.app.mim.Modeller.yukle(context)
    }
    ScreenTitle("Ayarlar")
    val o = Sistem.ozet
    val sorun = Sistem.sorunSayisi
    val hata = MaterialTheme.colorScheme.error
    @Composable fun satir(@DrawableRes icon: Int, s: MenuSayfa, deger: String?, renk: Color? = null) =
        AyarSatiri(icon, s.title, deger = deger, altRenk = renk, onClick = { onAc(s) }, ileri = true)
    AyarGrubu(
        { satir(MehazIcons.palette, MenuSayfa.GORUNUM, THEME_OPTIONS.first { it.first == tema }.second) },
        { satir(MehazIcons.history, MenuSayfa.BILDIRIMLER, if (tr.mehaz.app.hatirlatma.BildirimIzni.acik(context)) "Açık" else "Kapalı") },
        {
            val etkinlik = androidx.activity.compose.LocalActivity.current
            AyarSatiri(MehazIcons.mimHarf, "Mim kilidi", onClick = { etkinlik?.let(Kilit::degistir) }, sag = { Switch(checked = Kilit.acik, onCheckedChange = null) })
        },
    )
    AyarGrubu(
        {
            val nuqta = remember { tr.mehaz.app.kutuphane.NuqtaMotoru.kurulu(context) != null && tr.mehaz.app.kutuphane.OcrAyarlari.aktif(context) }
            satir(MehazIcons.sliders, MenuSayfa.MODELLER, "${tr.mehaz.app.mim.Modeller.secili.size + if (nuqta) 1 else 0} aktif")
        },
        {
            val t = tr.mehaz.app.mim.AnlamDizinleyici.durum
            satir(
                MehazIcons.search, MenuSayfa.ARAMA,
                when (t) {
                    is tr.mehaz.app.mim.TaramaDurumu.Suruyor -> "%${yuzde(t.hazir, t.toplam)}"
                    is tr.mehaz.app.mim.TaramaDurumu.Bekliyor -> "%${yuzde(t.hazir, t.toplam)}"
                    is tr.mehaz.app.mim.TaramaDurumu.Durduruldu -> "%${yuzde(t.hazir, t.toplam)}"
                    is tr.mehaz.app.mim.TaramaDurumu.Hata -> "Durdu"
                    else -> null
                },
            )
        },
    )
    AyarGrubu(
        { satir(MehazIcons.refresh, MenuSayfa.YEDEKLEME, YedekHatirlatma.kisa(context), if (YedekHatirlatma.gecikti(context)) hata else null) },
        { satir(MehazIcons.library, MenuSayfa.DEPOLAMA, o?.let { mb(it.depolama.toplam) }) },
        { satir(MehazIcons.pulse, MenuSayfa.BAKIM, if (o == null) null else if (sorun > 0) "$sorun sorun" else "Sorun yok", if (sorun > 0) hata else null) },
    )
    AyarGrubu({ satir(MehazIcons.info, MenuSayfa.HAKKINDA, BuildConfig.VERSION_NAME) })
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
            .size(width = 50.dp, height = 40.dp)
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
                Switch(checked = glassUserEnabled, onCheckedChange = null)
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

    // Bugünün ezberi ve kalınan kitap telefonun ana ekranında (3.6.0, K93).
    if (tr.mehaz.app.arac.AnaEkranAraci.eklenebilir(context)) AyarGrubu({
        AyarSatiri(null, "Ana ekran aracı", deger = "Ekle", onClick = {
            if (!tr.mehaz.app.arac.AnaEkranAraci.ekle(context)) android.widget.Toast.makeText(context, "Telefon izin vermedi", android.widget.Toast.LENGTH_SHORT).show()
        })
    })
}

// ───────────────────────────── Arama ─────────────────────────────

/** Ayarlar › Arama (3.3.1, K86): Bul'un kelime dizini, Sor'un kitap taraması, taranacak kitaplar ve işaretler. */
@Composable
internal fun AramaAyarSayfasi(onModeller: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        tr.mehaz.app.mim.SonucIsaretleri.yukle(context)
        tr.mehaz.app.dizin.Dizinler.baslat(context)
    }
    var kitapSecimi by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var isaretler by remember { mutableStateOf(false) }
    if (kitapSecimi) {
        androidx.activity.compose.BackHandler { kitapSecimi = false }
        var secili by remember { mutableStateOf(tr.mehaz.app.mim.AnlamDizinleyici.kapsam(context).orEmpty().toSet()) }
        KitapSecimi("Taranacaklar", secili, { secili = it }, tumu = true) {
            tr.mehaz.app.mim.AnlamDizinleyici.kapsamSec(context, secili)
            kitapSecimi = false
        }
        return
    }
    val d = tr.mehaz.app.kutuphane.AramaDizinleyici.durum
    AyarBasligi("Bul")
    AyarGrubu({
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
    })
    AyarBasligi("Sor")
    val t = tr.mehaz.app.mim.AnlamDizinleyici.durum
    val hepsi = (tr.mehaz.app.kutuphane.Kitaplar.liste as? tr.mehaz.app.kutuphane.KitapListesi.Hazir)?.kitaplar.orEmpty()
    // Seçim yapılınca tarama yeniden başlar, durum değişir; seçim o zaman yeniden okunur.
    val kapsam = remember(t) { tr.mehaz.app.mim.AnlamDizinleyici.kapsam(context) }
    val sayi = tr.mehaz.app.mim.SonucIsaretleri.isaretler.size
    AyarGrubu(
        {
            if (tr.mehaz.app.mim.ModelRolu.ANLAM in tr.mehaz.app.mim.Modeller.secili) TaramaSatiri(t)
            else AyarSatiri(MehazIcons.pulse, "Kitap taraması", deger = "Model pasif", onClick = onModeller, ileri = true)
        },
        {
            AyarSatiri(
                MehazIcons.library, "Taranacaklar",
                deger = if (kapsam == null) "Hepsi" else "${kapsam.count { id -> hepsi.any { it.id == id } }} kitap",
                onClick = { kitapSecimi = true }, ileri = true,
            )
        },
        {
            var sarjda by remember { mutableStateOf(tr.mehaz.app.mim.AnlamDizinleyici.yalnizSarj(context)) }
            AyarSatiri(
                MehazIcons.pulse, "Yalnız şarjda",
                onClick = { sarjda = !sarjda; tr.mehaz.app.mim.AnlamDizinleyici.yalnizSarjSec(context, sarjda) }, sag = { Switch(checked = sarjda, onCheckedChange = null) },
            )
        },
        { AyarSatiri(MehazIcons.check, "İşaretler", deger = sayiYaz(sayi), onClick = if (sayi > 0) ({ isaretler = true }) else null, ileri = sayi > 0) },
    )
    if (isaretler) {
        val (iyi, kotu) = tr.mehaz.app.mim.SonucIsaretleri.isaretler.values.let { l -> l.count { it } to l.count { !it } }
        AlertDialog(
            onDismissRequest = { isaretler = false },
            title = { Text("İşaretler") },
            text = { Text("$iyi ilgili · $kotu ilgisiz") },
            confirmButton = { TextButton(onClick = { tr.mehaz.app.mim.SonucIsaretleri.hepsiniSil(context); isaretler = false }) { Text("Hepsini sil", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { isaretler = false }) { Text("Kapat") } },
        )
    }
}

// ───────────────────────────── Depolama ─────────────────────────────

private data class Dilim(val ad: String, val bayt: Long, val renk: Color)

/** Ayarlar › Depolama (3.3.1, K86): uygulamanın kapladığı bütün yer (gerçek ölçüm), orijinaller, temizlik. */
@Composable
internal fun DepolamaSayfasi(onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val o = ozet?.depolama
    val ekstra = LocalMehazColors.current
    val renkler = MaterialTheme.colorScheme

    AyarGrubu(
        {
            Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.L.dp)) {
                if (o == null) {
                    Text("Ölçülüyor…", style = MaterialTheme.typography.titleLarge)
                } else {
                    // Renkler temanın kendi tonlarından: ana renk, altın, yeşil, kenarlık.
                    val dilimler = listOf(
                        Dilim("Modeller", o.modeller, renkler.primary),
                        Dilim("Kitaplar", o.kitaplar, ekstra.accent),
                        Dilim("Orijinaller", o.orijinaller, ekstra.success.copy(alpha = 0.6f)),
                        Dilim("Diğer", o.diger, ekstra.border),
                    )
                    val toplam = o.toplam.coerceAtLeast(1)
                    Text(mb(toplam), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(MehazTokens.Space.S.dp))
                    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(ekstra.border.copy(alpha = 0.5f))) {
                        dilimler.filter { it.bayt > 0 }.forEach { s ->
                            Box(Modifier.weight(s.bayt.toFloat() / toplam).fillMaxHeight().background(s.renk))
                        }
                    }
                    Spacer(Modifier.height(MehazTokens.Space.S.dp))
                    dilimler.forEach { s ->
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
    )

    val temizlenebilir = ozet?.kategoriler?.filter { it.varsayilan }?.sumOf { it.bayt } ?: 0L
    AyarGrubu(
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
        Text(AppInfo.NAME, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(versionText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    AyarGrubu(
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


internal fun veritabaniMotoru(): String = runCatching {
    val fts5 = if (tr.mehaz.app.core.database.Veritabani.derlemeAyariVar("ENABLE_FTS5")) "FTS5 açık" else "FTS5 yok"
    "Veritabanı: SQLite ${tr.mehaz.app.core.database.Veritabani.motorSurumu} · $fts5"
}.getOrElse { "Veritabanı motoru yüklenemedi" }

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
