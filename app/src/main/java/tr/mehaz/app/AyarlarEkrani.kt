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
 * [deger] ya da [sag]. Ok yok (Claude düzeni).
 */
@Composable
internal fun AyarSatiri(
    @DrawableRes icon: Int?,
    baslik: String,
    alt: String? = null,
    deger: String? = null,
    altRenk: Color? = null,
    onClick: (() -> Unit)? = null,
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

@Composable
internal fun AyarlarKok(onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    ScreenTitle("Ayarlar")
    val sorun = Sistem.sorunSayisi
    AyarGrubu(
        { AyarSatiri(MehazIcons.palette, "Görünüm", onClick = { onAc(MenuSayfa.GORUNUM) }) },
        { AyarSatiri(MehazIcons.library, "Kütüphane", onClick = { onAc(MenuSayfa.KUTUPHANE) }) },
        {
            AyarSatiri(
                MehazIcons.sliders, "Veriler",
                deger = if (sorun > 0) "$sorun sorun" else null,
                altRenk = if (sorun > 0) MaterialTheme.colorScheme.error else null,
                onClick = { onAc(MenuSayfa.VERILER) },
            )
        },
    )
    AyarGrubu(
        { AyarSatiri(MehazIcons.info, "Hakkında", deger = BuildConfig.VERSION_NAME, onClick = { onAc(MenuSayfa.HAKKINDA) }) },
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
                    Secenek(YaziTipi.VARSAYILAN, "Varsayılan", aciklama = "Me'haz yazısı (Google Sans)"),
                    Secenek(YaziTipi.SISTEM, "Sistem", aciklama = "Telefonun yazısı"),
                ),
                { ArayuzAyari.yaziTipiYap(context, it) },
            )
        },
    )
    Text(
        THEME_OPTIONS.first { it.first == theme }.second + " · kitap yazısı okuyucunun kendi ayarından değişir",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp),
    )

    AyarBasligi("Arayüz")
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

    AyarBasligi("Erişilebilirlik")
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

// ───────────────────────────── Kütüphane ─────────────────────────────

