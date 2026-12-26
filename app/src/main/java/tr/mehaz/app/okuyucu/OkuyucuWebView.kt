package tr.mehaz.app.okuyucu

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.net.Uri
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.io.InputStream

/**
 * Okuyucunun WebView'i. Android'in kendi metin seçim menüsü bastırılır, seçim tutamakları çalışır
 * (ANDROID_UYARLAMA madde 9); seçim çubuğu okuyucunun kendisidir.
 */
@SuppressLint("ViewConstructor")
class OkuyucuWebView(context: Context) : WebView(context) {
    /** Okuyucudaki yazı kutularında da klavye öğrenmez (1.14.2, gizlilik). */
    override fun onCreateInputConnection(outAttrs: android.view.inputmethod.EditorInfo): android.view.inputmethod.InputConnection? {
        val ic = super.onCreateInputConnection(outAttrs)
        tr.mehaz.app.gizlilikIsareti(outAttrs)
        return ic
    }

    override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? =
        super.startActionMode(callback?.let { SessizSecim(it) }, type)

    override fun startActionMode(callback: ActionMode.Callback?): ActionMode? =
        super.startActionMode(callback?.let { SessizSecim(it) })

    /** Seçimi sürdürür ama menüye hiçbir öğe koymaz. */
    private class SessizSecim(private val asil: ActionMode.Callback) : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            val sonuc = asil.onCreateActionMode(mode, menu)
            menu.clear()
            return sonuc
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
            val sonuc = asil.onPrepareActionMode(mode, menu)
            menu.clear()
            return sonuc
        }

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean =
            asil.onActionItemClicked(mode, item)

        override fun onDestroyActionMode(mode: ActionMode) = asil.onDestroyActionMode(mode)

        override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
            if (asil is ActionMode.Callback2) asil.onGetContentRect(mode, view, outRect)
            else super.onGetContentRect(mode, view, outRect)
        }
    }
}

/** Okuyucu dosyaları yalnız bu izin listesinden sunulur (`assets/okuyucu/`). */
internal class OkuyucuDosyalari(private val context: Context) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        val tur = DOSYALAR[path] ?: return null
        val akis = context.assets.open("okuyucu/$path")
        val basliklar = if (path == "index.html") mapOf("Content-Security-Policy" to CSP) else emptyMap()
        return WebResourceResponse(tur, "utf-8", 200, "OK", basliklar, akis)
    }

    companion object {
        val DOSYALAR = mapOf(
            "index.html" to "text/html",
            "reader.css" to "text/css",
            "reader.js" to "text/javascript",
        )
        const val CSP = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; " +
            "font-src 'self'; img-src data:; connect-src 'none'"
    }
}

/** Yazı tipleri: uygulamadaki tam resmî dosyalar (ANDROID_UYARLAMA "Yazı tipleri"). */
internal class YaziTipleri(private val context: Context) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        val kaynak = YAZILAR[path] ?: return null
        val akis: InputStream = context.resources.openRawResource(kaynak)
        return WebResourceResponse("font/ttf", null, akis)
    }

    companion object {
        private val YAZILAR = mapOf(
            "GSF.ttf" to tr.mehaz.app.core.designsystem.R.font.google_sans_flex,
            "AmiriQ.ttf" to tr.mehaz.app.core.designsystem.R.font.amiri_quran,
            "AmiriR.ttf" to tr.mehaz.app.core.designsystem.R.font.amiri_regular,
        )
    }
}

/**
 * Güvenlik kurulumu (ANDROID_UYARLAMA "Güvenlik"): ağ kapalı, dosya/içerik erişimi kapalı,
 * yalnız WebViewAssetLoader kökeni; başka adrese gezinme ve başka istekler engellenir.
 */
@SuppressLint("SetJavaScriptEnabled")
internal fun OkuyucuWebView.guvenliKur(onCokme: () -> Unit) {
    val yukleyici = WebViewAssetLoader.Builder()
        .addPathHandler("/okuyucu/", OkuyucuDosyalari(context))
        .addPathHandler("/yazi/", YaziTipleri(context))
        .build()

    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = false // localStorage yok (madde 3)
        allowFileAccess = false
        allowContentAccess = false
        blockNetworkLoads = true
        blockNetworkImage = true
        textZoom = 100 // yazı boyutu okuyucu ayarından (madde 11)
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
        setGeolocationEnabled(false)
        safeBrowsingEnabled = false // okuyucuda ağ kapalı; adres Google'a sorulmaz
        cacheMode = WebSettings.LOAD_NO_CACHE
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        mediaPlaybackRequiresUserGesture = true
    }
    isLongClickable = true

    webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
            yukleyici.shouldInterceptRequest(request.url) ?: bulunamadi()

        // Hiçbir yere gezinilmez (iç bağlantılar `#`; sayfa değişimi köprüden).
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true

        // Görüntüleme süreci kapanırsa (ör. bellek baskısı) uygulama değil yalnız okuyucu kapanır.
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            onCokme()
            return true
        }
    }
}

private fun bulunamadi() =
    WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))

internal fun kokenUygun(kaynak: Uri, anaCerceve: Boolean): Boolean =
    anaCerceve && kaynak.toString().trimEnd('/') == Kopru.KOKEN
