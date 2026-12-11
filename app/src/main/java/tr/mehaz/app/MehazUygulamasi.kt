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
    }
}
