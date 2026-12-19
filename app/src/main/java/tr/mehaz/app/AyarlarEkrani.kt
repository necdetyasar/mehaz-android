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

/*
 * 2.2.0 (K71): Ayarlar referans düzende. Kök: Görünüm · Kütüphane · Veriler · Hakkında; her satırda renkli kare
 * simge, başlık, alt yazı ve ok; satırlar tek kartta. Alt sayfalar aynı satır bileşeniyle kurulur.
 */

/** Simge kutusu renkleri: açık ve koyu temada okunur kalan orta tonlar (zemin %16 saydam). */
internal object AyarRengi {
    val YESIL = Color(0xFF3F8F6B)
    val ALTIN = Color(0xFFB08A3E)
    val MAVI = Color(0xFF4F7FBF)
    val MOR = Color(0xFF8068B8)
    val KIRMIZI = Color(0xFFC2605A)
    val TURKUAZ = Color(0xFF3B8E95)
    val GRI = Color(0xFF7A8580)
}

@Composable
internal fun IkonKutusu(@DrawableRes icon: Int, renk: Color, boyut: Int = 36) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(boyut.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(renk.copy(alpha = 0.16f)),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = renk, modifier = Modifier.size((boyut * 0.56f).dp))
    }
}

/** Ok simgesi (sağa). */
@Composable
internal fun SagOk() {
    Icon(
        painterResource(MehazIcons.chevronRight),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
    )
}

/**
 * Ayar satırı: solda renkli kare simge, ortada başlık ve alt yazı, sağda [sag] (yoksa ok). [onClick] yoksa
 * satır dokunulmaz ve ok görünmez.
 */
@Composable
internal fun AyarSatiri(
    @DrawableRes icon: Int?,
    renk: Color,
    baslik: String,
    alt: String? = null,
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
            .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
    ) {
        if (icon != null) {
            IkonKutusu(icon, renk)
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(baslik, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (!alt.isNullOrBlank()) {
                Text(alt, style = MaterialTheme.typography.bodySmall, color = altRenk ?: MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (sag != null) {
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            sag()
        }
        if (onClick != null) {
            Spacer(Modifier.width(MehazTokens.Space.XS.dp))
            SagOk()
        }
    }
}

/** Kart içi ince ayırıcı; simge kutusunun sağından başlar. */
@Composable
internal fun AyarAyirici(simgeli: Boolean = true) {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = LocalMehazColors.current.border,
        modifier = Modifier.padding(start = if (simgeli) 64.dp else MehazTokens.Space.L.dp),
    )
}

/** Satırları ayırıcıyla tek kartta toplar. */
@Composable
internal fun AyarKarti(vararg satirlar: @Composable () -> Unit, simgeli: Boolean = true) {
    CardColumn {
        satirlar.forEachIndexed { i, s ->
            if (i > 0) AyarAyirici(simgeli)
            s()
        }
    }
}

/** Etiket solda, değer sağda (Cihaz bilgileri gibi). */
@Composable
internal fun DegerSatiri(etiket: String, deger: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(etiket, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Text(deger, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** Açılır seçim: sağda seçili değer ve aşağı ok; dokununca liste açılır. */
@Composable
internal fun <T> AcilirSecim(
    baslik: String,
    alt: String?,
    secili: T,
    secenekler: List<Pair<T, String>>,
    onSec: (T) -> Unit,
) {
    var acik by remember { mutableStateOf(false) }
    val seciliAd = secenekler.firstOrNull { it.first == secili }?.second.orEmpty()
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.DropdownList, onClickLabel = baslik) { acik = true }
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(baslik, style = MaterialTheme.typography.bodyLarge)
                if (!alt.isNullOrBlank()) Text(alt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, LocalMehazColors.current.border),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)) {
                    Text(seciliAd, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        painterResource(MehazIcons.chevronRight),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp).rotate(90f),
                    )
                }
            }
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }, modifier = Modifier.align(Alignment.CenterEnd)) {
            secenekler.forEach { (deger, ad) ->
                DropdownMenuItem(
                    text = { Text(ad, fontWeight = if (deger == secili) FontWeight.SemiBold else FontWeight.Normal) },
                    trailingIcon = if (deger == secili) {
                        { Icon(painterResource(MehazIcons.check), contentDescription = "Seçili", modifier = Modifier.size(18.dp)) }
                    } else null,
                    onClick = {
                        acik = false
                        onSec(deger)
                    },
                )
            }
        }
    }
}

