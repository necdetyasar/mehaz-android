package tr.mehaz.app.kutuphane

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import tr.mehaz.app.core.pdf.GriGoruntu
import java.io.File

/**
 * Fotoğraf ve görüntü dosyasını OCR için gri tonlu görüntüye çevirir (Görev 11.5). EXIF yönü ImageDecoder'ca
 * uygulanır; çok büyük görüntünün uzun kenarı [EN_UZUN] piksele indirilir (bellek ve OCR süresi).
 */
object Gorsel {
    const val EN_UZUN = 4200

    fun gri(context: Context, uri: Uri): GriGoruntu = gri(ImageDecoder.createSource(context.contentResolver, uri))

    fun gri(dosya: File): GriGoruntu = gri(ImageDecoder.createSource(dosya))

    private fun gri(kaynak: ImageDecoder.Source): GriGoruntu {
        val bmp = ImageDecoder.decodeBitmap(kaynak) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val uzun = maxOf(info.size.width, info.size.height)
            if (uzun > EN_UZUN) {
                val o = EN_UZUN.toFloat() / uzun
                d.setTargetSize((info.size.width * o).toInt().coerceAtLeast(1), (info.size.height * o).toInt().coerceAtLeast(1))
            }
        }.let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
        val w = bmp.width
        val h = bmp.height
        val out = ByteArray(w * h)
        val satir = IntArray(w)
        for (y in 0 until h) {
            bmp.getPixels(satir, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val c = satir[x]
                out[y * w + x] = ((((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000).toByte()
            }
        }
        bmp.recycle()
        return GriGoruntu(out, w, h)
    }
}
