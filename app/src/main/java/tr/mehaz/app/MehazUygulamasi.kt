package tr.mehaz.app

import tr.mehaz.app.ag.YalnizWifi
import tr.mehaz.app.ag.Ag
import android.app.Activity
import android.app.Application
import android.os.Bundle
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
        Ag.dosyaIzni = { YalnizWifi.izin(this) }
        eskiModelleriSil()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var acik = 0
            private var donuyor = false
            override fun onActivityStarted(a: Activity) { if (acik++ == 0 && !donuyor) OrnekSorular.yeniAcilis(); donuyor = false }
            override fun onActivityStopped(a: Activity) { acik--; donuyor = a.isChangingConfigurations }
            override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
            override fun onActivityResumed(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        })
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
