package tr.mehaz.app

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDirection
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AraScreen(
    padding: PaddingValues,
    state: AraState,
    onOpenOptions: () -> Unit,
    onOpenBulgu: (kitap: String, sayfaNo: Int, terimler: List<String>) -> Unit,
    panelAcik: Boolean = false,
    /** Görev 6.5c: aranan ifadeyi Mim › Tahkik'e soru olarak taşır. */
    onMimeSor: (String) -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val submit = {
        if (state.sorgu.isNotBlank()) {
            state.ara(context)
            focus.clearFocus()
        }
    }
    val clear = {
        state.sorgu = ""
        state.kapat()
    }
    // + / seçenek hapı: arama seçenekleri açılırken klavye kapanır. Panel kapanınca, klavye önceden
    // açıktıysa arama kutusuna basmadan kendiliğinden yeniden açılır.
    val klavye = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val odakIstegi = remember { FocusRequester() }
    var odakli by remember { mutableStateOf(false) }
    var klavyeAcikti by remember { mutableStateOf(false) }
    val imeAcik = WindowInsets.isImeVisible
    val secenekleriAc = {
        klavyeAcikti = odakli && imeAcik
        klavye?.hide()
        focus.clearFocus()
        onOpenOptions()
    }
    LaunchedEffect(panelAcik) {
        if (!panelAcik && klavyeAcikti) {
            klavyeAcikti = false
            withFrameNanos { }
            runCatching { odakIstegi.requestFocus() }
            klavye?.show()
        }
    }
    // Kutu dışına dokununca / aşağı kaydırınca klavye gizlenir: MainActivity kökünde (KlavyeDokunma.kt).
    val alan = Modifier
        .focusRequester(odakIstegi)
        .onFocusChanged { odakli = it.isFocused }
    Box(Modifier.fillMaxSize()) {
        if (!state.gonderildi) {
            AraBaslangic(padding, state, submit, secenekleriAc, alan)
        } else {
            AraSonuclar(padding, state, submit, clear, secenekleriAc, onOpenBulgu, alan, onMimeSor)
        }
    }
}

@Composable
private fun AraBaslangic(
    padding: PaddingValues,
    state: AraState,
    submit: () -> Unit,
    onOpenOptions: () -> Unit,
    alan: Modifier,
) {
    val dark = LocalMehazColors.current.isDark
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.7f))
        Image(
            painter = painterResource(if (dark) MehazIcons.markDark else MehazIcons.markLight),
            contentDescription = null,
            modifier = Modifier.size(width = 58.dp, height = 64.dp),
        )
        Spacer(Modifier.height(MehazTokens.Space.M.dp))
        Text(
            text = AppInfo.NAME,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(MehazTokens.Space.XXL.dp))
        AramaKutusu(
            value = state.sorgu,
            onValueChange = { state.sorgu = it },
            ozet = state.ozet,
            onOpenOptions = onOpenOptions,
            onSearch = submit,
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            alanModifier = alan,
        )
        val context = LocalContext.current
        val gecmis = AramaGecmisi.liste
        if (AramaGecmisi.acik && gecmis.isNotEmpty() && state.sorgu.isEmpty()) {
            Spacer(Modifier.height(MehazTokens.Space.L.dp))
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Son aramalar",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(start = MehazTokens.Space.S.dp),
                    )
                    TextButton(onClick = { AramaGecmisi.temizle(context) }) { Text("Geçmişi sil") }
                }
                gecmis.take(5).forEach { q ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                            .clickable(role = Role.Button) {
                                state.sorgu = q
                                submit()
                            },
                    ) {
                        Text(
                            q,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = MehazTokens.Space.S.dp),
                        )
                        IconButton(onClick = { AramaGecmisi.sil(context, q) }) {
                            Icon(painterResource(MehazIcons.close), contentDescription = "“$q” aramasını geçmişten sil", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * Sohbet kutusu biçimli arama alanı: üstte yazı, altta + (arama seçenekleri), seçim hapı ve ↑ (ara).
 * + ve hap aynı paneli açar: arama türü, eşleşme, ilim dalı.
 */
@Composable
private fun AramaKutusu(
    value: String,
    onValueChange: (String) -> Unit,
    ozet: String,
    onOpenOptions: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    alanModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalMehazColors.current
    Surface(
        modifier = modifier.klavyeAlani(),
        shape = RoundedCornerShape(28.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, extra.border),
    ) {
        Column(Modifier.padding(MehazTokens.Space.M.dp)) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                maxLines = 4,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .padding(horizontal = MehazTokens.Space.S.dp, vertical = MehazTokens.Space.S.dp)
                    .then(alanModifier),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text("Kelime veya ifade", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(MehazTokens.Space.S.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                YuvarlakDugme(
                    icon = MehazIcons.plus,
                    description = "Arama seçenekleri",
                    onClick = onOpenOptions,
                    filled = false,
                )
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Box(Modifier.weight(1f)) {
                    Surface(
                        onClick = onOpenOptions,
                        shape = RoundedCornerShape(percent = 50),
                        color = extra.selected,
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = 40.dp)) {
                            Text(
                                ozet,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                YuvarlakDugme(
                    icon = MehazIcons.arrowUp,
                    description = "Ara",
                    onClick = onSearch,
                    filled = true,
                    enabled = value.isNotBlank(),
                )
            }
        }
    }
}

@Composable
private fun YuvarlakDugme(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    filled: Boolean,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalMehazColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = when {
            !filled -> extra.selected
            enabled -> colors.onSurface
            else -> extra.selected
        },
        contentColor = if (filled && enabled) colors.surface else colors.onSurface,
        modifier = Modifier.size(MehazTokens.Layout.TOUCH_MIN.dp).semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp).alpha(if (enabled) 1f else 0.45f),
            )
        }
    }
}

