package tr.mehaz.app.ag

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** "Yalnız Wi-Fi" (4.3.0, K106): açıkken kitap ve telefon modeli mobil veriyle inmez. Yapay zekâ ve listeler etkilenmez. */
object YalnizWifi {
    private fun ayar(c: Context) = c.getSharedPreferences("indirme", Context.MODE_PRIVATE)
    fun acik(c: Context): Boolean = ayar(c).getBoolean("wifi", false)
    fun yap(c: Context, acik: Boolean) = ayar(c).edit().putBoolean("wifi", acik).apply()

    /** Şu an büyük dosya indirilebilir mi. Hiç ağ yoksa true: sebebi indirme kendisi söyler. */
    fun izin(c: Context): Boolean {
        if (!acik(c)) return true
        val m = c.getSystemService(ConnectivityManager::class.java)
        val ag = m.getNetworkCapabilities(m.activeNetwork) ?: return true
        return ag.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || ag.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
