package tr.mehaz.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

// Görev 1.1: sekme kabukları. Ekranların içi Görev 1.3 ve sonrasında gelir;
// çalışmayan düğme veya örnek veri gösterilmez (URUN.md "Görünürlük").

@Composable
fun AraScreen(padding: PaddingValues) {
    val dark = LocalMehazColors.current.isDark
    Column(
        modifier = Modifier.fillMaxSize().padding(padding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(if (dark) MehazIcons.markDark else MehazIcons.markLight),
            contentDescription = null,
            modifier = Modifier.size(width = 96.dp, height = 106.dp),
        )
        Spacer(Modifier.height(MehazTokens.Space.L.dp))
        Text(
            text = AppInfo.NAME,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
fun ArastirScreen(padding: PaddingValues) {
    ScreenColumn(padding) {
        ScreenTitle("Araştır")
        Text(
            text = "Sonraki sürümde",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun KutuphaneScreen(padding: PaddingValues) {
    ScreenColumn(padding) {
        ScreenTitle("Kütüphane")
        Text(
            text = "Henüz kitap yok.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun MenuScreen(
    padding: PaddingValues,
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    glassUserEnabled: Boolean,
    onGlassUserEnabledChange: (Boolean) -> Unit,
    glassExplanation: String?,
    versionText: String,
    onOpenLicense: (Int) -> Unit,
) {
    ScreenColumn(padding) {
        ScreenTitle("Menü")
        SectionTitle("Görünüm")
        CardColumn {
            Column(Modifier.selectableGroup()) {
                THEME_OPTIONS.forEach { (option, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                            .selectable(
                                selected = option == theme,
                                role = Role.RadioButton,
                                onClick = { onThemeChange(option) },
                            )
                            .padding(horizontal = MehazTokens.Space.L.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == theme, onClick = null)
                        Spacer(Modifier.width(MehazTokens.Space.M.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        CardColumn {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .toggleable(
                        value = glassUserEnabled,
                        role = Role.Switch,
                        onValueChange = onGlassUserEnabledChange,
                    )
                    .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Cam görünümü", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = glassExplanation ?: "Alt çubuk ve panellerde arka plan bulanık görünür.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                Switch(checked = glassUserEnabled, onCheckedChange = null)
            }
        }

        SectionTitle("Hakkında")
        CardColumn {
            Text(
                text = "${AppInfo.NAME} · $versionText",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
            )
        }
        Text(
            text = "Lisanslar",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CardColumn {
            Licenses.entries.forEachIndexed { index, entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .clickable(role = Role.Button) { onOpenLicense(index) }
                        .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
                ) {
                    Text(entry.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${entry.version} · ${entry.license}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .padding(top = MehazTokens.Space.S.dp)
            .semantics { heading() },
    )
}

@Composable
private fun CardColumn(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = MehazTokens.Space.S.dp)) { content() }
    }
}

private val THEME_OPTIONS = listOf(
    AppTheme.SYSTEM to "Sistem",
    AppTheme.LIGHT to "Açık",
    AppTheme.DARK to "Koyu",
    AppTheme.SEPIA to "Sepya",
)

@Composable
private fun ScreenColumn(padding: PaddingValues, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp),
    ) { content() }
}

@Composable
private fun ScreenTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() },
    )
}
