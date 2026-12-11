package tr.mehaz.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.designsystem.MehazTheme
import tr.mehaz.app.core.designsystem.resolve
import tr.mehaz.app.kutuphane.Kitaplar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = AppearancePreferences(applicationContext)
        // Arama geçmişi (Görev 3.2) küçük bir ayar dosyasıdır; ekran kurulmadan bir kez okunur.
        AramaGecmisi.yukle(applicationContext)
        val versionText = AppInfo.versionText(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

        setContent {
            var theme by remember { mutableStateOf(preferences.loadTheme()) }
            var glassEnabled by remember { mutableStateOf(preferences.loadGlass()) }
            val resolved = theme.resolve(systemDark = isSystemInDarkTheme())
            // Yedekten geri yüklenen görünüm ayarları hemen geçerli olsun (Görev 4.2b).
            LaunchedEffect(tr.mehaz.app.kutuphane.AyarYedegi.surum) {
                theme = preferences.loadTheme()
                glassEnabled = preferences.loadGlass()
            }

            // Sistem çubuğu simgeleri seçili temaya uysun (ör. sistem koyu, uygulama sepya).
            LaunchedEffect(resolved.isDark) {
                val style = if (resolved.isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            MehazTheme(resolved) {
                MehazApp(
                    theme = theme,
                    onThemeChange = {
                        theme = it
                        preferences.saveTheme(it)
                    },
                    glassUserEnabled = glassEnabled,
                    onGlassUserEnabledChange = {
                        glassEnabled = it
                        preferences.saveGlass(it)
                    },
                    versionText = versionText,
                )
            }
        }
    }

    // Kitap listesi her dönüşte yenilenir: okuyucudan gelince son okunan sayfa ve yüzde güncel olur (Görev 2.3).
    override fun onResume() {
        super.onResume()
        Kitaplar.yenile(this)
        tr.mehaz.app.kutuphane.Defterim.yenile(this)
        // Arama dizini eksikse arka planda tamamlanır; kesildiyse kaldığı yerden sürer (Görev 3.1).
        tr.mehaz.app.kutuphane.AramaDizinleyici.baslat(this)
    }
}
