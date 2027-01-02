package tr.mehaz.app

import tr.mehaz.app.core.designsystem.MehazGlassSurface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.arama.SorGecmisi
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.mehazTween
import tr.mehaz.app.kutuphane.EskiSorular

/**
 * Araştır (2.0.0, K69; 3.0.0 K76): Bul: kelime araması (Lafız: tam ifade / tüm kelimeler), Türkçe ve Arapça kitaplarda; yapay zekâ kullanmaz.
 *
 * + panelinde Bul · Sor. Sor aynı kutuyu ve aynı sonuç düzenini kullanır; üstte kitaplardan cevap (K101).
 *
 * - Arama yokken: Me'haz logosu, altında Arapça adı, hemen altında arama kutusu; üçü birlikte ekranın ortasında (biraz
 *   yukarıda). Klavye açılınca grup klavyenin üstünde kalan alanın ortasına kayar.
 * - Kutu dokunulmadan ve boşken ince (+ · yazı · ara); dokununca genişler: yazı satırı, altında + ve seçenek hapı.
 * - + ve seçenek hapı Arama seçenekleri panelini açar (klavye kapanır); panel kapanınca kutuya odak verilir ve
 *   klavye kendiliğinden yeniden açılır.
 * - Kutu dışına dokununca ya da aşağı kaydırınca klavye kapanır (MainActivity kökü, KlavyeDokunma.kt).
 * - Arama yapılınca (2.1.0, K70) kutu daralıp en üste yerleşir, solunda yuvarlak geri oku; sonuçlar altında
 *   listelenir, alt çubuk gizlenir. Geri oku ya da geri hareketi ana ekrana (logo ve kutu) döndürür.
 */
