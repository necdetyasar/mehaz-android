package tr.mehaz.app.dizin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.anlam.AnlamDizinleyici
import tr.mehaz.app.anlam.AnlamDurumu
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu

/**
 * Dizin işlerinin tek kapısı: lafız ve anlam dizinleyicilerini başlatır; yapılacak iş olan dizinleyici onları arka
 * planda sürdüren [DizinHizmeti]'ni açar. Kitap eklenince, silinince, geri yüklenince, model etkinleşince ve uygulama açılınca çağrılır.
 */
object Dizinler {
    private fun ayar(context: Context) = context.applicationContext.getSharedPreferences("dizin", Context.MODE_PRIVATE)

    /**
     * Kendiliğinden çağrılır (uygulama açılınca, kitap/model değişince, hizmet yeniden başlayınca). Kullanıcı Kurulum'da
     * "Başlat"a basmadıysa iş yapılmaz, yalnız durum hesaplanır (1.23.0, K64); bastıysa yarım iş kaldığı yerden sürer.
     */
    fun baslat(context: Context) {
        val app = context.applicationContext
        // 2.0.0 (K69): kelime dizini kendiliğinden kurulur ("Başlat" düğmesi yok); anlam dizini kapalı.
        AramaDizinleyici.baslat(app)
        if (ANLAM_KAPALI) return
        if (!baslatildi(app)) {
            AnlamDizinleyici.durumYenile(app)
            return
        }
        AnlamDizinleyici.baslat(app)
    }

    /**
     * 2.0.0 (K69): yapay zekâ ve anlam araması ekrandan kalktı; anlam dizini hiç çalışmaz. Kod silinmedi
     * (OCR'dan sonra ayrı kararla dönebilir).
     */
    const val ANLAM_KAPALI = true

    /** Kurulum › Dizinler › "Başlat": kelime dizini, sonra anlam dizini hazırlanır (arka planda, bildirimle). */
    fun kullaniciBaslatti(context: Context) {
        val app = context.applicationContext
        ayar(app).edit().putBoolean(BASLATILDI, true).putBoolean("anlam_durduruldu", false).apply()
        baslatildiDurumu = true
        baslat(app)
    }

    /**
     * Kitap ya da model eklendi (ya da yedek geri yüklendi): yeni iş kendiliğinden başlamaz, "Başlat" yeniden görünür.
     * O an süren dizinleme varsa sürer (zaten kitapların hepsini dolaşır).
     */
    fun degisti(context: Context) {
        val app = context.applicationContext
        ayar(app).edit().putBoolean(BASLATILDI, false).apply()
        baslatildiDurumu = false
        baslat(app)
    }

    /** Kullanıcı "Başlat"a bastı mı (ekran bunu izler). */
    var baslatildiDurumu by mutableStateOf<Boolean?>(null)
        private set

    fun baslatildi(context: Context): Boolean = if (ANLAM_KAPALI) true.also { baslatildiDurumu = true } else
        // Anahtar hiç yazılmadıysa (1.22'den güncelleme) yarım iş varsa sürer; temiz kurulumda Başlat beklenir.
        ayar(context).let { a -> if (a.contains(BASLATILDI)) a.getBoolean(BASLATILDI, false) else a.getBoolean("bekliyor", false) }
            .also { baslatildiDurumu = it }

    private const val BASLATILDI = "baslatildi"

    /** Telefon yeniden açılınca ya da uygulama güncellenince sürmesi gereken iş var mı. */
    fun bekliyorMu(context: Context): Boolean = ayar(context).getBoolean("bekliyor", false)

    fun bekliyorKaydet(context: Context, bekliyor: Boolean) {
        ayar(context).edit().putBoolean("bekliyor", bekliyor).apply()
    }

    /** Kullanıcı anlam dizinini durdurdu: "Sürdür"e basana kadar kendiliğinden başlamaz. */
    fun anlamDurduruldu(context: Context): Boolean = ayar(context).getBoolean("anlam_durduruldu", false)

    fun anlamiDurdur(context: Context) {
        ayar(context).edit().putBoolean("anlam_durduruldu", true).apply()
        AnlamDizinleyici.durdur()
        // İşçi o anda beklemedeyse (ısı, pil) çalışan parti yok: "durduruldu" hemen yayımlansın, bildirim takılmasın.
        AnlamDizinleyici.baslat(context)
    }

    fun anlamiSurdur(context: Context) {
        kullaniciBaslatti(context)
    }

    /** Önce dizinlenecek kitaplar (seçim sırasıyla). Şema değişmez; ayar dosyasında tutulur. */
    fun oncelik(context: Context): List<String> =
        ayar(context).getString("oncelik", null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()

    fun oncelikKaydet(context: Context, kitaplar: List<String>) {
        ayar(context).edit().putString("oncelik", kitaplar.joinToString("\n")).apply()
        // Yeni sıra sonraki partide geçerli olsun.
        AnlamDizinleyici.yenidenBaslat(context)
    }

    internal fun sayi(n: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("tr")).format(n)

    /** Bildirim metni ve ilerleme çubuğu (hazır, toplam). Saf: testte denenir. */
    fun ozet(arama: DizinDurumu, anlam: AnlamDurumu): Triple<String, Int, Int> {
        if (arama is DizinDurumu.Hazirlaniyor) {
            return Triple(
                "Arama dizini: ${sayi(arama.hazirSayfa)} / ${sayi(arama.toplamSayfa)} sayfa",
                arama.hazirSayfa, arama.toplamSayfa,
            )
        }
        return when (anlam) {
            is AnlamDurumu.Hazirlaniyor -> Triple(
                "Anlam dizini: ${sayi(anlam.hazirSayfa)} / ${sayi(anlam.toplamSayfa)} sayfa" +
                    (anlam.sayfaIci?.let { " · $it" } ?: "") +
                    (anlam.hizMetni()?.let { " · $it" } ?: ""),
                anlam.hazirSayfa, anlam.toplamSayfa,
            )
            is AnlamDurumu.Bekliyor -> Triple(
                "Anlam dizini bekliyor: ${anlam.sebep} (${sayi(anlam.hazirSayfa)} / ${sayi(anlam.toplamSayfa)})",
                anlam.hazirSayfa, anlam.toplamSayfa,
            )
            else -> Triple("Dizin hazırlanıyor…", 0, 0)
        }
    }
}

/** Telefon açılınca ya da uygulama güncellenince yarım kalan dizin işini sürdürür. */
class DizinAlicisi : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // Hizmet burada, yayının verdiği kısa izin süresi içinde başlatılır; işi hizmet dizinleyicilere verir.
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED ->
                if (Dizinler.bekliyorMu(context)) DizinHizmeti.surdur(context)
        }
    }
}
