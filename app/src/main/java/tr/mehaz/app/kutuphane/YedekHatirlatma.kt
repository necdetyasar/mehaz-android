package tr.mehaz.app.kutuphane

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.yedek.YedekKapsami
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Son yedeğin tarihi ve hatırlatma (3.0.3, K80). Kişisel kayıt varken 30 gündür yedek alınmadıysa Defterim'de bir kart
 * çıkar; "Sonra" 7 gün erteler. Yalnız bu telefonda tutulur, yedeğe girmez; bildirim gönderilmez.
 */
object YedekHatirlatma {
    private const val GUN = 24L * 60 * 60 * 1000
    private const val SURE = 30 * GUN
    private const val ERTELEME = 7 * GUN
    private var surum by mutableIntStateOf(0)

    private fun p(c: Context) = c.applicationContext.getSharedPreferences("yedek", Context.MODE_PRIVATE)

    /** Yedek yazılıp denetlendi (ana iş parçacığında çağrılır). */
    fun alindi(c: Context, kapsam: YedekKapsami) {
        p(c).edit().putLong("son", System.currentTimeMillis()).putString("kapsam", kapsam.ad).remove("ertele").apply()
        surum++
    }

    fun ertele(c: Context) {
        p(c).edit().putLong("ertele", System.currentTimeMillis() + ERTELEME).apply()
        surum++
    }

    /** Son yedeğin zamanı; 3.0.3'ten önce alınmışsa sistem kaydından (14 gün), o da yoksa null. */
    private fun son(c: Context): Long? {
        surum
        return p(c).getLong("son", 0L).takeIf { it > 0 } ?: Sistem.ozet?.kayitlar?.firstOrNull { it.kod == "YEDEK_ALINDI" }?.zaman
    }

    fun ozet(c: Context): String {
        val z = son(c) ?: return "Henüz yedek yok"
        val tur = when (p(c).getString("kapsam", null)) {
            YedekKapsami.TAM.ad -> " · Tam"
            YedekKapsami.KISISEL.ad -> " · Kişisel"
            else -> ""
        }
        return "Son yedek: " + SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("tr")).format(Date(z)) + tur
    }

    /** Ayarlar satırının sağındaki değer: "12 gün önce" (3.3.1, K86). */
    fun kisa(c: Context): String = son(c)?.let { gunOnce(it, System.currentTimeMillis(), java.util.TimeZone.getDefault()) } ?: "Yok"

    /** Takvim gününe göre; saat farkına göre değil. Saf: testte denenir. */
    internal fun gunOnce(zaman: Long, simdi: Long, bolge: java.util.TimeZone): String {
        fun gun(t: Long) = Math.floorDiv(t + bolge.getOffset(t), GUN)
        return when (val n = gun(simdi) - gun(zaman)) {
            in Long.MIN_VALUE..0L -> "Bugün"
            1L -> "Dün"
            else -> "$n gün önce"
        }
    }

    /** Ezber, hafıza ya da konuşma var mı (3.4.0, K90); uygulama öne gelince arka planda okunur. */
    @Volatile private var mimVar = false

    fun yenile(c: Context) {
        val app = c.applicationContext
        KutuphaneDeposu.yazici.execute {
            val v = runCatching {
                KutuphaneDeposu.okuma(app).tek("SELECT EXISTS(SELECT 1 FROM hifz) OR EXISTS(SELECT 1 FROM memory) OR EXISTS(SELECT 1 FROM chat_thread)") { it.int(0) == 1 }
            }.getOrNull() ?: return@execute
            if (v != mimVar) { mimVar = v; android.os.Handler(android.os.Looper.getMainLooper()).post { surum++ } }
        }
    }

    private fun kisiselVar(): Boolean {
        surum
        if (mimVar) return true
        val d = Defterim.durum as? DefterDurumu.Hazir
        if (d != null && (d.yerImleri.isNotEmpty() || d.vurgular.isNotEmpty() || d.pasajlar.isNotEmpty())) return true
        val k = Kitaplar.liste as? KitapListesi.Hazir ?: return false
        return (k.kitaplar + k.arsiv).any { it.kontrolSayfa > 0 }
    }

    /** Kişisel kayıt var ve 30 gündür (hiç alınmadıysa kurulumdan beri) yedek yok. */
    fun gecikti(c: Context): Boolean {
        if (!kisiselVar()) return false
        val bas = son(c) ?: runCatching { c.packageManager.getPackageInfo(c.packageName, 0).firstInstallTime }.getOrNull() ?: return false
        return System.currentTimeMillis() - bas > SURE
    }

    fun kartGoster(c: Context): Boolean {
        surum
        return System.currentTimeMillis() > p(c).getLong("ertele", 0L) && gecikti(c)
    }
}
