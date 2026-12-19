package tr.mehaz.app.mim

import android.content.Context
import android.util.Log

/**
 * Sor'un arama yöntemi ayarları (1.24.1, K67): yeni sıralama (dil başına sıra ve kota) ve Arapça arama sözlüğü.
 * İkisi de varsayılan kapalı; Ayarlar › Arama ölçümü'nden açılır ya da ölçümden sonra "En iyisini Sor'da kullan" seçer.
 * Cihazda kalır (kullanıcı tercihi; yedeğe girmez).
 */
object AramaAyari {
    private const val PREFS = "arama_ayari"
    private const val YENI = "yeni_siralama"
    private const val SOZLUK = "sozluk"

    fun yeni(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(YENI, false)
    fun sozluk(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SOZLUK, false)

    fun yaz(context: Context, yeni: Boolean, sozluk: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(YENI, yeni).putBoolean(SOZLUK, sozluk).apply()
    }

    /** Ayarlara göre yöntem. Sözlük yalnız yeni sıralamayla kullanılır. */
    fun yontem(context: Context): KaynakBulucu.Yontem {
        val y = yeni(context)
        return yontem(context, y, y && sozluk(context))
    }

    fun yontem(context: Context, yeni: Boolean, sozluk: Boolean): KaynakBulucu.Yontem =
        KaynakBulucu.Yontem(yeni, if (yeni && sozluk) sozlukYukle(context) else null)

    @Volatile private var onbellek: Sozluk? = null

    /** Sözlük varlıktan bir kez okunur (≈0,7 MB); okunamazsa null (arama sözlüksüz sürer). */
    fun sozlukYukle(context: Context): Sozluk? {
        onbellek?.let { return it }
        return synchronized(this) {
            onbellek ?: runCatching {
                Sozluk.oku(context.applicationContext.assets.open(Sozluk.VARLIK).bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.onFailure { Log.e("AramaAyari", "sözlük okunamadı", it) }.getOrNull()?.also { onbellek = it }
        }
    }
}