@Composable
private fun SayiKutusu(sayi: String, etiket: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(sayi, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(etiket, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ayarlar › Kütüphane: sayılar, "Kitap ekle", Arşiv, İçe aktarma (önizleme), Arama dizini. */
@Composable
internal fun KutuphaneAyarSayfasi(arsivSayisi: Int, onArsiv: () -> Unit, onIceAktarma: () -> Unit, onKitapEkle: () -> Unit) {
    val context = LocalContext.current
    val ozet = IceAktarma.ozet
    LaunchedEffect(Unit) {
        IceAktarma.ozetiYenile(context)
        tr.mehaz.app.dizin.Dizinler.baslat(context)
    }
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            IceAktarma.baslat(context, uri)
            onKitapEkle()
        }
    }
    val durum = IceAktarma.durum
    val suruyor = durum is IceAktarmaDurumu.Kopyalaniyor || durum == IceAktarmaDurumu.Taraniyor || durum is IceAktarmaDurumu.Aktariliyor

    Surface(shape = RoundedCornerShape(GRUP_DIS), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(Modifier.fillMaxWidth().padding(top = MehazTokens.Space.L.dp, bottom = MehazTokens.Space.S.dp)) {
                SayiKutusu(ozet?.let { sayiYaz(it.kitapSayisi) } ?: "…", "Kitap", Modifier.weight(1f))
                Box(Modifier.width(0.5.dp).height(44.dp).background(LocalMehazColors.current.border).align(Alignment.CenterVertically))
                SayiKutusu(ozet?.let { sayiYaz(it.sayfaSayisi) } ?: "…", "Sayfa", Modifier.weight(1f))
            }
            Box(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp)) {
                Button(
                    onClick = { if (suruyor) onKitapEkle() else secici.launch(arrayOf("text/html", "application/octet-stream", "*/*")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    if (!suruyor) {
                        Icon(painterResource(MehazIcons.plus), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    }
                    Text(if (suruyor) "Kitap ekleniyor…" else "Kitap ekle")
                }
            }
        }
    }

    // Son eklemenin sonucu: sayfadan çıkılsa da eklenemeyenler ve sebepleri buradan açılır.
    val sonEkleme: String? = when (durum) {
        is IceAktarmaDurumu.Bitti -> durum.rapor.kitaplar
            .count { it.durum != KitapSonucu.Durum.EKLENDI && it.durum != KitapSonucu.Durum.ZATEN_VAR && it.durum != KitapSonucu.Durum.IPTAL }
            .takeIf { it > 0 }?.let { "${sayiYaz(it)} kitap eklenemedi" }
        is IceAktarmaDurumu.Hata -> "Eklenemedi"
        IceAktarmaDurumu.IptalEdildiDurum -> "İptal edildi"
        else -> null
    }
    if (sonEkleme != null) {
        AyarGrubu({
            AyarSatiri(MehazIcons.info, "Son ekleme", sonEkleme, altRenk = MaterialTheme.colorScheme.error, onClick = onKitapEkle)
        })
    }

    val d = tr.mehaz.app.kutuphane.AramaDizinleyici.durum
    AyarGrubu(
        {
            AyarSatiri(
                MehazIcons.library, "Arşiv",
                if (arsivSayisi > 0) "Raftan kaldırılan ${sayiYaz(arsivSayisi)} kitap" else "Raftan kaldırılan kitap yok",
                onClick = onArsiv,
            )
        },
        {
            AyarSatiri(
                MehazIcons.copy, "İçe aktarma", "PDF, TXT ve OCR",
                onClick = onIceAktarma,
                sag = { OnizlemeEtiketi(Surum.V3_0) },
            )
        },
        {
            Column {
                AyarSatiri(
                    MehazIcons.search, "Arama dizini",
                    when (d) {
                        is DizinDurumu.Hazir -> "${sayiYaz(d.toplamSayfa)} sayfa aranabilir"
                        is DizinDurumu.Hazirlaniyor -> "Hazırlanıyor · ${sayiYaz(d.hazirSayfa)} / ${sayiYaz(d.toplamSayfa)} sayfa"
                        is DizinDurumu.YerYok -> "Telefonda yer az olduğu için durdu; biraz yer aç."
                        is DizinDurumu.Hata -> d.mesaj
                        DizinDurumu.Bilinmiyor -> "Denetleniyor…"
                    },
                    altRenk = if (d is DizinDurumu.YerYok || d is DizinDurumu.Hata) MaterialTheme.colorScheme.error else null,
                    sag = if (d is DizinDurumu.Hazir) {
                        {
                            Icon(
                                painterResource(MehazIcons.check),
                                contentDescription = "Hazır",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else null,
                )
                if (d is DizinDurumu.Hazirlaniyor) {
                    DuzCubuk(
                        d.hazirSayfa.toFloat() / d.toplamSayfa.coerceAtLeast(1),
                        Modifier.padding(start = 60.dp, end = MehazTokens.Space.XL.dp, bottom = MehazTokens.Space.M.dp),
                    )
                }
            }
        },
    )
    Not("Kitap eklenince kelime dizini kendiliğinden hazırlanır. Kitap silmek için: Kütüphane'de kapağa uzun bas › Kitabı sil.", Modifier.padding(horizontal = MehazTokens.Space.L.dp))
}

// ───────────────────────────── Veriler ─────────────────────────────

private data class Dilim(val ad: String, val bayt: Long, val renk: Color)

/** Ayarlar › Veriler: veritabanı boyutu (gerçek ölçüm), boş alan; Yedekleme, Temizlik, Sistem bakımı. */
@Composable
internal fun VerilerSayfasi(onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val o = ozet?.depolama
    val d = o?.dagilim
    val ekstra = LocalMehazColors.current
    val renkler = MaterialTheme.colorScheme

    AyarGrubu(
        {
            Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.L.dp)) {
                Text("Veritabanı boyutu", style = MaterialTheme.typography.bodyMedium, color = renkler.onSurfaceVariant)
                if (o == null || d == null) {
                    Text(if (o == null) "Ölçülüyor…" else "Ölçülemedi", style = MaterialTheme.typography.titleLarge)
                } else {
                    // Renkler temanın kendi tonlarından: ana renk, altın, ikincil, kenarlık.
                    val dilimler = listOf(
                        Dilim("Kitaplar", d.kitaplar, renkler.primary),
                        Dilim("Arama dizini", d.aramaDizini, ekstra.accent),
                        Dilim("Notlar ve ayarlar", d.kisisel, renkler.onSurfaceVariant),
                        Dilim("Diğer", d.bos + d.diger + o.bekleyen, ekstra.border),
                    )
                    val toplam = dilimler.sumOf { it.bayt }.coerceAtLeast(1)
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
        { DegerSatiri("Telefonda boş alan", o?.let { mb(it.bosYer) } ?: "…") },
    )

    val temizlenebilir = ozet?.kategoriler?.filter { it.varsayilan }?.sumOf { it.bayt } ?: 0L
    val sorun = ozet?.sorunlar?.size ?: 0
    AyarGrubu(
        { AyarSatiri(MehazIcons.refresh, "Yedekleme ve geri yükleme", "Kişisel veya tam yedek", onClick = { onAc(MenuSayfa.YEDEKLEME) }) },
        {
            AyarSatiri(
                MehazIcons.trash, "Temizlik",
                when {
                    ozet == null -> "Ölçülüyor…"
                    temizlenebilir > 0 -> "${mb(temizlenebilir)} boşaltılabilir"
                    else -> "Temizlenecek dosya yok"
                },
                onClick = { onAc(MenuSayfa.TEMIZLIK) },
            )
        },
        {
            AyarSatiri(
                MehazIcons.pulse, "Sistem bakımı",
                when {
                    ozet == null -> "Denetleniyor…"
                    sorun > 0 -> "$sorun sorun"
                    else -> "Sorun görünmüyor"
                },
                altRenk = if (sorun > 0) MaterialTheme.colorScheme.error else null,
                onClick = { onAc(MenuSayfa.BAKIM) },
            )
        },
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
        { AyarSatiri(MehazIcons.copy, "Açık kaynak lisansları", deger = "${Licenses.entries.size}", onClick = { onAc(MenuSayfa.LISANSLAR) }) },
        { AyarSatiri(MehazIcons.info, "Teknik bilgiler", onClick = { onAc(MenuSayfa.TEKNIK) }) },
    )
    AyarBasligi("Gizlilik")
    GizlilikMetni()
}

@Composable
internal fun LisanslarSayfasi(onOpenLicense: (Int) -> Unit) {
    AyarGrubuListe(Licenses.entries.withIndex().toList()) { (i, entry) ->
        AyarSatiri(null, entry.name, "${entry.version} · ${entry.license}", onClick = { onOpenLicense(i) })
    }
}

@Composable
internal fun TeknikSayfasi(versionText: String) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val motor = remember { veritabaniMotoru() }
    val satirlar = buildList {
        add("Uygulama" to versionText)
        add("Paket" to BuildConfig.APPLICATION_ID)
        add("Veritabanı" to motor.removePrefix("Veritabanı: "))
        if (ozet != null) {
            add("Şema sürümü" to ozet.semaSurumu.toString())
            add("Android" to ozet.cihaz.android)
        }
        add("İnternet izni" to "Yok")
    }
    AyarGrubuListe(satirlar) { (e, v) -> DegerSatiri(e, v) }
}


/** Kitap ekleniyor / Kitap eklendi: tam sayfa ilerleme (K71). */
@Composable
internal fun ColumnScope.KitapEkleSayfasi(onBack: () -> Unit) {
    val context = LocalContext.current
    val durum = IceAktarma.durum
    DisposableEffect(Unit) { onDispose { IceAktarma.basarililariKaldir() } }
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) IceAktarma.baslat(context, uri)
    }
    val suruyor = durum is IceAktarmaDurumu.Kopyalaniyor || durum == IceAktarmaDurumu.Taraniyor || durum is IceAktarmaDurumu.Aktariliyor
    SubpageHeader(
        when {
            suruyor -> "Kitap ekleniyor"
            durum is IceAktarmaDurumu.Bitti -> "Kitap eklendi"
            else -> "Kitap ekle"
        },
        onBack,
    )

    val oran: Float? = when (durum) {
        is IceAktarmaDurumu.Kopyalaniyor -> durum.toplamBayt?.takeIf { it > 0 }?.let { durum.okunanBayt.toFloat() / it }
        is IceAktarmaDurumu.Aktariliyor -> if (durum.toplamSayfa > 0) durum.sayfa.toFloat() / durum.toplamSayfa else null
        is IceAktarmaDurumu.Bitti -> 1f
        else -> null
    }

    CardColumn {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.L.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
        ) {
            when (durum) {
                is IceAktarmaDurumu.Bitti -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(LocalMehazColors.current.success.copy(alpha = 0.16f)),
                    ) {
                        Icon(painterResource(MehazIcons.check), contentDescription = null, tint = LocalMehazColors.current.success, modifier = Modifier.size(32.dp))
                    }
                    val eklenen = durum.rapor.kitaplar.count { it.durum == KitapSonucu.Durum.EKLENDI }
                    val sayfa = durum.rapor.kitaplar.filter { it.durum == KitapSonucu.Durum.EKLENDI }.sumOf { it.sayfaSayisi }
                    Text(
                        if (eklenen > 0) "${sayiYaz(eklenen)} kitap · ${sayiYaz(sayfa)} sayfa eklendi" else "Yeni kitap eklenmedi",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                is IceAktarmaDurumu.Hata -> SonucSatiri(durum.mesaj, basarili = false)
                IceAktarmaDurumu.IptalEdildiDurum -> SonucSatiri("İptal edildi; yarım kalan kitap eklenmedi.", basarili = false)
                IceAktarmaDurumu.Bos -> Text(
                    "Kütüphane HTML dosyası seç. Kitaplar telefona kopyalanır ve aranabilir olur.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                else -> {
                    Text(
                        oran?.let { "%${(it.coerceIn(0f, 1f) * 100).toInt()}" } ?: "…",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        when (durum) {
                            is IceAktarmaDurumu.Kopyalaniyor -> "Dosya kopyalanıyor"
                            IceAktarmaDurumu.Taraniyor -> "Kitap listesi okunuyor"
                            is IceAktarmaDurumu.Aktariliyor -> durum.kitapAdi
                            else -> ""
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (durum !is IceAktarmaDurumu.Hata && durum != IceAktarmaDurumu.IptalEdildiDurum && durum != IceAktarmaDurumu.Bos) {
                DuzCubuk(oran, Modifier.padding(top = MehazTokens.Space.S.dp))
            }
            if (durum is IceAktarmaDurumu.Aktariliyor) {
                Text(
                    "${sayiYaz(durum.sayfa)} / ${sayiYaz(durum.toplamSayfa)} sayfa" +
                        if (durum.kitapSayisi > 1) " · kitap ${durum.kitapSirasi}/${durum.kitapSayisi}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (durum is IceAktarmaDurumu.Bitti) {
        KitapRaporu(durum.rapor)
    }

    when {
        suruyor -> OutlinedButton(onClick = { IceAktarma.iptal() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("İptal") }
        durum == IceAktarmaDurumu.Bos -> Button(
            onClick = { secici.launch(arrayOf("text/html", "application/octet-stream", "*/*")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Dosya seç") }
        durum is IceAktarmaDurumu.Hata || durum == IceAktarmaDurumu.IptalEdildiDurum -> {
            Button(
                onClick = { secici.launch(arrayOf("text/html", "application/octet-stream", "*/*")) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Yeniden dene") }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Kütüphaneye dön") }
        }
        else -> Button(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Kütüphaneye dön") }
    }
    if (suruyor) Not("Ekrandan çıkabilirsin; ekleme arka planda sürer.", Modifier.padding(horizontal = MehazTokens.Space.XS.dp))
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
private fun KitapRaporu(rapor: tr.mehaz.app.core.database.kitap.IceAktarmaRaporu) {
    val satirlar = rapor.kitaplar.filter { it.durum != KitapSonucu.Durum.IPTAL }
    if (satirlar.isEmpty()) return
    CardColumn {
        val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp)
        satirlar.forEach { k ->
            val basarili = k.durum == KitapSonucu.Durum.EKLENDI || k.durum == KitapSonucu.Durum.ZATEN_VAR
            val ek = when (k.durum) {
                KitapSonucu.Durum.EKLENDI -> "${sayiYaz(k.sayfaSayisi)} sayfa"
                KitapSonucu.Durum.ZATEN_VAR -> "zaten vardı"
                else -> k.aciklama ?: "eklenemedi"
            }
            SonucSatiri("${k.baslik} · $ek", basarili, modifier = bosluk)
        }
        val notlar = listOfNotNull(
            rapor.temizlenenOge.takeIf { it > 0 }?.let { "${sayiYaz(it)} izinsiz HTML öğesi atıldı (yazı korunur)" },
            rapor.bilinmeyenBlok.takeIf { it > 0 }?.let { "${sayiYaz(it)} blok tanınmayan türde, olduğu gibi saklandı" },
        )
        if (notlar.isNotEmpty()) Not(notlar.joinToString(" · "))
    }
}
