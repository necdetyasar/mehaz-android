package tr.mehaz.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazCover
import tr.mehaz.app.core.designsystem.MehazSampleBadge
import tr.mehaz.app.core.designsystem.MehazTokens

/** Cam panelde açılabilen içerikler. */
sealed interface Panel {
    val title: String

    data class Lisans(val index: Int) : Panel {
        override val title get() = Licenses.entries.getOrElse(index) { Licenses.entries.first() }.name
    }

    data object AraFiltre : Panel { override val title = "Filtre" }
    data object KutuphaneFiltre : Panel { override val title = "Filtre" }
    data object KutuphaneSira : Panel { override val title = "Sırala" }
    data class Eser(val id: String) : Panel {
        override val title get() = OrnekVeri.eser(id).title
    }
}

@Composable
fun ColumnScope.PanelIcerigi(
    panel: Panel,
    ara: AraState,
    kutuphane: KutuphaneState,
    onClose: () -> Unit,
) {
    when (panel) {
        is Panel.Lisans -> LisansMetni(Licenses.entries.getOrElse(panel.index) { Licenses.entries.first() })
        Panel.AraFiltre -> DalSecimi(ara.dallar, onChange = { ara.dallar = it })
        Panel.KutuphaneFiltre -> DalSecimi(kutuphane.dallar, onChange = { kutuphane.dallar = it })
        Panel.KutuphaneSira -> Column(Modifier.selectableGroup()) {
            KutuphaneSirasi.entries.forEach { sira ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .selectable(selected = kutuphane.sira == sira, role = Role.RadioButton, onClick = {
                            kutuphane.sira = sira
                            onClose()
                        }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = kutuphane.sira == sira, onClick = null)
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                    Text(sira.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        is Panel.Eser -> EserAyrintisi(OrnekVeri.eser(panel.id))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.DalSecimi(secili: Set<String>, onChange: (Set<String>) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "İlim dalı",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { onChange(emptySet()) }, enabled = secili.isNotEmpty()) { Text("Temizle") }
    }
    FlowRow(
        modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
    ) {
        IlimDallari.all.forEach { dal ->
            val on = dal.id in secili
            FilterChip(
                selected = on,
                onClick = { onChange(if (on) secili - dal.id else secili + dal.id) },
                label = { Text(dal.title) },
            )
        }
    }
}

@Composable
private fun EserAyrintisi(eser: OrnekEser) {
    Row {
        MehazCover(
            title = eser.title,
            author = eser.author,
            volume = if (eser.volumes > 1) "${eser.volumes} cilt" else null,
            categoryColor = coverColor(eser.branchId),
            arabicTitle = eser.arabicTitle,
            modifier = Modifier.width(96.dp),
        )
        Spacer(Modifier.width(MehazTokens.Space.L.dp))
        Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
            MehazSampleBadge()
            Text(eser.author, style = MaterialTheme.typography.bodyLarge)
            Text(
                IlimDallari.byId(eser.branchId).title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (eser.volumes > 1) "${eser.volumes} cilt" else "Tek cilt",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Text(
        "Okuyucu sonraki sürümde açılacak.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = MehazTokens.Space.M.dp),
    )
}

@Composable
private fun ColumnScope.LisansMetni(entry: LicenseEntry) {
    val context = LocalContext.current
    val text by produceState(initialValue = "", entry.asset) {
        value = withContext(Dispatchers.IO) {
            context.assets.open(entry.asset).bufferedReader().use { it.readText() }
        }
    }
    Text(
        text = "${entry.version} · ${entry.license}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .weight(1f, fill = false)
            .padding(top = MehazTokens.Space.S.dp)
            .verticalScroll(rememberScrollState()),
    )
}
