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
import androidx.compose.runtime.saveable.rememberSaveable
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
        // Arama geçmişi (Görev 3.2) küçük bir ayar dosyasıdır; ekran kurulmadan bir kez okunur.
        AramaGecmisi.yukle(applicationContext)
        ArayuzAyari.yukle(applicationContext)
        // İlk açılış (Görev 4.5): yalnız boş kurulumda; eski kurulum güncellenince işaret sessizce konur.
        val ilkPrefs = getSharedPreferences("ilk_acilis", MODE_PRIVATE)
        val ilkGoster = IlkAcilis.gosterilsinMi(
            bittiIsareti = ilkPrefs.getBoolean("bitti", false),
            kutuphaneVar = getDatabasePath(tr.mehaz.app.core.database.KutuphaneSemasi.DOSYA_ADI).exists(),
        )
        if (!ilkGoster) ilkPrefs.edit().putBoolean("bitti", true).apply()
        val versionText = AppInfo.versionText(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

        setContent {
            var theme by remember { mutableStateOf(preferences.loadTheme()) }
            var glassEnabled by remember { mutableStateOf(preferences.loadGlass()) }
            // Döndürmede yeniden kurulunca da sürsün (bu arada kütüphane dosyası oluşmuş olabilir).
            var ilkAcilis by rememberSaveable { mutableStateOf(ilkGoster) }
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
                    ilkAcilis = ilkAcilis,
                    onIlkAcilisBitti = {
                        ilkAcilis = false
                        ilkPrefs.edit().putBoolean("bitti", true).apply()
                    },
                )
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