// ───────────────────────────── Kök ─────────────────────────────

@Composable
internal fun AyarlarKok(onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    ScreenTitle("Ayarlar")
    val sorun = Sistem.sorunSayisi
    AyarKarti(
        { AyarSatiri(MehazIcons.palette, AyarRengi.MOR, "Görünüm", "Tema, yazı boyutu, cam efekti", onClick = { onAc(MenuSayfa.GORUNUM) }) },
        { AyarSatiri(MehazIcons.library, AyarRengi.YESIL, "Kütüphane", "Kitap ekle, arşiv, arama dizini", onClick = { onAc(MenuSayfa.KUTUPHANE) }) },
        {
            AyarSatiri(
                MehazIcons.sliders, AyarRengi.MAVI, "Veriler",
                if (sorun > 0) "$sorun sorun · Sistem bakımına bak" else "Yedek, temizlik, sistem bakımı",
                altRenk = if (sorun > 0) MaterialTheme.colorScheme.error else null,
                onClick = { onAc(MenuSayfa.VERILER) },
            )
        },
        { AyarSatiri(MehazIcons.info, AyarRengi.GRI, "Hakkında", "Sürüm, lisanslar, gizlilik", onClick = { onAc(MenuSayfa.HAKKINDA) }) },
    )
    Text(
        "${AppInfo.NAME} · ${BuildConfig.VERSION_NAME}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = MehazTokens.Space.S.dp),
    )
}

// ───────────────────────────── Görünüm ─────────────────────────────

private fun Long.renk(): Color = Color(0xFF000000L or this)

/** Tema önizleme kutusu: o temanın zemini, kartı ve yazı çizgileri. */
@Composable
private fun TemaOnizleme(t: ThemeTokens, modifier: Modifier = Modifier) {
    Box(modifier.background(t.background.renk()).padding(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth(0.55f).height(5.dp).clip(RoundedCornerShape(50)).background(t.text.renk()))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(t.surface.renk())
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)).background(t.secondary.renk().copy(alpha = 0.7f)))
                Box(Modifier.fillMaxWidth(0.7f).height(3.dp).clip(RoundedCornerShape(50)).background(t.secondary.renk().copy(alpha = 0.7f)))
            }
            Box(Modifier.fillMaxWidth(0.4f).height(8.dp).clip(RoundedCornerShape(50)).background(t.primary.renk()))
        }
    }
}