@Composable
fun KucukSecim(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val extra = LocalMehazColors.current
    Surface(
        modifier = modifier
            .heightIn(min = 40.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(percent = 50),
        color = if (selected) extra.selected else MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, if (selected) extra.selected else extra.border),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = MehazTokens.Space.M.dp, vertical = MehazTokens.Space.S.dp),
            )
        }
    }
}

@Composable
private fun AraSonuclar(
    padding: PaddingValues,
    state: AraState,
    submit: () -> Unit,
    clear: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenBulgu: (String, Int, List<String>) -> Unit,
    alan: Modifier,
    onMimeSor: (String) -> Unit,
) {
    val dark = LocalMehazColors.current.isDark
    val context = LocalContext.current
    val sonuc = state.sonuc
    val satirlar = (sonuc as? AramaSonucu.Hazir)?.let {
        SonucDuzeni.satirlar(it.gruplar, state.bulgular, state.yukleniyor.keys, it.ozet.eksikKitaplar)
    }.orEmpty()
    val layoutDirection = LocalLayoutDirection.current
    LazyColumn(
        state = state.liste,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(layoutDirection),
            end = padding.calculateEndPadding(layoutDirection),
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding() + MehazTokens.Space.XL.dp,
        ),
    ) {
        item(key = "kutu") {
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(if (dark) MehazIcons.markDark else MehazIcons.markLight),
                        contentDescription = null,
                        modifier = Modifier.size(width = 26.dp, height = 29.dp),
                    )
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                    MehazSearchField(
                        value = state.sorgu,
                        onValueChange = { state.sorgu = it },
                        placeholder = "Kelime veya ifade",
                        onSearch = submit,
                        onClear = clear,
                        height = 48.dp,
                        alanModifier = alan,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    YuvarlakDugme(MehazIcons.plus, "Arama seçenekleri", onOpenOptions, filled = false)
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    Text(
                        text = state.ozet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpenOptions),
                    )
                }
                SonucDurumu(sonuc, onYenidenAra = { state.ara(context) }, onSuzgeciKaldir = { state.suzgeciKaldir(context) })
                if (sonuc is AramaSonucu.Hazir && sonuc.sorgu.ham.isNotBlank()) {
                    // Görev 6.5c: aranan ifade Mim › Tahkik'e soru olarak gider (kutuya yazılır; gönderen kullanıcıdır).
                    OutlinedButton(onClick = { onMimeSor(sonuc.sorgu.ham) }) {
                        Icon(painterResource(MehazIcons.mimHarf), contentDescription = null, modifier = Modifier.size(width = 10.dp, height = 22.dp))
                        Spacer(Modifier.width(MehazTokens.Space.S.dp))
                        Text("Mim'e sor")
                    }
                }
                Spacer(Modifier.height(MehazTokens.Space.XS.dp))
            }
        }
        items(satirlar, key = { it.anahtar }, contentType = { it::class }) { satir ->
            val h = sonuc as AramaSonucu.Hazir
            SonucSatiri(
                satir,
                terimler = h.sorgu.terimler,
                kip = h.sorgu.kip,
                nakil = h.nakil,
                onAc = { b -> onOpenBulgu(b.kitap, b.sayfaNo, h.sorgu.terimler) },
                onDevam = { state.devam(context, it) },
            )
        }
    }
}

