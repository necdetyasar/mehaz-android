package tr.mehaz.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import tr.mehaz.app.core.designsystem.MehazTheme
import tr.mehaz.app.core.designsystem.resolve
import tr.mehaz.app.kutuphane.Kitaplar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Son uygulamalar ekranında içerik görünmez (1.14.2, gizlilik); ekran görüntüsü engellenmez.
        setRecentsScreenshotEnabled(false)
        val preferences = AppearancePreferences(applicationContext)
        ArayuzAyari.yukle(applicationContext)
        // K71: ilk açılış ekranı yok; uygulama her zaman Araştır'la açılır.
        val versionText = AppInfo.versionText(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

        setContent {
            var theme by remember { mutableStateOf(preferences.loadTheme()) }
            var glassEnabled by remember { mutableStateOf(preferences.loadGlass()) }
            val resolved = theme.resolve(systemDark = isSystemInDarkTheme())
            // Yedekten geri yüklenen görünüm ayarları hemen geçerli olsun (Görev 4.2b).
            LaunchedEffect(tr.mehaz.app.kutuphane.AyarYedegi.surum) {
                theme = preferences.loadTheme()
                glassEnabled = preferences.loadGlass()
                ArayuzAyari.yukle(applicationContext)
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
              // Menü › Görünüm › Yazı ölçeği (Görev 4.5): telefonun yazı boyutunun üstüne; okuyucu etkilenmez.
              val d = LocalDensity.current
              CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * ArayuzAyari.olcek / 100f)) {
              // Ayarlar › Görünüm › Yazı tipi (K72): "Sistem" telefonun yazısını kullanır.
              val tipo = androidx.compose.material3.MaterialTheme.typography
              androidx.compose.material3.MaterialTheme(
                  colorScheme = androidx.compose.material3.MaterialTheme.colorScheme,
                  typography = if (ArayuzAyari.yaziTipi == YaziTipi.SISTEM) remember(tipo) { tipo.sistemYazisi() } else tipo,
              ) {
                // Her ekranda: yazı kutusunun dışına dokununca ya da aşağı kaydırınca klavye gizlenir (KlavyeDokunma.kt).
                val odak = LocalFocusManager.current
                val klavye = LocalSoftwareKeyboardController.current
                Box(
                    Modifier.fillMaxSize().disariDokununcaKlavyeyiKapat(
                        haric = { KlavyeAlani.sinir },
                        kapat = {
                            klavye?.hide()
                            odak.clearFocus()
                        },
                    ),
                ) {
                // Bütün yazı kutularında klavye öğrenmez (Gboard gizli kip; 1.14.2).
                KlavyeOgrenmesin {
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
              }
            }
        }
    }

    // Kitap listesi her dönüşte yenilenir: okuyucudan gelince son okunan sayfa ve yüzde güncel olur (Görev 2.3).
    override fun onResume() {
        super.onResume()
        Kitaplar.yenile(this)
        tr.mehaz.app.kutuphane.Defterim.yenile(this)
        // Arama dizini eksikse arka planda tamamlanır; kesildiyse kaldığı yerden sürer (Görev 3.1).
        tr.mehaz.app.dizin.Dizinler.baslat(this)
    }
}

/** Bütün yazı biçimlerinde yazı tipi telefonun varsayılanı (K72). */
private fun androidx.compose.material3.Typography.sistemYazisi(): androidx.compose.material3.Typography {
    val f = androidx.compose.ui.text.font.FontFamily.Default
    return copy(
        displayLarge = displayLarge.copy(fontFamily = f), displayMedium = displayMedium.copy(fontFamily = f), displaySmall = displaySmall.copy(fontFamily = f),
        headlineLarge = headlineLarge.copy(fontFamily = f), headlineMedium = headlineMedium.copy(fontFamily = f), headlineSmall = headlineSmall.copy(fontFamily = f),
        titleLarge = titleLarge.copy(fontFamily = f), titleMedium = titleMedium.copy(fontFamily = f), titleSmall = titleSmall.copy(fontFamily = f),
        bodyLarge = bodyLarge.copy(fontFamily = f), bodyMedium = bodyMedium.copy(fontFamily = f), bodySmall = bodySmall.copy(fontFamily = f),
        labelLarge = labelLarge.copy(fontFamily = f), labelMedium = labelMedium.copy(fontFamily = f), labelSmall = labelSmall.copy(fontFamily = f),
    )
}
