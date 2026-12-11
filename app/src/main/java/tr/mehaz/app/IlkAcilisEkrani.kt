package tr.mehaz.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/**
 * İlk açılış (Görev 4.5, URUN.md Akışlar): kısa ve atlanabilir. Tema seçimi (hemen uygulanır) ve Kütüphane.html
 * ekleme (Menü › Yönetim › Kitap Ekle'ye götürür). Hesap yok, izin istenmez. Bir kez gösterilir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IlkAcilisEkrani(
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    onAtla: () -> Unit,
    onKitapEkle: () -> Unit,
) {
    val dark = LocalMehazColors.current.isDark
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MehazTokens.Layout.SCREEN_EDGE.dp, vertical = MehazTokens.Space.XXL.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp),
            ) {
                Spacer(Modifier.height(MehazTokens.Space.XXXL.dp))
                Image(
                    painter = painterResource(if (dark) MehazIcons.markDark else MehazIcons.markLight),
                    contentDescription = null,
                    modifier = Modifier.size(width = 58.dp, height = 64.dp),
                )
                Text(AppInfo.NAME, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "Kitapların, notların ve aramaların yalnız bu telefonda kalır. Hesap gerekmez; uygulama internete bağlanmaz.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(MehazTokens.Space.L.dp))
                Text("Tema", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    THEME_OPTIONS.forEachIndexed { i, (secenek, ad) ->
                        SegmentedButton(
                            selected = secenek == theme,
                            onClick = { onThemeChange(secenek) },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = THEME_OPTIONS.size),
                        ) { Text(ad, maxLines = 1) }
                    }
                }
                Text(
                    "Sonra Menü › Görünüm'den değiştirebilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(MehazTokens.Space.L.dp))
                Text("Kitaplar", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                Text(
                    "Kütüphane.html dosyanı ekleyince kitaplar raflara dizilir ve aranabilir olur. Dosya telefonda kalır, hiçbir yere gönderilmez.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = onKitapEkle, modifier = Modifier.fillMaxWidth()) { Text("Kütüphane.html ekle") }
                TextButton(onClick = onAtla, modifier = Modifier.fillMaxWidth()) { Text("Şimdilik atla") }
            }
        }
    }
}