@Composable
private fun TemaKutusu(tema: AppTheme, ad: String, secili: Boolean, onSec: () -> Unit, modifier: Modifier) {
    val cerceve = if (secili) MaterialTheme.colorScheme.primary else LocalMehazColors.current.border
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.selectable(selected = secili, role = Role.RadioButton, onClick = onSec),
    ) {
        val sekil = RoundedCornerShape(14.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.78f)
                .clip(sekil)
                .border(BorderStroke(if (secili) 2.dp else 1.dp, cerceve), sekil),
        ) {
            when (tema) {
                AppTheme.SYSTEM -> Row(Modifier.fillMaxWidth()) {
                    TemaOnizleme(MehazTokens.light, Modifier.weight(1f).fillMaxHeight())
                    TemaOnizleme(MehazTokens.dark, Modifier.weight(1f).fillMaxHeight())
                }
                AppTheme.LIGHT -> TemaOnizleme(MehazTokens.light, Modifier.fillMaxWidth().fillMaxHeight())
                AppTheme.DARK -> TemaOnizleme(MehazTokens.dark, Modifier.fillMaxWidth().fillMaxHeight())
                AppTheme.SEPIA -> TemaOnizleme(MehazTokens.sepia, Modifier.fillMaxWidth().fillMaxHeight())
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            ad,
            style = MaterialTheme.typography.labelLarge,
            color = if (secili) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal,
        )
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
    SectionTitle("Tema")
    CardColumn {
        Row(
            Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(horizontal = MehazTokens.Space.M.dp, vertical = MehazTokens.Space.S.dp),
            horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
        ) {
            THEME_OPTIONS.forEach { (tema, ad) ->
                TemaKutusu(tema, ad, tema == theme, { onThemeChange(tema) }, Modifier.weight(1f))
            }
        }
    }

    SectionTitle("Arayüz")
    CardColumn {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(value = glassUserEnabled, role = Role.Switch, onValueChange = onGlassUserEnabledChange)
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Cam efekti", style = MaterialTheme.typography.bodyLarge)
                Text(
                    glassExplanation ?: "Alt çubuk ve panellerde arka plan bulanık görünür.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Switch(checked = glassUserEnabled, onCheckedChange = null)
        }
        AyarAyirici(simgeli = false)
        AcilirSecim(
            baslik = "Arayüz yazı boyutu",
            alt = null,
            secili = ArayuzAyari.olcek,
            secenekler = YaziOlcegi.SECENEKLER.map { (y, ad) -> y to "$ad · %$y" },
            onSec = { ArayuzAyari.olcekYap(context, it) },
        )
        // Seçilen ölçekle gerçek yazı: uygulamanın kendi yazı tipi ve boyutu.
        Column(
            Modifier
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.background)
                .padding(MehazTokens.Space.M.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("Örnek yazı görünümü", style = MaterialTheme.typography.titleSmall)
            Text(
                "Ayarlar, düğmeler ve listeler bu boyutta görünür. Kitap yazısı okuyucunun kendi ayarından değişir.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    SectionTitle("Erişilebilirlik")
    CardColumn {
        AcilirSecim(
            baslik = "Hareketi azalt",
            alt = when (ArayuzAyari.hareket) {
                HareketAyari.SISTEM -> "Telefonun \"animasyonları kaldır\" ayarına uyar"
                HareketAyari.ACIK -> "Geçişler anında olur; kayma ve solma yok"
                HareketAyari.KAPALI -> "Geçişler her zaman yumuşak"
            },
            secili = ArayuzAyari.hareket,
            secenekler = HareketAyari.entries.map { it to it.label },
            onSec = { ArayuzAyari.hareketYap(context, it) },
        )
    }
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

    CardColumn {
        Row(Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.M.dp)) {
            SayiKutusu(ozet?.let { sayiYaz(it.kitapSayisi) } ?: "…", "Kitap", Modifier.weight(1f))
            Box(Modifier.width(0.5.dp).height(44.dp).background(LocalMehazColors.current.border).align(Alignment.CenterVertically))
            SayiKutusu(ozet?.let { sayiYaz(it.sayfaSayisi) } ?: "…", "Sayfa", Modifier.weight(1f))
        }
        Box(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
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
        AyarKarti({
            AyarSatiri(MehazIcons.info, AyarRengi.KIRMIZI, "Son ekleme", sonEkleme, altRenk = MaterialTheme.colorScheme.error, onClick = onKitapEkle)
        })
    }

    val d = tr.mehaz.app.kutuphane.AramaDizinleyici.durum
    AyarKarti(
        {
            AyarSatiri(
                MehazIcons.library, AyarRengi.ALTIN, "Arşiv",
                if (arsivSayisi > 0) "Raftan kaldırılan ${sayiYaz(arsivSayisi)} kitap" else "Raftan kaldırılan kitap yok",
                onClick = onArsiv,
            )
        },
        {
            AyarSatiri(
                MehazIcons.copy, AyarRengi.MAVI, "İçe aktarma", "PDF, TXT ve OCR",
                onClick = onIceAktarma,
                sag = { OnizlemeEtiketi(Surum.V3_0) },
            )
        },
        {
            Column {
                AyarSatiri(
                    MehazIcons.search, AyarRengi.YESIL, "Arama dizini",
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
                                tint = LocalMehazColors.current.success,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else null,
                )
                if (d is DizinDurumu.Hazirlaniyor) {
                    DuzCubuk(
                        d.hazirSayfa.toFloat() / d.toplamSayfa.coerceAtLeast(1),
                        Modifier.padding(start = 64.dp, end = MehazTokens.Space.L.dp, bottom = MehazTokens.Space.S.dp),
                    )
                }
            }
        },
    )
    Not("Kitap eklenince kelime dizini kendiliğinden hazırlanır. Kitap silmek için: Kütüphane'de kapağa uzun bas › Kitabı sil.", Modifier.padding(horizontal = MehazTokens.Space.XS.dp))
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

    CardColumn {
        Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
            Text("Veritabanı boyutu", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (o == null || d == null) {
                Text(if (o == null) "Ölçülüyor…" else "Ölçülemedi", style = MaterialTheme.typography.titleLarge)
            } else {
                val dilimler = listOf(
                    Dilim("Kitaplar", d.kitaplar, AyarRengi.YESIL),
                    Dilim("Arama dizini", d.aramaDizini, AyarRengi.MAVI),
                    Dilim("Notlar ve ayarlar", d.kisisel, AyarRengi.ALTIN),
                    Dilim("Diğer", d.bos + d.diger + o.bekleyen, AyarRengi.GRI),
                )
                val toplam = dilimler.sumOf { it.bayt }.coerceAtLeast(1)
                Text(mb(toplam), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(MehazTokens.Space.S.dp))
                Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(LocalMehazColors.current.border)) {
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
                        Text(mb(s.bayt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (o != null) {
            AyarAyirici(simgeli = false)
            DegerSatiri("Telefonda boş alan", mb(o.bosYer))
        }
    }

    val temizlenebilir = ozet?.kategoriler?.filter { it.varsayilan }?.sumOf { it.bayt } ?: 0L
    val sorun = ozet?.sorunlar?.size ?: 0
    AyarKarti(
        { AyarSatiri(MehazIcons.refresh, AyarRengi.YESIL, "Yedekleme ve geri yükleme", "Kişisel veya tam yedek", onClick = { onAc(MenuSayfa.YEDEKLEME) }) },
        {
            AyarSatiri(
                MehazIcons.trash, AyarRengi.KIRMIZI, "Temizlik",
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
                MehazIcons.pulse, AyarRengi.TURKUAZ, "Sistem bakımı",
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

/** Ayarlar › Veriler › Temizlik. */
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
    AyarKarti(
        { AyarSatiri(MehazIcons.copy, AyarRengi.MAVI, "Açık kaynak lisansları", "${Licenses.entries.size} bileşen", onClick = { onAc(MenuSayfa.LISANSLAR) }) },
        { AyarSatiri(MehazIcons.info, AyarRengi.GRI, "Teknik bilgiler", "Veritabanı, şema, cihaz", onClick = { onAc(MenuSayfa.TEKNIK) }) },
    )
    SectionTitle("Gizlilik")
    GizlilikMetni()
}

@Composable
internal fun LisanslarSayfasi(onOpenLicense: (Int) -> Unit) {
    CardColumn {
        Licenses.entries.forEachIndexed { i, entry ->
            if (i > 0) AyarAyirici(simgeli = false)
            AyarSatiri(null, AyarRengi.GRI, entry.name, "${entry.version} · ${entry.license}", onClick = { onOpenLicense(i) })
        }
    }
}

@Composable
internal fun TeknikSayfasi(versionText: String) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val motor = remember { veritabaniMotoru() }
    CardColumn {
        DegerSatiri("Uygulama", versionText)
        AyarAyirici(simgeli = false)
        DegerSatiri("Paket", BuildConfig.APPLICATION_ID)
        AyarAyirici(simgeli = false)
        DegerSatiri("Veritabanı", motor.removePrefix("Veritabanı: "))
        if (ozet != null) {
            AyarAyirici(simgeli = false)
            DegerSatiri("Şema sürümü", ozet.semaSurumu.toString())
            AyarAyirici(simgeli = false)
            DegerSatiri("Android", ozet.cihaz.android)
        }
        AyarAyirici(simgeli = false)
        DegerSatiri("İnternet izni", "Yok")
    }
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
