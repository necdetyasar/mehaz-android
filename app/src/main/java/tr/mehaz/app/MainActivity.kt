package tr.mehaz.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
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
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.IceAktarmaHizmeti
import tr.mehaz.app.kutuphane.Kamera
import tr.mehaz.app.kutuphane.Kitaplar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Son uygulamalar ekranında içerik görünmez (1.14.2, gizlilik); ekran görüntüsü engellenmez.
        setRecentsScreenshotEnabled(false)
        val preferences = AppearancePreferences(applicationContext)
        ArayuzAyari.yukle(applicationContext)
        // 3.0.3 (K80): yarıda kalan ekleme "Sürdür" ile döner; sonra (varsa) paylaşılan dosya sıraya girer.
        IceAktarma.acilista(applicationContext)
        if (savedInstanceState == null) {
            paylasilaniAl(intent)
            DisIstek.kisayollariKur(applicationContext)
        }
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        paylasilaniAl(intent)
    }

    override fun onPause() {
        super.onPause()
        onde = false
    }

    /** "Paylaş" ya da "Birlikte aç" ile gelen dosyalar (3.0.3): yalnız content: adresleri; uygulamanın kendi dosyaları alınmaz. */
    private fun paylasilaniAl(i: Intent?) {
        if (i == null) return
        i.getStringExtra(EK_AYAR)?.let { ad ->
            if (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) ayarAc = MenuSayfa.entries.firstOrNull { it.name == ad }
            return
        }
        i.getStringExtra(EK_ISTEK)?.let { ad ->
            if (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) istek = DisIstek.coz(ad, i.getStringExtra(EK_METIN))
            return
        }
        if (i.getBooleanExtra(EK_KITAP_EKLE, false)) {
            kitapEkleAc = true
            return
        }
        // Son uygulamalardan yeniden açılınca aynı dosya bir daha eklenmesin.
        if (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val uriler: List<Uri> = when (i.action) {
            Intent.ACTION_VIEW -> listOfNotNull(i.data)
            Intent.ACTION_SEND -> listOfNotNull(i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> i.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return
        }
        val gecerli = uriler.filter { it.scheme == "content" && it.authority?.substringAfterLast('@') != Kamera.YETKI }.take(200)
        if (gecerli.isEmpty()) {
            Toast.makeText(this, "Paylaşılanın içinde dosya yok.", Toast.LENGTH_LONG).show()
            return
        }
        kitapEkleAc = true
        IceAktarma.ekle(this, gecerli)
    }

    companion object {
        private const val EK_KITAP_EKLE = "kitap-ekle"
        private const val EK_AYAR = "ayar"
        private const val EK_ISTEK = "istek"
        private const val EK_METIN = "metin"

        /** Kısayol ya da başka uygulamada seçilen yazı; ana ekran uygular ve sıfırlar (4.3.0, K106). */
        var istek by mutableStateOf<DisIstek?>(null)

        fun istekNiyeti(context: Context, tur: DisIstek.Tur, metin: String? = null): Intent = niyet(context).putExtra(EK_ISTEK, tur.name).putExtra(EK_METIN, metin)

        /** Bildirim ya da okuyucu Ayarlar'ın bir sayfasını istedi; ana ekran açar ve sıfırlar (K99, K101). */
        var ayarAc by mutableStateOf<MenuSayfa?>(null)

        fun ayarNiyeti(context: Context, sayfa: MenuSayfa): Intent = niyet(context).putExtra(EK_AYAR, sayfa.name)

        private fun niyet(context: Context) = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)

        /** Ana ekran önde: "kitap eklendi" bildirimi gösterilmez, sonuç zaten ekrandadır. */
        @Volatile var onde = false
            private set

        /** Ana ekran Kütüphane'yi açar ve sıfırlar. */
        var kitapEkleAc by mutableStateOf(false)

        fun kitapEkleNiyeti(context: Context): Intent =
            niyet(context).putExtra(EK_KITAP_EKLE, true)
    }

    // Kitap listesi her dönüşte yenilenir: okuyucudan gelince son okunan sayfa ve yüzde güncel olur (Görev 2.3).
    override fun onResume() {
        super.onResume()
        onde = true
        IceAktarmaHizmeti.sonucuKaldir(this)
        Kitaplar.yenile(this)
        tr.mehaz.app.kutuphane.Defterim.yenile(this)
        tr.mehaz.app.kutuphane.EskiSorular.yenile(this)
        // Arama dizini eksikse arka planda tamamlanır; kesildiyse kaldığı yerden sürer (Görev 3.1).
        tr.mehaz.app.dizin.Dizinler.baslat(this)
        tr.mehaz.app.kutuphane.OtomatikYedek.bak(this)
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
