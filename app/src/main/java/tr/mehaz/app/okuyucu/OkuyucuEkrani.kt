package tr.mehaz.app.okuyucu

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Okuyucu ekranı: tam ekran WebView (docs/03_OKUYUCU). Alt çubuk gizlidir.
 * Android geri tuşu önce açık paneli kapatır, sonra okuyucudan çıkar (madde 4).
 */
@Composable
fun OkuyucuEkrani(
    paket: KitapPaketi,
    kitapId: String,
    depo: OkuyucuDurumDeposu,
    onKapat: () -> Unit,
) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
        BackHandler(onBack = onKapat)
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Okuyucu açılamadı: bu telefondaki Android System WebView çok eski.", style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = onKapat) { Text("Geri") }
        }
        return
    }

    val context = LocalContext.current
    val view = LocalView.current
    val window = remember(context) { context.activity()?.window }
    val scope = rememberCoroutineScope()

    // Üst/alt boşluk uygulamadan verilir (madde 10); CSS pikseli = dp.
    val density = LocalDensity.current
    // Klavye dahil değil (referanstaki env(safe-area-inset-*) gibi): sistem çubukları + kamera çentiği.
    val guvenli = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val ust = (guvenli.getTop(density) / density.density).roundToInt()
    val alt = (guvenli.getBottom(density) / density.density).roundToInt()
    val ustGuncel by rememberUpdatedState(ust)
    val altGuncel by rememberUpdatedState(alt)
    val onKapatGuncel by rememberUpdatedState(onKapat)

    var yanitci by remember { mutableStateOf<JavaScriptReplyProxy?>(null) }
    var panelAcik by remember { mutableStateOf(false) }
    var sifirlamaSor by remember { mutableStateOf(false) }
    var ekranAcik by remember { mutableStateOf(false) }
    var koyu by remember { mutableStateOf<Boolean?>(null) }
    var kapaniyor by remember { mutableStateOf(false) }
    val zemin = MaterialTheme.colorScheme.background.toArgb()

    BackHandler {
        val y = yanitci
        when {
            panelAcik && y != null -> {
                y.postMessage(Kopru.PANELI_KAPAT)
                panelAcik = false
            }
            kapaniyor -> Unit // kapanış sürüyor; okuyucu son kaydı gönderiyor
            y != null -> {
                // Okuyucu bekleyen kaydı gönderip "back" yollar; gelmezse kısa süre sonra yine kapanır.
                kapaniyor = true
                y.postMessage(Kopru.KAPAT)
                scope.launch {
                    delay(600)
                    onKapatGuncel()
                }
            }
            else -> onKapatGuncel()
        }
    }

    LaunchedEffect(ust, alt) { yanitci?.postMessage(Kopru.bosluklar(ust, alt)) }

    // Ekran açık kalsın: yalnız okuyucu açıkken (madde 5).
    DisposableEffect(window, ekranAcik) {
        if (ekranAcik) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Sistem çubuğu simgeleri okuyucu temasına uyar; çıkınca eski hâline döner (madde 13).
    val uygulamaAcik = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val uygulamaAcikGuncel by rememberUpdatedState(uygulamaAcik)
    DisposableEffect(window, view) {
        val denetci = window?.let { WindowCompat.getInsetsController(it, view) }
        onDispose {
            // Okuyucu kapanınca o anki uygulama temasına göre (okuyucu açılırkenki değere değil).
            denetci?.isAppearanceLightStatusBars = uygulamaAcikGuncel
            denetci?.isAppearanceLightNavigationBars = uygulamaAcikGuncel
        }
    }
    LaunchedEffect(koyu) {
        val k = koyu ?: return@LaunchedEffect
        val denetci = window?.let { WindowCompat.getInsetsController(it, view) } ?: return@LaunchedEffect
        denetci.isAppearanceLightStatusBars = !k
        denetci.isAppearanceLightNavigationBars = !k
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            OkuyucuWebView(ctx).apply {
                guvenliKur(onCokme = { onKapatGuncel() })
                setBackgroundColor(zemin)
                if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) WebViewCompat.addWebMessageListener(this, Kopru.NESNE_ADI, setOf(Kopru.KOKEN)) { _, mesaj, kaynak, anaCerceve, yanit ->
                    if (!kokenUygun(kaynak, anaCerceve)) return@addWebMessageListener
                    val istek = Kopru.cozumle(mesaj.data)
                    if (istek == null) {
                        Log.w("Okuyucu", "Geçersiz köprü mesajı yok sayıldı (${mesaj.data?.length ?: 0} karakter)")
                        return@addWebMessageListener
                    }
                    yanitci = yanit
                    when (istek) {
                        is KopruIstegi.Baslat -> yanit.postMessage(
                            Kopru.baslatYaniti(
                                id = istek.id,
                                metaJson = paket.metaJson,
                                durumJson = depo.oku(),
                                kitap = kitapId,
                                sayfaNo = null,
                                ustBosluk = ustGuncel,
                                altBosluk = altGuncel,
                                kitaptaAra = false, // Lafız araması Görev 3.2'de; o zamana dek düğme gizli
                            ),
                        )
                        is KopruIstegi.Sayfa -> scope.launch {
                            val sayfa = withContext(Dispatchers.Default) { paket.sayfa(istek.kitap, istek.pi) }
                            yanit.postMessage(if (sayfa != null) Kopru.sayfaYaniti(istek.id, sayfa) else Kopru.hataYaniti(istek.id))
                        }
                        // Küçük dosya; eşzamanlı yazılır ki okuyucu kapanırken kayıt yarıda kalmasın.
                        is KopruIstegi.Kaydet -> if (!depo.yaz(istek.durumJson)) Log.w("Okuyucu", "Okuyucu durumu kaydedilemedi")
                        KopruIstegi.Geri -> onKapatGuncel()
                        is KopruIstegi.KitaptaAra -> Unit // Görev 3.2
                        is KopruIstegi.Kopyala -> ctx.panoyaKopyala(istek.metin)
                        KopruIstegi.SifirlamaOnayi -> sifirlamaSor = true
                        is KopruIstegi.EkranAcik -> ekranAcik = istek.acik
                        is KopruIstegi.Tema -> koyu = istek.koyu
                        is KopruIstegi.Panel -> panelAcik = istek.acik
                    }
                }
                loadUrl(Kopru.GIRIS_ADRESI)
            }
        },
        onRelease = { it.destroy() },
    )

    // Sıfırlama onayı uygulama penceresiyle (madde 6).
    if (sifirlamaSor) {
        AlertDialog(
            onDismissRequest = { sifirlamaSor = false },
            text = { Text("Yer imleri, vurgular, notlar ve ayarlar silinsin mi?") },
            confirmButton = {
                TextButton(onClick = {
                    sifirlamaSor = false
                    yanitci?.postMessage(Kopru.SIFIRLA)
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { sifirlamaSor = false }) { Text("Vazgeç") } },
        )
    }
}

private fun Context.panoyaKopyala(metin: String) {
    val pano = getSystemService(ClipboardManager::class.java) ?: return
    pano.setPrimaryClip(ClipData.newPlainText("Me'haz", metin))
}

private fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
