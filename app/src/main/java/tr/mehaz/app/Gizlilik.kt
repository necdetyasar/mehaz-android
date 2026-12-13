package tr.mehaz.app

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * Gizlilik (1.14.2, kullanıcı): uygulamanın bütün yazı kutularında klavyeye "kişiselleştirilmiş öğrenme yok"
 * işareti verilir (EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING). Gboard bu işareti görünce gizli kipte çalışır
 * (kutunun üstünde gizli kip simgesi): yazılanları öğrenmez, öneri sözlüğüne ve geçmişine kaydetmez.
 * Not: klavyenin kendi mikrofonu (Gboard sesle yazma) sesi Google'a gönderebilir; bu uygulamanın denetiminde değil.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun KlavyeOgrenmesin(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { istek, sonraki ->
            val gizli = object : PlatformTextInputMethodRequest {
                override fun createInputConnection(outAttributes: EditorInfo): InputConnection =
                    istek.createInputConnection(outAttributes).also { gizlilikIsareti(outAttributes) }
            }
            sonraki.startInputMethod(gizli)
        },
        content = content,
    )
}

/** Klavyeye: yazılanı öğrenme, kaydetme. WebView (okuyucu) de aynı işareti kullanır. */
fun gizlilikIsareti(e: EditorInfo) {
    e.imeOptions = e.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
}