@Composable
fun AramaEkrani(
    padding: PaddingValues,
    ara: AraState,
    panelAcik: Boolean,
    onSecenekler: () -> Unit,
    onOpenBulgu: (kitap: String, sayfaNo: Int, terimler: List<String>) -> Unit,
    /** Ayarlar › Yapay zekâ. */
    onYapayZeka: () -> Unit,
) {
    val context = LocalContext.current
    val klavye = LocalSoftwareKeyboardController.current
    val klavyeKapat = rememberKlavyeKapat()
    val odakIstegi = remember { FocusRequester() }
    var odakli by remember { mutableStateOf(false) }
    // Seçenekler paneli açılırken klavye kapanır; panel kapanınca kutuya dönülür ve klavye yeniden açılır.
    var klavyeGeriAcilsin by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(panelAcik) {
        if (!panelAcik && klavyeGeriAcilsin) {
            klavyeGeriAcilsin = false
            withFrameNanos { }
            runCatching { odakIstegi.requestFocus() }
            klavye?.show()
        }
    }
    LaunchedEffect(ara.odakIste) {
        if (ara.odakIste) {
            withFrameNanos { }
            runCatching { odakIstegi.requestFocus() }
            klavye?.show()
            ara.odakIste = false
        }
    }
    val seceneklereGit = {
        klavyeGeriAcilsin = true
        klavyeKapat()
        onSecenekler()
    }
    val gonder = {
        if (ara.sorgu.isNotBlank()) {
            ara.sorgu = ara.sorgu.trim()
            ara.ara(context)
        }
        klavyeKapat()
    }

    val kutu: @Composable (Modifier, Boolean) -> Unit = { mod, genis ->
        Box(mod.klavyeAlani()) {
            AramaKutusu(
                ara = ara,
                odakIstegi = odakIstegi,
                genis = genis,
                ince = ara.gonderildi,
                onOdak = { odakli = it; if (!it) ara.devamBirak() },
                onGonder = gonder,
                onSecenekler = seceneklereGit,
            )
        }
    }
    // Sonuç ekranı: üstte sabit geri oku ve dar kutu, sonuçlar altından kayar.
    if (ara.gonderildi) return SayfaDuzeni(padding, ust = {
        UstSatir {
            CamDugme(MehazIcons.arrowLeft, "Geri") {
                klavyeKapat()
                ara.kapat()
            }
            kutu(Modifier.weight(1f), false)
        }
    }) { bosluk -> BulSonuclari(ara, bosluk, onOpenBulgu, onYapayZeka) }

    val yon = LocalLayoutDirection.current
    // Klavyenin alt çubuktan taşan boyu; klavyenin yalnız son yeri bilindiği için kutu oraya kendisi kayar (K108).
    val yogunluk = LocalDensity.current
    val tasan = WindowInsets.ime.getBottom(yogunluk) - WindowInsets.navigationBars.getBottom(yogunluk) - with(yogunluk) { ALT_CUBUK.roundToPx() }
    val klavyePayi by animateIntAsState(tasan.coerceAtLeast(0), mehazTween(MehazTokens.MotionMs.MICRO), label = "klavyePayi")
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = padding.calculateStartPadding(yon), end = padding.calculateEndPadding(yon), top = padding.calculateTopPadding())
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .padding(bottom = MehazTokens.Space.S.dp + ALT_CUBUK)
            .layout { icerik, k ->
                val p = icerik.measure(k.offset(vertical = -klavyePayi))
                layout(p.width, p.height + klavyePayi) { p.place(0, 0) }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Sor'da kutuya dokununca eski sorular (K104); yer açılsın diye logo ve ad çekilir.
        var listeAcik by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(odakli) { if (odakli) listeAcik = true }
        val sorda = ara.mod == AraModu.SOR && listeAcik
        val eskiler = if (sorda) remember(EskiSorular.liste, ara.sorgu) { SorGecmisi.benzer(EskiSorular.liste, ara.sorgu, if (ara.sorgu.isBlank()) EskiSorular.liste.size else BENZER) } else emptyList()
        BackHandler(eskiler.isNotEmpty()) { listeAcik = false; klavyeKapat() }
        if (eskiler.isEmpty()) {
            Spacer(Modifier.weight(1f))
            // 3.3.1 (K86): Bul ve Sor aynı ekrandır; yalnız kutudaki yazı değişir.
            Image(
                painter = painterResource(if (LocalMehazColors.current.isDark) MehazIcons.markDark else MehazIcons.markLight),
                contentDescription = null,
                modifier = Modifier.size(width = 64.dp, height = 72.dp),
            )
            Spacer(Modifier.height(MehazTokens.Space.XL.dp))
            // "مأخذ", talik hattı (K108).
            Icon(painterResource(MehazIcons.hat), contentDescription = AppInfo.NAME, tint = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(MehazTokens.Space.XXL.dp))
        } else Spacer(Modifier.height(MehazTokens.Space.L.dp))
        kutu(Modifier, odakli || ara.sorgu.isNotEmpty())
        if (ara.mod == AraModu.SOR) SorHazirligi(onYapayZeka)
        if (eskiler.isNotEmpty()) EskiSoruListesi(eskiler, hepsi = ara.sorgu.isBlank(), Modifier.weight(1f).fillMaxWidth()) {
            klavyeKapat()
            ara.eskiSoru(context, it)
        } else {
            Spacer(Modifier.weight(1.25f))
        }
    }
}

/** Yazarken gösterilen en çok benzer soru. */
private const val BENZER = 5
private val DUGME = 44.dp
private val INCE_DUGME = 40.dp
private val HAP = 36.dp

