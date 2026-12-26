package tr.mehaz.app

import android.app.Application
import tr.mehaz.app.kutuphane.Sistem
import java.io.File

/** Uygulama nesnesi (Görev 4.3): beklenmeyen çökmeyi, kişisel metin olmadan, sistem kaydına yazar. */
class MehazUygulamasi : Application() {
    override fun onCreate() {
        super.onCreate()
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { is_, hata ->
            Sistem.cokmeyiKaydet(this, hata)
            onceki?.uncaughtException(is_, hata)
        }
        Sistem.kapanmalariKaydet(this)
        eskiModelleriSil()
    }

    /** Uygulama arka plana geçti ya da bellek azaldı: telefondaki büyük model boştaysa bırakılır (K103). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) tr.mehaz.app.yz.TelefonModeli.birak()
    }

    /** 4.1.0 (K101): telefondaki Dil, Anlam ve Eleyici modelleri kalktı; dosyaları (birkaç GB) yer tutmasın. Nuqta ayrı klasördedir. */
    private fun eskiModelleriSil() {
        val k = File(filesDir, "modeller")
        if (!k.exists()) return
        Thread({ k.deleteRecursively(); deleteSharedPreferences("model") }, "eski-modeller").start()
    }
}
