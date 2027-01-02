package tr.mehaz.app.kutuphane

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/**
 * Telefonun arka plan kısıtı (4.3.0): indirme ve hazırlık arkada kesilir. Yalnız sistem "kısıtlı" diyorsa ya da süren iş gerçekten
 * kesildiyse gösterilir; kullanıcı uygulamayı kısıttan çıkarınca kendiliğinden kalkar.
 */
object PilKisiti {
    private const val KESILDI = "arkada_kesildi"
    private fun ayar(c: Context) = c.getSharedPreferences("sistem", Context.MODE_PRIVATE)

    fun isVar(c: Context): Boolean = !c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName) &&
        (c.getSystemService(ActivityManager::class.java).isBackgroundRestricted || ayar(c).getBoolean(KESILDI, false))

    /** Arkada iş sürerken (ön plan hizmetiyle) uygulamayı telefon mu kapattı; bellek bitmesi ve kullanıcının kapatması sayılmaz. */
    fun kesilmeMi(sebep: Int, onem: Int, sinyal: Int): Boolean = onem == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE && when (sebep) {
        ApplicationExitInfo.REASON_OTHER, ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE, ApplicationExitInfo.REASON_FREEZER -> true
        ApplicationExitInfo.REASON_SIGNALED -> sinyal == 9
        else -> false
    }

    fun kesildi(c: Context) = ayar(c).edit().putBoolean(KESILDI, true).apply()

    /** Uygulamanın sistemdeki sayfası (pil ayarı oradadır). */
    fun ac(c: Context) = c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", c.packageName, null)))
}
