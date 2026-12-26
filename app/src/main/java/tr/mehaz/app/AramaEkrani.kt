package tr.mehaz.app

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.union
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar

/**
 * Araştır (2.0.0, K69; 3.0.0 K76): Bul: kelime araması (Lafız: tam ifade / tüm kelimeler), Türkçe ve Arapça kitaplarda; yapay zekâ kullanmaz.
 *
 * + panelinde Bul · Sor. Sor aynı kutuyu ve aynı sonuç düzenini kullanır, anlamca arar.
 *
 * - Arama yokken: Me'haz logosu, altında adı, hemen altında arama kutusu; üçü birlikte ekranın ortasında (biraz
 *   yukarıda). Klavye açılınca grup klavyenin üstünde kalan alanın ortasına kayar; alt çubuk gizlenir ([MehazApp]).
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
    altBosluk: Dp,
    panelAcik: Boolean,
    onSecenekler: () -> Unit,
    onOpenBulgu: (kitap: String, sayfaNo: Int, terimler: List<String>) -> Unit,
    /** Ayarlar › Arama ve Ayarlar › Modeller. */
    onAramaAyari: () -> Unit,
    onModeller: () -> Unit,
) {
    val context = LocalContext.current
    val klavye = LocalSoftwareKeyboardController.current
    val odak = LocalFocusManager.current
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
    val seceneklereGit = {
        klavyeGeriAcilsin = true
        odak.clearFocus()
        klavye?.hide()
        onSecenekler()
    }
    val gonder = {
        if (ara.sorgu.isNotBlank()) {
            ara.sorgu = ara.sorgu.trim()
            ara.ara(context)
        }
        klavye?.hide()
        odak.clearFocus()
    }

    val yon = LocalLayoutDirection.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = padding.calculateStartPadding(yon), end = padding.calculateEndPadding(yon), top = padding.calculateTopPadding())
            // Altta klavye açıksa klavye, değilse gezinme çubuğu kadar boşluk; klavye kapalıyken alt çubuk payı.
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom))
            .padding(bottom = MehazTokens.Space.S.dp + altBosluk),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val kutu: @Composable (Modifier, Boolean) -> Unit = { mod, genis ->
            Box(mod.klavyeAlani()) {
                AramaKutusu(
                    ara = ara,
                    odakIstegi = odakIstegi,
                    genis = genis,
                    ince = ara.gonderildi,
                    onOdak = { odakli = it },
                    onGonder = gonder,
                    onSecenekler = seceneklereGit,
                )
            }
        }
        if (ara.gonderildi) {
            // Sonuç ekranı: üstte geri oku ve dar kutu, altında sonuçlar.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = MehazTokens.Space.S.dp, bottom = MehazTokens.Space.XS.dp),
            ) {
                // K71: geri, + ve ↑ aynı boyda (40dp) üç yuvarlak; kutu onlardan çok az (4dp) taşar.
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalMehazColors.current.border),
                    modifier = Modifier
                        .size(INCE_DUGME)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Geri") {
                            odak.clearFocus()
                            klavye?.hide()
                            ara.kapat()
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painterResource(MehazIcons.arrowLeft), contentDescription = "Geri", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                kutu(Modifier.weight(1f), false)
            }
            BulSonuclari(ara, Modifier.weight(1f).fillMaxWidth(), onOpenBulgu, onAramaAyari, onModeller)
        } else if (ara.mod == AraModu.TERCUME) {
            kutu(Modifier.padding(top = MehazTokens.Space.S.dp), false)
            TercumeKitaplari(ara.sorgu, Modifier.weight(1f).fillMaxWidth())
        } else {
            Spacer(Modifier.weight(1f))
            // 3.3.1 (K86): Bul ve Sor aynı ekrandır; yalnız kutudaki yazı değişir.
            Image(
                painter = painterResource(if (LocalMehazColors.current.isDark) MehazIcons.markDark else MehazIcons.markLight),
                contentDescription = null,
                modifier = Modifier.size(width = 64.dp, height = 72.dp),
            )
            Spacer(Modifier.height(MehazTokens.Space.L.dp))
            Text("Me'haz", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(MehazTokens.Space.XL.dp))
            kutu(Modifier, odakli || ara.sorgu.isNotEmpty())
            if (ara.mod == AraModu.SOR) SorHazirligi(onAramaAyari, onModeller)
            if (ara.sorgu.isEmpty() && !odakli && (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar?.isNotEmpty() == true) Ornekler(ara.mod) { ara.sorgu = it; ara.ara(context) }
            Spacer(Modifier.weight(1.25f))
        }
    }
}

