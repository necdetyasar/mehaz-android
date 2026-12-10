package tr.mehaz.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazSampleBadge
import tr.mehaz.app.core.designsystem.MehazTokens

/** Menü satırları, URUN.md sırasıyla. */
enum class MenuSayfa(val title: String, val subtitle: String, val icon: Int) {
    DEFTERIM("Defterim", "Notlar, vurgular, yer imleri", MehazIcons.notebook),
    GORUNUM("Görünüm", "Tema ve cam", MehazIcons.palette),
    YONETIM("Yönetim", "Kitap ekle, depolama ve yedek", MehazIcons.sliders),
    SISTEM("Sistem", "Sağlık ve kayıtlar", MehazIcons.pulse),
    HAKKINDA("Hakkında", "Sürüm ve lisanslar", MehazIcons.info),
}

@Stable
class MenuState {
    var sayfa by mutableStateOf<MenuSayfa?>(null)
    var defterSekmesi by mutableStateOf(0)
}

@Composable
fun MenuScreen(
    padding: PaddingValues,
    state: MenuState,
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    glassUserEnabled: Boolean,
    onGlassUserEnabledChange: (Boolean) -> Unit,
    glassExplanation: String?,
    versionText: String,
    onOpenLicense: (Int) -> Unit,
) {
    ScreenColumn(padding) {
        val sayfa = state.sayfa
        if (sayfa == null) {
            ScreenTitle("Menü")
            CardColumn {
                MenuSayfa.entries.forEach { s ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clickable(role = Role.Button) { state.sayfa = s }
                            .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(s.icon), contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(MehazTokens.Space.L.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                s.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            painterResource(MehazIcons.chevronRight),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            return@ScreenColumn
        }

        SubpageHeader(sayfa.title, onBack = { state.sayfa = null })
        when (sayfa) {
            MenuSayfa.DEFTERIM -> Defterim(state)
            MenuSayfa.GORUNUM -> Gorunum(theme, onThemeChange, glassUserEnabled, onGlassUserEnabledChange, glassExplanation)
            MenuSayfa.YONETIM -> Yonetim()
            MenuSayfa.SISTEM -> Sistem()
            MenuSayfa.HAKKINDA -> Hakkinda(versionText, onOpenLicense)
        }
    }
}

private val THEME_OPTIONS = listOf(
    AppTheme.SYSTEM to "Sistem",
    AppTheme.LIGHT to "Açık",
    AppTheme.DARK to "Koyu",
    AppTheme.SEPIA to "Sepya",
)

@Composable
private fun Gorunum(
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    glassUserEnabled: Boolean,
    onGlassUserEnabledChange: (Boolean) -> Unit,
    glassExplanation: String?,
) {
    SectionTitle("Tema")
    CardColumn {
        Column(Modifier.selectableGroup()) {
            THEME_OPTIONS.forEach { (option, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .selectable(selected = option == theme, role = Role.RadioButton, onClick = { onThemeChange(option) })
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
                .toggleable(value = glassUserEnabled, role = Role.Switch, onValueChange = onGlassUserEnabledChange)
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
}

@Composable
private fun Hakkinda(versionText: String, onOpenLicense: (Int) -> Unit) {
    CardColumn {
        Text(
            text = "${AppInfo.NAME} · $versionText",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
        )
    }
    SectionTitle("Lisanslar")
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

private val DEFTER_SEKMELERI = listOf("Notlar", "Vurgular", "Yer İmleri", "Kayıtlı Pasajlar")

@Composable
private fun Defterim(state: MenuState) {
    MehazSampleBadge()
    Row(Modifier.selectableGroup()) {
        Column {
            // İki satıra sarar; büyük yazıda taşmaz.
            DEFTER_SEKMELERI.chunked(2).forEach { satir ->
                Row {
                    satir.forEach { ad ->
                        val i = DEFTER_SEKMELERI.indexOf(ad)
                        KucukSecim(ad, selected = state.defterSekmesi == i, onClick = { state.defterSekmesi = i })
                        Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    }
                }
                Spacer(Modifier.size(MehazTokens.Space.S.dp))
            }
        }
    }
    if (state.defterSekmesi == 0) {
        OrnekVeri.notlar.forEach { not ->
            val eser = OrnekVeri.eser(not.eserId)
            CardColumn {
                Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
                    Text(not.text, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.size(MehazTokens.Space.XS.dp))
                    Text(
                        "${eser.title} · s. ${not.page} · ${not.date}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    } else {
        Text(
            "Bu bölümde henüz kayıt yok.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Yalnız bilgi satırı (düğme değil): henüz çalışmayan işlevi açıkça söyler. */
@Composable
private fun BilgiSatiri(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Yonetim() {
    MehazSampleBadge()
    SectionTitle("Kitap Ekle")
    CardColumn {
        BilgiSatiri("Kütüphane.html içe aktar", "Sonraki sürümde. Dosya telefondan seçilir, depoya girmez.")
    }
    SectionTitle("Depolama ve Yedek")
    CardColumn {
        BilgiSatiri("Depolama", "Kitapların ve dizinin kapladığı yer burada görünecek.")
        BilgiSatiri("Yedek al", "Sonraki sürümde.")
        BilgiSatiri("Yedekten geri yükle", "Sonraki sürümde.")
    }
}

@Composable
private fun Sistem() {
    val extra = LocalMehazColors.current
    MehazSampleBadge()
    CardColumn {
        Row(
            Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(MehazIcons.check), contentDescription = null, tint = extra.success, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Column {
                Text("Sorun görünmüyor", style = MaterialTheme.typography.bodyLarge)
                Text("0 uyarı", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    CardColumn {
        listOf("Cihaz", "Hatalar", "İşlem kayıtları", "Veritabanı sağlığı", "Performans", "Temizlik").forEach {
            BilgiSatiri(it, "Sonraki sürümde.")
        }
    }
}
