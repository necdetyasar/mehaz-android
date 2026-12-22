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
        // K42: kaldırılan Hıfz ve tilavetin telefondaki dosyaları bir kez silinir (arka planda).
        Thread({ runCatching { K42Temizligi.calistir(this) } }, "k42-temizlik").start()
    }

    /** Bellek azalınca kullanılmayan Mim modelleri kapanır (3.1.0). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) Thread({ tr.mehaz.app.mim.Motorlar.bostakileriKapat() }, "model-kapatma").start()
    }
}