/** Tercüme kipi (K99): Arapça kitaplar, son okunan önce; dokununca okuyucu tercümesi açık başlar. */
@Composable
private fun TercumeKitaplari(sorgu: String, modifier: Modifier) {
    val context = LocalContext.current
    val hepsi = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
    val arapca = remember(hepsi) { hepsi.filter { it.dil == "ar" }.sortedWith(compareByDescending<tr.mehaz.app.core.database.kitap.KitapKaydi> { it.konumZamani ?: 0 }.thenByDescending { it.eklenme }) }
    val gorunen = remember(arapca, sorgu) { KutuphaneListesi.ara(arapca, sorgu) }
    val renkler = MaterialTheme.colorScheme
    androidx.compose.foundation.lazy.LazyColumn(modifier, contentPadding = PaddingValues(vertical = MehazTokens.Space.L.dp)) {
        if (gorunen.isEmpty()) item { Text(if (arapca.isEmpty()) "Henüz Arapça kitap yok" else "Bulunamadı", style = MaterialTheme.typography.bodyLarge, color = renkler.onSurfaceVariant) }
        ayarGrubu(gorunen, { it.id }) { k ->
            AyarSatiri(
                null, listOfNotNull(k.baslik, k.cilt).joinToString(" · "),
                alt = listOfNotNull(k.muellif, k.konum?.let { konumYazisi(k, it) }).joinToString(" · "),
                onClick = { tr.mehaz.app.okuyucu.OkuyucuActivity.ac(context, k.id, tercume = true) }, ileri = true,
            )
        }
    }
}

/** Kutu boşken dokunup denenecek üç örnek (3.5.0, K92). */
@Composable
private fun Ornekler(mod: AraModu, onSec: (String) -> Unit) {
    val l = if (mod == AraModu.SOR) listOf("Sabır neden önemlidir?", "Gıybetten nasıl korunulur?", "İlim öğrenmenin fazileti nedir?") else listOf("sabır", "ihlas", "tevekkül")
    val satir: @Composable (String) -> Unit = { s ->
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, border = BorderStroke(0.5.dp, LocalMehazColors.current.border), modifier = Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClickLabel = "Ara") { onSec(s) }) {
            Text(s, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = 10.dp))
        }
    }
    Spacer(Modifier.height(MehazTokens.Space.L.dp))
    if (mod == AraModu.SOR) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) { l.forEach { satir(it) } }
    else Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) { l.forEach { satir(it) } }
}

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
                    if (ara.sorgu.isEmpty()) Text(when (ara.mod) { AraModu.SOR -> "Sorunu yaz"; AraModu.BUL -> "Kelime veya ifade"; AraModu.TERCUME -> "Tercüme edilecek kitap" }, style = MaterialTheme.typography.bodyLarge, color = renkler.onSurfaceVariant)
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
    Surface(
        shape = sekil,
        color = renkler.surface,
        border = BorderStroke(0.5.dp, ekstra.border.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().yumusakGolge(sekil, yukseklik = 6.dp, koyuluk = 0.12f).animateContentSize(),
    ) {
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
                            border = BorderStroke(1.dp, ekstra.border),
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