/** Arama kutusu: ince (+ · yazı · ara) ya da geniş (yazı satırı; altında + · seçenek hapı · ara). */
@Composable
private fun AramaKutusu(
    ara: AraState,
    odakIstegi: FocusRequester,
    genis: Boolean,
    /** Sonuç ekranının üst satırı: düğmeler 40dp, kutu 48dp (K71). */
    ince: Boolean = false,
    onOdak: (Boolean) -> Unit,
    onGonder: () -> Unit,
    onSecenekler: () -> Unit,
) {
    val renkler = MaterialTheme.colorScheme
    val ekstra = LocalMehazColors.current
    val dugme = if (ince) INCE_DUGME else DUGME
    val yazi: @Composable (Modifier) -> Unit = { mod ->
        val (deger, degis) = imlecSonda(ara.sorgu) { ara.sorgu = it.replace('\n', ' ') }
        BasicTextField(
            value = deger, onValueChange = degis,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = renkler.onSurface),
            cursorBrush = SolidColor(renkler.primary),
            singleLine = ara.mod != AraModu.SOR || !genis,
            maxLines = if (ara.mod != AraModu.SOR || !genis) 1 else 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onGonder() }),
            modifier = mod,
            decorationBox = { ic ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (ara.sorgu.isEmpty()) Text(if (ara.onceki != null) "Devam sorunu yaz" else when (ara.mod) { AraModu.SOR -> "Sorunu yaz"; AraModu.BUL -> "Kelime veya ifade" }, style = MaterialTheme.typography.bodyLarge, color = renkler.onSurfaceVariant)
                    ic()
                }
            },
        )
    }
    val arti: @Composable () -> Unit = {
        Surface(
            shape = CircleShape,
            color = renkler.surfaceVariant,
            modifier = Modifier.size(dugme).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Arama seçenekleri", onClick = onSecenekler),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(MehazIcons.plus), contentDescription = "Arama seçenekleri", tint = renkler.onSurface, modifier = Modifier.size(24.dp))
            }
        }
    }
    val araDugmesi: @Composable () -> Unit = {
        Surface(
            shape = CircleShape,
            color = renkler.primary,
            modifier = Modifier
                .size(dugme)
                .clip(CircleShape)
                .semantics { contentDescription = "Ara" }
                .clickable(role = Role.Button, onClick = onGonder),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(MehazIcons.arrowUp),
                    contentDescription = null,
                    tint = renkler.onPrimary,
                    modifier = Modifier.size(22.dp).alpha(if (ara.sorgu.isNotBlank()) 1f else 0.6f),
                )
            }
        }
    }
    val sekil = RoundedCornerShape(if (genis) 28.dp else 50.dp)
    MehazGlassSurface(sekil, Modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.padding(if (genis) MehazTokens.Space.S.dp else if (ince) 4.dp else 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!genis) {
                    arti()
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                }
                yazi(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = if (genis) MehazTokens.Space.S.dp else 0.dp, vertical = if (genis) MehazTokens.Space.M.dp else if (ince) 4.dp else 8.dp)
                        .focusRequester(odakIstegi)
                        .onFocusChanged { onOdak(it.isFocused) },
                )
                if (genis && ara.sorgu.isNotEmpty()) {
                    // Yazılanı tek dokunuşla siler (yeni arama için).
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(DUGME)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = "Yazılanı sil") {
                                ara.sorgu = ""
                                runCatching { odakIstegi.requestFocus() }
                            },
                    ) {
                        Surface(shape = CircleShape, color = renkler.surfaceVariant, modifier = Modifier.size(26.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(MehazIcons.close), contentDescription = "Yazılanı sil", tint = renkler.onSurfaceVariant, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
                if (!genis) {
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    araDugmesi()
                }
            }
            if (genis) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = MehazTokens.Space.S.dp)) {
                    arti()
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    // Seçenek özeti: "Lafız · Tam ifade" (+ kapsam ve süzgeç); dokununca Arama seçenekleri.
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, ekstra.hairline),
                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClickLabel = "Arama seçenekleri", onClick = onSecenekler),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.height(HAP).padding(horizontal = MehazTokens.Space.M.dp)) {
                                Text(ara.ozet, style = MaterialTheme.typography.bodyMedium, color = renkler.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    araDugmesi()
                }
            }
        }
    }
}

