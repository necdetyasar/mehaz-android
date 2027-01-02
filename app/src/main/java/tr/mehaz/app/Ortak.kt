package tr.mehaz.app

import tr.mehaz.app.core.designsystem.mehazGlassSource
import tr.mehaz.app.core.designsystem.rememberMehazGlassState
import tr.mehaz.app.core.designsystem.MehazGlassSurface
import tr.mehaz.app.core.designsystem.MehazKatman
import tr.mehaz.app.core.designsystem.LocalMehazKatman
import tr.mehaz.app.core.designsystem.LocalMehazGlass
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.background
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp

/**
 * Sayfa düzeni (4.3.0, K106): [ust] yerinde durur, içerik altından kayar ve başlığa yaklaşırken söner. Başlıktaki cam düğmeler
 * altlarından geçen içeriği bulanık gösterir. [icerik]'e verilen boşluk başlığın boyunu da içerir.
 */
@Composable
internal fun SayfaDuzeni(padding: PaddingValues, ust: @Composable ColumnScope.() -> Unit, icerik: @Composable (PaddingValues) -> Unit) {
    val cam = rememberMehazGlassState(LocalMehazGlass.current?.enabled == true)
    val zemin = MaterialTheme.colorScheme.background
    val yon = LocalLayoutDirection.current
    val bas = padding.calculateStartPadding(yon)
    val son = padding.calculateEndPadding(yon)
    SubcomposeLayout(Modifier.fillMaxSize()) { k ->
        val baslik = subcompose("ust") {
            CompositionLocalProvider(LocalMehazKatman provides MehazKatman.Baslik(cam)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            // Başlığın ve saatin arkası dolu: kayan yazı oradan görünmez (K107); altında kısa bir sönme.
                            val boy = size.height + 8.dp.toPx()
                            drawRect(Brush.verticalGradient((size.height - 10.dp.toPx()) / boy to zemin, 1f to zemin.copy(alpha = 0f), endY = boy), size = Size(size.width, boy))
                        }
                        .padding(start = bas, end = son, top = padding.calculateTopPadding(), bottom = MehazTokens.Layout.CARD_GAP.dp),
                    verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp),
                    content = ust,
                )
            }
        }.map { it.measure(k.copy(minHeight = 0)) }
        val boy = baslik.maxOfOrNull { it.height } ?: 0
        val govde = subcompose("icerik") {
            CompositionLocalProvider(LocalMehazKatman provides MehazKatman.Icerik) {
                // adjustResize ile pencere kaydırılmaz: klavye açıkken alan klavyenin üstünde biter, odaktaki kutu görünür kalır.
                Box(Modifier.fillMaxSize().mehazGlassSource(cam).imePadding()) {
                    icerik(PaddingValues(start = bas, end = son, top = boy.toDp() + MehazTokens.Space.XS.dp, bottom = padding.calculateBottomPadding()))
                }
            }
        }.map { it.measure(k) }
        layout(k.maxWidth, k.maxHeight) {
            govde.forEach { it.place(0, 0) }
            baslik.forEach { it.place(0, 0) }
        }
    }
}

@Composable
fun ScreenColumn(padding: PaddingValues, ust: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) = SayfaDuzeni(padding, ust) { ic ->
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ic),
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp),
        content = content,
    )
}

/** [ScreenColumn]'un uzun listeler için olanı: yalnız görünen satırlar çizilir (3.5.0, K92). */
@Composable
fun ScreenList(padding: PaddingValues, ust: @Composable ColumnScope.() -> Unit, yer: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) = SayfaDuzeni(padding, ust) { ic ->
    LazyColumn(
        state = yer,
        modifier = Modifier.fillMaxSize(),
        contentPadding = ic,
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp),
        content = content,
    )
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        // K71: bütün sekme başlıkları aynı yükseklikte (yanındaki 48dp düğmelerle hizalı).
        modifier = modifier
            .heightIn(min = 48.dp)
            .wrapContentHeight(Alignment.CenterVertically)
            .semantics { heading() },
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
fun CardColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Kart(modifier) {
    Column(Modifier.padding(vertical = MehazTokens.Space.S.dp), content = content)
}

/** Kart: düz yüzey, ince kenar (cam değil; TASARIM.md 5). */
@Composable
fun Kart(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Surface(
    shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, LocalMehazColors.current.hairline),
    modifier = modifier.fillMaxWidth(),
    content = content,
)

/** Uzun listede tek satırın çizdiği kart parçası: [ilk] üst, [son] alt köşeleri yuvarlar; aradakiler yalnız yan kenarları çizer. */
@Composable
internal fun KartParcasi(ilk: Boolean, son: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val kenar = LocalMehazColors.current.hairline
    val zemin = MaterialTheme.colorScheme.surface
    val r = MehazTokens.Radius.CARD.dp
    val sekil = RoundedCornerShape(topStart = if (ilk) r else 0.dp, topEnd = if (ilk) r else 0.dp, bottomStart = if (son) r else 0.dp, bottomEnd = if (son) r else 0.dp)
    Box(
        modifier.fillMaxWidth().clip(sekil).drawWithContent {
            // Kenar, öbür satırlara doğru uzatılmış tek kartın bu satıra düşen parçasıdır.
            val k = 1.dp.toPx()
            val tasma = r.toPx() * 2
            val yukari = if (ilk) 0f else tasma
            val boy = size.height + yukari + if (son) 0f else tasma
            drawRect(zemin)
            drawContent()
            drawRoundRect(
                kenar, topLeft = Offset(k / 2, k / 2 - yukari), size = Size(size.width - k, boy - k),
                cornerRadius = CornerRadius(r.toPx() - k / 2), style = Stroke(k),
            )
        },
    ) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface, content = content) }
}

