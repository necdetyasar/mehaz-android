package tr.mehaz.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazCover
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazSampleBadge
import tr.mehaz.app.core.designsystem.MehazTokens

enum class LafizKipi(val label: String) { TAM("Tam ifade"), TUM("Tüm kelimeler") }

/** Ara sekmesinin durumu (sekme değişince korunur). */
@Stable
class AraState {
    var sorgu by mutableStateOf("")
    var gonderildi by mutableStateOf(false)
    var kip by mutableStateOf(LafizKipi.TAM)
    var dallar by mutableStateOf(setOf<String>())
}

@Composable
fun AraScreen(padding: PaddingValues, state: AraState, onOpenFilter: () -> Unit, onOpenEser: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val submit = {
        if (state.sorgu.isNotBlank()) {
            state.gonderildi = true
            focus.clearFocus()
        }
    }
    val clear = {
        state.sorgu = ""
        state.gonderildi = false
    }
    if (!state.gonderildi) {
        AraBaslangic(padding, state, submit, clear, onOpenFilter)
    } else {
        AraSonuclar(padding, state, submit, clear, onOpenFilter, onOpenEser)
    }
}

@Composable
private fun AraBaslangic(
    padding: PaddingValues,
    state: AraState,
    submit: () -> Unit,
    clear: () -> Unit,
    onOpenFilter: () -> Unit,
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
        MehazSearchField(
            value = state.sorgu,
            onValueChange = { state.sorgu = it },
            placeholder = "Kelime veya ifade",
            onSearch = submit,
            onClear = clear,
            modifier = Modifier.widthIn560(),
        )
        Spacer(Modifier.height(MehazTokens.Space.M.dp))
        AraKipleri(state, onOpenFilter, Modifier.widthIn560())
        Spacer(Modifier.weight(1f))
    }
}

/** Tablette arama alanı en çok 560dp. */
private fun Modifier.widthIn560(): Modifier = this.widthIn(max = 560.dp).fillMaxWidth()

/** Lafız · Filtre hücreleri; Lafız seçiliyken Tam ifade · Tüm kelimeler. */
@Composable
private fun AraKipleri(state: AraState, onOpenFilter: () -> Unit, modifier: Modifier = Modifier) {
    val large = LocalDensity.current.fontScale >= 1.3f
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        val cells: @Composable (Modifier) -> Unit = { m ->
            KipHucresi(
                label = "Lafız",
                selected = true,
                onClick = {},
                modifier = m,
            )
            KipHucresi(
                label = if (state.dallar.isEmpty()) "Filtre" else "Filtre · ${state.dallar.size}",
                selected = false,
                icon = MehazIcons.filter,
                onClick = onOpenFilter,
                modifier = m,
            )
        }
        if (large) {
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                cells(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                cells(Modifier.weight(1f))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp, Alignment.CenterHorizontally),
        ) {
            LafizKipi.entries.forEach { kip ->
                KucukSecim(kip.label, selected = state.kip == kip, onClick = { state.kip = kip })
            }
        }
    }
}

@Composable
private fun KipHucresi(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int? = null,
) {
    val extra = LocalMehazColors.current
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(MehazTokens.Radius.FIELD.dp),
        color = if (selected) extra.selected else colors.surface,
        border = BorderStroke(1.dp, extra.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MehazTokens.Space.M.dp, vertical = MehazTokens.Space.M.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shown = if (selected) MehazIcons.check else icon
            if (shown != null) {
                Icon(painterResource(shown), contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun KucukSecim(label: String, selected: Boolean, onClick: () -> Unit) {
    val extra = LocalMehazColors.current
    Surface(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(percent = 50),
        color = if (selected) extra.selected else MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, if (selected) extra.selected else extra.border),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = MehazTokens.Space.M.dp, vertical = MehazTokens.Space.S.dp),
        )
    }
}

@Composable
private fun AraSonuclar(
    padding: PaddingValues,
    state: AraState,
    submit: () -> Unit,
    clear: () -> Unit,
    onOpenFilter: () -> Unit,
    onOpenEser: (String) -> Unit,
) {
    val dark = LocalMehazColors.current.isDark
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
            Text(
                text = buildString {
                    append("Lafız · ").append(state.kip.label)
                    append(" · ")
                    append(if (state.dallar.isEmpty()) "Tüm kütüphane" else "${state.dallar.size} ilim dalı")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            KucukSecim("Filtre", selected = false, onClick = onOpenFilter)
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
        OrnekVeri.sonuclar.forEach { sonuc -> SonucKarti(sonuc, onOpenEser) }
    }
}

@Composable
private fun SonucKarti(sonuc: OrnekSonuc, onOpenEser: (String) -> Unit) {
    val eser = OrnekVeri.eser(sonuc.eserId)
    val extra = LocalMehazColors.current
    CardColumn {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = false, role = Role.Button, onClick = { onOpenEser(eser.id) })
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MehazCover(
                title = eser.title,
                author = eser.author,
                volume = null,
                categoryColor = coverColor(eser.branchId),
                arabicTitle = eser.arabicTitle,
                showText = false,
                modifier = Modifier.width(42.dp),
            )
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Column(Modifier.weight(1f)) {
                Text(eser.title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                Text(eser.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${sonuc.totalMatches} eşleşme · lafız",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        sonuc.passages.forEach { p ->
            Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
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
                    text = listOfNotNull(p.volume?.let { "Cilt $it" }, "s. ${p.page}").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val rest = sonuc.totalMatches - sonuc.passages.size
        if (rest > 0) {
            Text(
                "Diğer $rest eşleşme",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp),
            )
        }
    }
}

fun coverColor(branchId: String): Long = MehazTokens.Cover.categoryColors.getValue(branchId)