/** Sonuç başlığı: sayı, kısmî uyarı, boş sonuç sebebi, arama sürüyor. */
@Composable
private fun SonucDurumu(sonuc: AramaSonucu, onYenidenAra: () -> Unit, onSuzgeciKaldir: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    when (sonuc) {
        AramaSonucu.Yok -> Unit
        AramaSonucu.Calisiyor -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Text("Aranıyor…", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        is AramaSonucu.Uyari -> Column {
            Text(sonuc.mesaj, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            if (sonuc.suzgeciKaldir) TextButton(onClick = onSuzgeciKaldir) { Text("Süzgeci kaldır") }
        }
        is AramaSonucu.Hazir -> {
            val o = sonuc.ozet
            val q = "“${sonuc.sorgu.ham.trim()}”"
            if (o.toplamSayfa > 0) {
                Text(
                    (if (sonuc.tur == AramaTuru.NAKIL) "$q için ${o.kitaplar.size} eserde ${sayi(o.toplamSayfa)} özgün pasaj"
                    else "$q için ${o.kitaplar.size} eserde ${sayi(o.toplamSayfa)} sayfa") +
                        (if (sonuc.tur == AramaTuru.HIBRIT) " · en ilgili sonuçlar" else "") +
                        if (o.kismi) " (kısmî)" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            if (sonuc.tur == AramaTuru.HIBRIT) {
                // ARAMA.md 7: anlam araması bütün eşleşmeleri bulmayı garanti etmez; ekranda belirtilir.
                Text(
                    buildString {
                        append("Hibrit: kelime ve anlam eşleşmeleri birlikte sıralandı. Anlam araması bütün eşleşmeleri bulmayı garanti etmez; tamamı için Lafız.")
                        sonuc.anlamDurumu?.takeIf { !it.hazir }?.let {
                            append(" Anlam dizini kısmî: ${sayi(it.hazirSayfa)} / ${sayi(it.toplamSayfa)} sayfa.")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            if (sonuc.tur == AramaTuru.NAKIL) {
                // Görev 6.4 / K50: kapı yalnız biçim ve kaynak denetimi yapar.
                Text(
                    buildString {
                        append("Nakil: yalnız kütüphanedeki kitaplardan, birebir alıntı. Otomatik kontrol, sahihlik veya fetva garantisi değildir.")
                        if (sonuc.anlamDurumu == null) append(" Yalnız kelime eşleşmesiyle arandı (anlam modeli etkin değil).")
                        sonuc.anlamDurumu?.takeIf { !it.hazir }?.let {
                            append(" Anlam dizini kısmî: ${sayi(it.hazirSayfa)} / ${sayi(it.toplamSayfa)} sayfa.")
                        }
                        if (sonuc.nakilReddi > 0) append(" ${sayi(sonuc.nakilReddi)} aday kontrolden geçmedi.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                // Dizin kısmîyken "bulunamadı" denmez; aşağıdaki dizin kartı sebebi söyler.
                if (o.toplamSayfa == 0 && !o.kismi) {
                    Text(
                        "Kütüphanedeki hazır kaynaklarda yeterli destek bulunamadı.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            val dizin = AramaDizinleyici.durum
            if (o.kismi) {
                val eksikAdlar = o.eksikKitaplar.mapNotNull { id -> sonuc.kitaplar.firstOrNull { it.id == id }?.baslik }
                CardColumn {
                    Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
                        Text(
                            if (o.toplamSayfa == 0) "Henüz sonuç bulunamadı, ama arama dizini hazır değil." else "Kısmî sonuç: arama dizini hazır değil.",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            buildString {
                                append("Şu kitaplar henüz tam aranamadı: ")
                                append(eksikAdlar.take(4).joinToString(", "))
                                if (eksikAdlar.size > 4) append(" ve ${eksikAdlar.size - 4} kitap daha")
                                append(". ")
                                when (dizin) {
                                    is DizinDurumu.Hazirlaniyor -> append("Dizin hazırlanıyor: ${sayi(dizin.hazirSayfa)} / ${sayi(dizin.toplamSayfa)} sayfa. ")
                                    is DizinDurumu.YerYok -> append("Telefonda yer az olduğu için dizin durdu; biraz yer açın. ")
                                    is DizinDurumu.Hata -> append(dizin.mesaj).append(' ')
                                    else -> Unit
                                }
                                append("Hazır olunca yeniden arayın.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        if (dizin is DizinDurumu.Hazir) {
                            TextButton(onClick = onYenidenAra) { Text("Dizin hazır — yeniden ara") }
                        }
                    }
                }
            } else if (sonuc.tur == AramaTuru.NAKIL) {
                Unit
            } else if (o.toplamSayfa == 0 && (sonuc.suzgecsizSayfa ?: 0) > 0) {
                // Görev 4.4: sonuç süzgeç yüzünden yok.
                Column {
                    Text(
                        "$q süzgece uyan kitaplarda geçmiyor; süzgeç olmadan ${sayi(sonuc.suzgecsizSayfa!!)} sayfada geçiyor.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                    TextButton(onClick = onSuzgeciKaldir) { Text("Süzgeci kaldır") }
                }
            } else if (o.toplamSayfa == 0) {
                Text(
                    buildString {
                        append("$q ")
                        append(if (sonuc.kapsamBoyutu == 1) "bu kitapta" else "aranan ${sonuc.kapsamBoyutu} kitapta")
                        append(" geçmiyor.")
                        if (sonuc.sorgu.kip == AramaNormu.Kip.TAM_IFADE && ' ' in sonuc.sorgu.ifade) {
                            append(" Kelimeler arka arkaya geçmiyor olabilir: + ile “Tüm kelimeler”i seçin.")
                        }
                        if (sonuc.kapsamBoyutu < sonuc.kitaplar.size) append(" Kapsamı genişletmek için + ile Kapsam seçimini değiştirin.")
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

private fun sayi(n: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("tr")).format(n)

/** Kart satırlarının köşeleri: kartın başı üstten, sonu alttan yuvarlak; aradakiler düz. */
@Composable
private fun KartParcasi(ust: Boolean, alt: Boolean, content: @Composable () -> Unit) {
    val r = MehazTokens.Radius.CARD.dp
    Surface(
        shape = RoundedCornerShape(topStart = if (ust) r else 0.dp, topEnd = if (ust) r else 0.dp, bottomStart = if (alt) r else 0.dp, bottomEnd = if (alt) r else 0.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun SonucSatiri(
    satir: SonucDuzeni.Satir,
    terimler: List<String>,
    kip: AramaNormu.Kip,
    nakil: Map<Pair<String, Int>, tr.mehaz.app.core.database.arama.Kanit>,
    onAc: (LafizArama.Bulgu) -> Unit,
    onDevam: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalMehazColors.current
    val yatay = MehazTokens.Space.L.dp
    when (satir) {
        is SonucDuzeni.Satir.AnaBaslik -> Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.S.dp),
        ) {
            SectionTitle(satir.grup.baslik, Modifier.weight(1f))
            Text("${sayi(satir.grup.toplam)} sonuç", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        is SonucDuzeni.Satir.KartBasi -> KartParcasi(ust = true, alt = false) {
            Row(
                modifier = Modifier.padding(start = yatay, end = yatay, top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.XS.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(satir.grup.baslik ?: "Kitaplar", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("${sayi(satir.grup.toplam)} sonuç", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        is SonucDuzeni.Satir.Eser -> KartParcasi(ust = false, alt = false) {
            Column(Modifier.padding(start = yatay, end = yatay, top = if (satir.ilk) MehazTokens.Space.S.dp else MehazTokens.Space.L.dp)) {
                if (!satir.ilk) HorizontalDivider(color = extra.border, modifier = Modifier.padding(bottom = MehazTokens.Space.M.dp))
                val k = satir.eser.kitap
                Text(
                    k.baslik,
                    style = MaterialTheme.typography.titleSmall,
                    color = extra.accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        k.muellif,
                        k.cilt,
                        // Dizini bitmemiş kitapta sayı kesin değildir (ARAMA.md 5).
                        (if (satir.kismi) "en az " else "") + "${sayi(satir.eser.sayfa)} ${k.birim ?: "sayfa"}",
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        is SonucDuzeni.Satir.Pasaj -> KartParcasi(ust = false, alt = false) {
            val b = satir.bulgu
            val p = b.pasaj
            val k = satir.eser.kitap
            val kanit = nakil[b.kitap to b.sira]
            val arapca = k.dil == "ar"
            // Görev 4.1: pasajı Defterim'e kaydet / kaldır (gösterilen kesit olduğu gibi kaydedilir).
            val context = androidx.compose.ui.platform.LocalContext.current
            val (alinti, isaretler) = DefterListesi.pasajAlintisi(p)
            val kayitli = (tr.mehaz.app.kutuphane.Defterim.durum as? tr.mehaz.app.kutuphane.DefterDurumu.Hazir)
                ?.let { DefterListesi.kayitliPasaj(it.pasajlar, k.id, b.sayfaNo, alinti) }
            var isleniyor by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Kitapta bu sayfayı aç") { onAc(b) }
                    .padding(start = yatay, end = MehazTokens.Space.XS.dp, bottom = MehazTokens.Space.S.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = listOfNotNull(
                        "${k.birim ?: "s."} ${b.sayfaNo}",
                        // Hibrit: eşleşme türü görünür (ARAMA.md 7); başlık uzunsa kesilmesin diye öne.
                        // Benzerlik puanı geçici: anlam eşiğini telefonda ayarlamak için (K49).
                        b.eslesme?.let { e -> e.etiket + (b.benzerlik?.let { " " + String.format(java.util.Locale("tr"), "%.2f", it) } ?: "") },
                        b.bolum?.let { if (it.length > 40) it.take(39) + "…" else it },
                        if (kip == AramaNormu.Kip.TAM_IFADE && p.gecis > 1) "${p.gecis}${if (p.gecis >= tr.mehaz.app.core.database.arama.Pasaj.EN_COK_GECIS) "+" else ""} geçiş" else null,
                    ).joinToString(" · "),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                )
                androidx.compose.material3.IconButton(
                    enabled = !isleniyor,
                    onClick = {
                        isleniyor = true
                        // Kayıt aynı kesitte tekrarlanmaz; iş bitince düğme yeniden etkin olur.
                        val bitti: (String?) -> Unit = { hata ->
                            isleniyor = false
                            if (hata != null) android.widget.Toast.makeText(context, hata, android.widget.Toast.LENGTH_LONG).show()
                        }
                        if (kayitli != null) {
                            tr.mehaz.app.kutuphane.Defterim.sil(context, tr.mehaz.app.kutuphane.Defterim.Silme.PASAJ, kayitli, bitti)
                        } else {
                            tr.mehaz.app.kutuphane.Defterim.pasajKaydet(context, k.id, b.sayfaNo, alinti, isaretler, terimler, bitti)
                        }
                    },
                ) {
                    Icon(
                        painterResource(if (kayitli != null) MehazIcons.bookmarkFilled else MehazIcons.bookmark),
                        contentDescription = if (kayitli != null) "Pasajı Defterim'den kaldır" else "Pasajı Defterim'e kaydet",
                        tint = if (kayitli != null) extra.accent else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
              }
                Text(
                    modifier = Modifier.padding(end = yatay - MehazTokens.Space.XS.dp),
                    text = buildAnnotatedString {
                        if (p.basKesik) append("… ")
                        val bas = length
                        append(p.metin)
                        if (p.sonKesik) append(" …")
                        p.vurgular.forEach { v ->
                            addStyle(SpanStyle(background = extra.accent.copy(alpha = 0.30f)), bas + v.first, bas + v.last + 1)
                        }
                    },
                    style = (if (arapca) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium)
                        .copy(textDirection = if (arapca) TextDirection.Rtl else TextDirection.Content),
                    // Nakil: özgün alıntı ve bağlamı kesilmeden görünür (Görev 6.4).
                    maxLines = if (kanit != null) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                if (kanit != null) {
                    kanit.katman.etiket?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = colors.error)
                    }
                    Row {
                        TextButton(onClick = {
                            val kunye = tr.mehaz.app.core.database.arama.NakilKarti.kunye(kanit, k.baslik, k.muellif, k.cilt, k.birim)
                            panoyaKopyala(context, "Künye", kunye)
                            android.widget.Toast.makeText(context, "Alıntı künyesiyle kopyalandı.", android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text("Künyeyle kopyala") }
                        TextButton(onClick = { onAc(b) }) { Text("Kitapta aç") }
                    }
                }
            }
        }
        is SonucDuzeni.Satir.Devami -> KartParcasi(ust = false, alt = false) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .clickable(role = Role.Button, enabled = !satir.yukleniyor) { onDevam(satir.eser.kitap.id) }
                    .padding(horizontal = yatay),
            ) {
                Text(
                    "Devamı (${sayi(satir.kalan)})",
                    style = MaterialTheme.typography.labelLarge,
                    color = extra.accent,
                    modifier = Modifier.weight(1f),
                )
                if (satir.yukleniyor) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        }
        is SonucDuzeni.Satir.KartSonu -> Column {
            KartParcasi(ust = false, alt = true) { Spacer(Modifier.height(MehazTokens.Space.S.dp)) }
            Spacer(Modifier.height(MehazTokens.Layout.CARD_GAP.dp))
        }
    }
}