/** Kart satırları arasındaki, yazının hizasından başlayan ince çizgi. */
@Composable
internal fun KartAyraci(bas: Dp = MehazTokens.Space.XL.dp) =
    HorizontalDivider(Modifier.padding(start = bas, end = MehazTokens.Space.XL.dp), color = LocalMehazColors.current.hairline)

@Composable
fun MehazIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(icon), contentDescription = description, modifier = Modifier.size(24.dp))
    }
}

/** Alt sayfa başlığı (K60): solda geri düğmesi, yanında başlık, sağda sayfanın kendi düğmeleri. Ok ve geri hareketi bir önceki sayfaya döner. */
@Composable
fun SubpageHeader(title: String, onBack: () -> Unit, sag: (@Composable () -> Unit)? = null) = UstSatir {
    CamDugme(MehazIcons.arrowLeft, "Geri", onClick = onBack)
    Spacer(Modifier.width(MehazTokens.Space.XS.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).semantics { heading() },
    )
    sag?.invoke()
}

/** Sayfa üstü: başlık ve aralarında 8dp olan cam düğmeler. */
@Composable
fun UstSatir(icerik: @Composable RowScope.() -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), content = icerik)

/** Eşit genişlikte sekmeler, tek hap içinde; büyük yazıda yazı küçülür, taşmaz. */
@Composable
internal fun <T> HapSekmeler(secenekler: List<Pair<T, String>>, secili: T, onSec: (T) -> Unit) {
    val hap = RoundedCornerShape(percent = 50)
    MehazGlassSurface(hap, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp).selectableGroup()) {
            secenekler.forEach { (deger, ad) ->
                val on = deger == secili
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(hap)
                        .background(if (on) seciliHap() else Color.Transparent)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSec(deger) })
                        .padding(horizontal = 4.dp),
                ) {
                    BasicText(
                        ad,
                        style = MaterialTheme.typography.labelLarge.copy(color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                    )
                }
            }
        }
    }
}

/** Camın üstündeki seçili hapın zemini. */
@Composable
internal fun seciliHap(): Color = if (LocalMehazColors.current.isDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)

/** Geniş hap biçimli cam arama alanı. */
@Composable
fun MehazSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    alanModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    MehazGlassSurface(RoundedCornerShape(percent = 50), modifier.fillMaxWidth().height(height).klavyeAlani()) {
        Row(
            modifier = Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.XS.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(MehazIcons.search),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.weight(1f).then(alanModifier),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        }
                        inner()
                    }
                },
            )
            if (value.isNotEmpty()) {
                MehazIconButton(MehazIcons.close, "Temizle", onClear)
            } else {
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
            }
        }
    }
}

/**
 * Açıklama ve not (1.23.0, K64): küçük, italik, soluk; ana yazıdan ayırt edilir. Kısa tutulur (bir iki cümle).
 */
@Composable
fun Not(
    metin: String,
    modifier: Modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp),
    renk: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        metin,
        style = MaterialTheme.typography.bodySmall,
        color = renk,
        modifier = modifier,
    )
}

/**
 * Yumuşak, geniş gölge (1.23.0, K64): yazma kutusu ve alt çubuktaki seçili hap için. Malzeme gölgesinden açık;
 * kenarda hafif bir hale gibi görünür.
 */
fun Modifier.yumusakGolge(sekil: androidx.compose.ui.graphics.Shape, yukseklik: Dp = 10.dp, koyuluk: Float = 0.10f): Modifier =
    this.shadow(
        elevation = yukseklik,
        shape = sekil,
        clip = false,
        ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = koyuluk),
        spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = koyuluk),
    )

/** Sayfa üstündeki bütün simge düğmeleri (4.3.0, K106): 48dp, yuvarlak köşeli cam kare. */
@Composable
fun CamDugme(@DrawableRes icon: Int, aciklama: String, secili: Boolean = false, onClick: () -> Unit) {
    val sekil = RoundedCornerShape(MehazTokens.Radius.FIELD.dp)
    MehazGlassSurface(sekil, Modifier.size(48.dp)) {
        Box(
            Modifier.clip(sekil).background(if (secili) seciliHap() else Color.Transparent).clickable(role = Role.Button, onClickLabel = aciklama, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = aciklama, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
        }
    }
}

/** Ayarlar › Hakkında › Gizlilik (K60): kullanıcıya açık bilgi; ayar değil. */
@Composable
fun GizlilikMetni() {
    CardColumn {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Notların, vurguların ve Defterim yalnız bu telefonda durur; hiçbir yere gönderilmez.",
                "İnternete iki iş için bağlanır: yapay zekâya sormak ve Hugging Face'ten kitap ya da telefon modeli indirmek. Oradan yalnız okunur, hiçbir şey yazılmaz.",
                "Kitaplarının sayfaları ve Sor'a yazdığın soru, anahtarını girdiğin yapay zekâ şirketlerine gider. Ücretsiz kullanımda şirket bunları kendi ürünleri için kullanabilir.",
                "Yapay zekâ ve Hugging Face anahtarların bu telefonda şifreli durur; yedeğe ve kayıtlara yazılmaz.",
                "Yazı kutularında klavye öğrenmez (Gboard'da gizli kip simgesi görünür).",
                "Kopyaladığın metin “hassas” işaretlenir; son uygulamalar ekranında içerik gizlenir.",
                "Dikkat: klavyenin kendi mikrofonuyla (sesle yazma) söylediğin, klavyenin şirketine gidebilir.",
            ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
