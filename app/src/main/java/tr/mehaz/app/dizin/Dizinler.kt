package tr.mehaz.app.dizin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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

    /** Dizinleyicileri başlatır; iş varsa onlar [DizinHizmeti]'ni açar (iş yoksa bildirim hiç görünmez). */
    fun baslat(context: Context) {
        val app = context.applicationContext
        AramaDizinleyici.baslat(app)
        AnlamDizinleyici.baslat(app)
    }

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
        ayar(context).edit().putBoolean("anlam_durduruldu", false).apply()
        baslat(context)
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
