package tr.mehaz.app.kutuphane

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Kamerayla sayfa çekimi (Görev 11.5): sistemin kamera uygulaması fotoğrafı uygulamanın önbelleğindeki bir dosyaya
 * yazar (FileProvider ile yalnız o dosyaya geçici yazma izni verilir). Uygulama CAMERA izni istemez.
 */
object Kamera {
    internal const val YETKI = "tr.mehaz.app.dosyalar"

    private fun klasor(context: Context) = File(context.cacheDir, "kamera")

    /** Yeni çekim için dosya ve adresi; [ilk] ise önceki oturumun kalan fotoğrafları silinir. */
    fun yeniDosya(context: Context, ilk: Boolean): Uri {
        val k = klasor(context)
        if (ilk) k.deleteRecursively()
        k.mkdirs()
        val f = File(k, "sayfa-${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, YETKI, f)
    }

    fun temizle(context: Context) {
        klasor(context).deleteRecursively()
    }
}
