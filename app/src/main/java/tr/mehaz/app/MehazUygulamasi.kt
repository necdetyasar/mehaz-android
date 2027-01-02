package tr.mehaz.app

import tr.mehaz.app.ag.YalnizWifi
import tr.mehaz.app.ag.Ag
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
        Ag.dosyaIzni = { YalnizWifi.izin(this) }
    }

    /** Uygulama arka plana geçti ya da bellek azaldı: telefondaki büyük model boştaysa bırakılır (K103). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) tr.mehaz.app.yz.TelefonModeli.birak()
    }
}
