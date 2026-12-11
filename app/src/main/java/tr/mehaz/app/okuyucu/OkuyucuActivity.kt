package tr.mehaz.app.okuyucu

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Okuyucu kendi ekranında (Activity) çalışır: WebView doğrudan pencerededir, Compose içine gömülmez.
 * Böylece dokunma ve kaydırma doğrudan WebView'e gider (Görev 2.1 telefon denemesi: Compose içinde
 * dikey kaydırma ve aA çalışmadı). Ekran dönünce yeniden yüklenmez (manifest configChanges).
 *
 * Android geri tuşu önce açık paneli kapatır, sonra okuyucudan çıkar (ANDROID_UYARLAMA madde 4).
 */
class OkuyucuActivity : ComponentActivity() {
    private lateinit var webView: OkuyucuWebView
    private lateinit var paket: KitapPaketi
    private lateinit var depo: OkuyucuDurumDeposu
    private lateinit var kitapId: String

    private val ana = Handler(Looper.getMainLooper())
    private val arkaPlan = Executors.newSingleThreadExecutor()

    private var yanitci: JavaScriptReplyProxy? = null
    private var panelAcik = false
    private var kapaniyor = false
    private var ustBosluk = 0
    private var altBosluk = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val id = intent.getStringExtra(EK_KITAP)
        val p = runCatching {
            KitapPaketi.oku(assets.open(KitapPaketi.ORNEK_VARLIK).bufferedReader().use { it.readText() })
        }.getOrNull()
        if (id == null || p == null || p.kitap(id) == null ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
        ) {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                android.widget.Toast.makeText(this, "Okuyucu açılamadı: Android System WebView çok eski.", android.widget.Toast.LENGTH_LONG).show()
            }
            finish()
            return
        }
        kitapId = id
        paket = p
        depo = OkuyucuDurumDeposu(File(filesDir, "okuyucu"))

        webView = OkuyucuWebView(this)
        webView.guvenliKur(onCokme = { finish() })
        webView.setBackgroundColor(Color.TRANSPARENT)
        setContentView(webView)

        // Üst/alt boşluk uygulamadan verilir (madde 10): sistem çubukları + çentik, klavye hariç. CSS pikseli = dp.
        ViewCompat.setOnApplyWindowInsetsListener(webView) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val d = v.resources.displayMetrics.density
            ustBosluk = (b.top / d).roundToInt()
            altBosluk = (b.bottom / d).roundToInt()
            yanitci?.postMessage(Kopru.bosluklar(ustBosluk, altBosluk))
            insets
        }

        WebViewCompat.addWebMessageListener(webView, Kopru.NESNE_ADI, setOf(Kopru.KOKEN)) { _, mesaj, kaynak, anaCerceve, yanit ->
            if (!kokenUygun(kaynak, anaCerceve)) return@addWebMessageListener
            val istek = Kopru.cozumle(mesaj.data)
            if (istek == null) {
                Log.w(ETIKET, "Geçersiz köprü mesajı yok sayıldı (${mesaj.data?.length ?: 0} karakter)")
                return@addWebMessageListener
            }
            yanitci = yanit
            isle(istek, yanit)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = geri()
        })

        webView.loadUrl(Kopru.GIRIS_ADRESI)
    }

    private fun isle(istek: KopruIstegi, yanit: JavaScriptReplyProxy) {
        when (istek) {
            is KopruIstegi.Baslat -> yanit.postMessage(
                Kopru.baslatYaniti(
                    id = istek.id,
                    metaJson = paket.metaJson,
                    durumJson = depo.oku(),
                    kitap = kitapId,
                    sayfaNo = null,
                    ustBosluk = ustBosluk,
                    altBosluk = altBosluk,
                    kitaptaAra = false, // Lafız araması Görev 3.2'de; o zamana dek düğme gizli
                ),
            )
            is KopruIstegi.Sayfa -> arkaPlan.execute {
                val sayfa = paket.sayfa(istek.kitap, istek.pi)
                ana.post {
                    if (!isDestroyed) {
                        yanit.postMessage(if (sayfa != null) Kopru.sayfaYaniti(istek.id, sayfa) else Kopru.hataYaniti(istek.id))
                    }
                }
            }
            // Küçük dosya; eşzamanlı yazılır ki okuyucu kapanırken kayıt yarıda kalmasın.
            is KopruIstegi.Kaydet -> if (!depo.yaz(istek.durumJson)) Log.w(ETIKET, "Okuyucu durumu kaydedilemedi")
            KopruIstegi.Geri -> finish()
            is KopruIstegi.KitaptaAra -> Unit // Görev 3.2
            is KopruIstegi.Kopyala -> getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText("Me'haz", istek.metin))
            KopruIstegi.SifirlamaOnayi -> sifirlamaSor()
            is KopruIstegi.EkranAcik -> if (istek.acik) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            is KopruIstegi.Tema -> WindowCompat.getInsetsController(window, webView).apply {
                isAppearanceLightStatusBars = !istek.koyu
                isAppearanceLightNavigationBars = !istek.koyu
            }
            is KopruIstegi.Panel -> panelAcik = istek.acik
            is KopruIstegi.Hata -> Log.e(ETIKET, "Okuyucu hatası: ${istek.mesaj}")
        }
    }

    private fun geri() {
        val y = yanitci
        when {
            panelAcik && y != null -> {
                y.postMessage(Kopru.PANELI_KAPAT)
                panelAcik = false
            }
            kapaniyor -> Unit // okuyucu son kaydı gönderiyor
            y != null -> {
                // Okuyucu bekleyen kaydı gönderip "back" yollar; gelmezse kısa süre sonra yine kapanır.
                kapaniyor = true
                y.postMessage(Kopru.KAPAT)
                ana.postDelayed({ if (!isFinishing) finish() }, 600)
            }
            else -> finish()
        }
    }

    // Sıfırlama onayı uygulama penceresiyle (madde 6).
    private fun sifirlamaSor() {
        AlertDialog.Builder(this)
            .setMessage("Yer imleri, vurgular, notlar ve ayarlar silinsin mi?")
            .setPositiveButton("Sil") { _, _ -> yanitci?.postMessage(Kopru.SIFIRLA) }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    override fun onPause() {
        super.onPause()
        // Sayfa gizlenir; okuyucu bekleyen kaydı gönderir (visibilitychange).
        if (::webView.isInitialized) webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) webView.onResume()
    }

    override fun onDestroy() {
        ana.removeCallbacksAndMessages(null)
        arkaPlan.shutdown()
        if (::webView.isInitialized) {
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        private const val ETIKET = "Okuyucu"
        private const val EK_KITAP = "kitap"

        fun ac(context: Context, kitapId: String) {
            context.startActivity(Intent(context, OkuyucuActivity::class.java).putExtra(EK_KITAP, kitapId))
        }
    }
}
