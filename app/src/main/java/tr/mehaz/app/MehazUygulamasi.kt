package tr.mehaz.app

import android.app.Application
import tr.mehaz.app.kutuphane.Sistem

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
    }

    /** Bellek azalınca kullanılmayan modeller kapanır (3.1.0). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) Thread({ tr.mehaz.app.model.Motorlar.bostakileriKapat() }, "model-kapatma").start()
    }
}
