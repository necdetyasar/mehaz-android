package tr.mehaz.app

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazSampleBadge
import tr.mehaz.app.core.designsystem.MehazTokens

enum class LafizKipi(val label: String) { TAM("Tam ifade"), TUM("Tüm kelimeler") }

/** Araştır sekmesindeki arama durumu (sekme değişince korunur). */
@Stable
class AraState {
    var sorgu by mutableStateOf("")
    var gonderildi by mutableStateOf(false)
    var kip by mutableStateOf(LafizKipi.TAM)

    /** Seçili alt dal kimlikleri; boşsa tüm kütüphane. */
    var dallar by mutableStateOf(setOf<String>())

    /** "Devamı" ile açılmış alt dal kartları. */
    var acikAltDallar by mutableStateOf(setOf<String>())

    /** Arama kutusundaki özet hap: "Lafız · Tam ifade" (+ filtre). */
    val ozet: String
        get() = buildString {
            append("Lafız · ").append(kip.label)
            if (dallar.isNotEmpty()) append(" · ").append(IlimDallari.ozet(dallar))
        }
}

@Composable
fun AraScreen(padding: PaddingValues, state: AraState, onOpenOptions: () -> Unit, onOpenEser: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val submit = {
        if (state.sorgu.isNotBlank()) {
            state.gonderildi = true
            state.acikAltDallar = emptySet()
            focus.clearFocus()
        }
    }
    val clear = {
        state.sorgu = ""
        state.gonderildi = false
    }
    if (!state.gonderildi) {
        AraBaslangic(padding, state, submit, onOpenOptions)
    } else {
        AraSonuclar(padding, state, submit, clear, onOpenOptions, onOpenEser)
    }
}

@Composable
private fun AraBaslangic(
    padding: PaddingValues,
    state: AraState,
    submit: () -> Unit,
    onOpenOptions: () -> Unit,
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
        )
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
) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalMehazColors.current
    Surface(
        modifier = modifier,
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
                    .padding(horizontal = MehazTokens.Space.S.dp, vertical = MehazTokens.Space.S.dp),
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
    onOpenEser: (String) -> Unit,
) {
    val dark = LocalMehazColors.current.isDark
    val gruplar = SonucDuzeni.grupla(OrnekVeri.bulgular, OrnekVeri::eser, state.dallar)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp),
    ) {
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            MehazSampleBadge(text = "Örnek sonuçlar")
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            Text(
                text = "Arama henüz çalışmıyor; yazdığınız sorgu kullanılmadı.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (gruplar.isEmpty()) {
            Text(
                "Seçili ilim dallarında örnek sonuç yok. Filtreyi genişletin.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        gruplar.forEach { grup ->
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(top = MehazTokens.Space.S.dp),
            ) {
                SectionTitle(grup.dal.title, Modifier.weight(1f))
                Text(
                    "${grup.toplam} sonuç",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            grup.altGruplar.forEach { alt ->
                val acik = alt.altDal.id in state.acikAltDallar
                AltDalKarti(
                    alt = alt,
                    acik = acik,
                    onToggle = {
                        state.acikAltDallar = if (acik) state.acikAltDallar - alt.altDal.id else state.acikAltDallar + alt.altDal.id
                    },
                    onOpenEser = onOpenEser,
                )
            }
        }
    }
}

@Composable
private fun AltDalKarti(alt: SonucDuzeni.AltGrup, acik: Boolean, onToggle: () -> Unit, onOpenEser: (String) -> Unit) {
    val extra = LocalMehazColors.current
    CardColumn {
        Row(
            modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(alt.altDal.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                "${alt.bulgular.size} sonuç",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val gosterilen = if (acik) alt.bulgular else alt.ilk
        gosterilen.forEach { bulgu ->
            val eser = OrnekVeri.eser(bulgu.eserId)
            val p = bulgu.pasaj
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpenEser(eser.id) }
                    .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            ) {
                Text(
                    text = buildAnnotatedString {
                        val start = p.matchStart
                        append(p.text.substring(0, start))
                        withStyle(SpanStyle(background = extra.accent.copy(alpha = 0.35f))) {
                            append(p.text.substring(start, start + p.match.length))
                        }
                        append(p.text.substring(start + p.match.length))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 4,
                )
                Text(
                    text = listOfNotNull(eser.title, p.volume?.let { "Cilt $it" }, "s. ${p.page}").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (alt.kalan > 0) {
            Text(
                if (acik) "Daha az göster" else "Devamı (${alt.kalan})",
                style = MaterialTheme.typography.labelLarge,
                color = extra.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
            )
        }
    }
}

fun coverColor(branchId: String): Long = MehazTokens.Cover.categoryColors.getValue(branchId)
