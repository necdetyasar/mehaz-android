package tr.mehaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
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
import tr.mehaz.app.core.designsystem.kalin
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp

@Composable
fun ScreenColumn(padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // adjustResize ile pencere kaydırılmaz: klavye açıkken alan klavyenin üstünde biter, odaktaki kutu görünür kalır.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp),
            content = content,
        )
        // 2.4.0 (K73): kaydırılan içerik saydam durum çubuğunun altında yazıyla çakışmasın diye zemin renginde şerit.
        DurumSeridi()
    }
}

@Composable
private fun DurumSeridi() = androidx.compose.foundation.layout.Box(
    Modifier
        .fillMaxWidth()
        .windowInsetsTopHeight(androidx.compose.foundation.layout.WindowInsets.statusBars)
        .background(MaterialTheme.colorScheme.background),
)

/** [ScreenColumn]'un uzun listeler için olanı: yalnız görünen satırlar çizilir (3.5.0, K92). */
@Composable
fun ScreenList(padding: PaddingValues, yer: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(), content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.lazy.LazyColumn(
            state = yer,
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp),
            content = content,
        )
        DurumSeridi()
    }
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
fun CardColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = MehazTokens.Space.S.dp), content = content)
    }
}

@Composable
fun MehazIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(icon), contentDescription = description, modifier = Modifier.size(24.dp))
    }
}

/**
 * Alt sayfa başlığı (K60): sol üstte yuvarlak içinde geri oku, yanında başlık. Ok ve geri hareketi bir önceki
 * sayfaya döner.
 */
@Composable
fun SubpageHeader(title: String, onBack: () -> Unit, sag: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        YuvarlakDugme(MehazIcons.arrowLeft, "Geri", onBack)
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        // K72: alt sayfa başlığı Claude'daki gibi orta boy (sekme başlığından küçük).
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        sag?.invoke()
    }
}

/** Eşit genişlikte sekmeler, tek hap içinde; büyük yazıda yazı küçülür, taşmaz. */
@Composable
internal fun <T> HapSekmeler(secenekler: List<Pair<T, String>>, secili: T, onSec: (T) -> Unit) {
    Surface(shape = RoundedCornerShape(percent = 50), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp).selectableGroup()) {
            secenekler.forEach { (deger, ad) ->
                val on = deger == secili
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .background(if (on) LocalMehazColors.current.selected else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(percent = 50))
                        .selectable(selected = on, role = Role.Tab, onClick = { onSec(deger) })
                        .padding(horizontal = 4.dp),
                ) {
                    BasicText(
                        ad,
                        style = MaterialTheme.typography.labelLarge.kalin().copy(color = MaterialTheme.colorScheme.onSurface),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                    )
                }
            }
        }
    }
}

/** Geniş hap biçimli arama alanı (en az 56dp). */
@Composable
fun MehazSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    alanModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().height(height).klavyeAlani(),
        shape = RoundedCornerShape(percent = 50),
        color = colors.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
    ) {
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

/** Beyaz yuvarlak simge düğmesi (sol üst geri, Kütüphane ⚙). */
@Composable
fun YuvarlakDugme(@DrawableRes icon: Int, aciklama: String, onClick: () -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tr.mehaz.app.core.designsystem.LocalMehazColors.current.border),
        // Dokunma alanı 48dp'nin altına düşmesin diye dışta boşluk.
        modifier = Modifier.padding(2.dp).size(44.dp).clickable(role = Role.Button, onClickLabel = aciklama, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = aciklama, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * Başlık satırındaki yuvarlak simge düğmesi (K71): 40dp, ince çerçeveli; sonuç satırındaki düğmelerle aynı.
 * Dokunma alanı 48dp.
 */
@Composable
fun BaslikDugmesi(@DrawableRes icon: Int, aciklama: String, secili: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = aciklama, onClick = onClick), contentAlignment = Alignment.Center) {
        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = if (secili) LocalMehazColors.current.selected else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, LocalMehazColors.current.border),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), contentDescription = aciklama, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            }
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
                "İnternete yalnız iki iş için bağlanır: Şamile'den kitap indirirken ve yapay zekâ için.",
                "Kitaplarının sayfaları ve Sor'a yazdığın soru, anahtarını girdiğin yapay zekâ şirketlerine gider. Ücretsiz kullanımda şirket bunları kendi ürünleri için kullanabilir.",
                "Yapay zekâ anahtarın bu telefonda şifreli durur; yedeğe ve kayıtlara yazılmaz.",
                "Yazı kutularında klavye öğrenmez (Gboard'da gizli kip simgesi görünür).",
                "Kopyaladığın metin “hassas” işaretlenir; son uygulamalar ekranında içerik gizlenir.",
                "Dikkat: klavyenin kendi mikrofonuyla (sesle yazma) söylediğin, klavyenin şirketine gidebilir.",
            ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
