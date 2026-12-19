package tr.mehaz.app.dizin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu

/**
 * Dizin işlerinin tek kapısı: kelime (arama) dizinleyicisini başlatır; yapılacak iş varsa dizinleyici onu arka planda
 * sürdüren [DizinHizmeti]'ni açar. Kitap eklenince, silinince, geri yüklenince ve uygulama açılınca çağrılır.
 * 2.1.0 (K70): anlam dizini ve yapay zekâ kaldırıldı; kelime dizini kendiliğinden kurulur.
 */
object Dizinler {
    private fun ayar(context: Context) = context.applicationContext.getSharedPreferences("dizin", Context.MODE_PRIVATE)

    fun baslat(context: Context) {
        AramaDizinleyici.baslat(context.applicationContext)
    }

    /** Kitap eklendi, silindi ya da yedek geri yüklendi: eksik sayfalar dizinlenir. */
    fun degisti(context: Context) = baslat(context)

    /** Telefon yeniden açılınca ya da uygulama güncellenince sürmesi gereken iş var mı. */
    fun bekliyorMu(context: Context): Boolean = ayar(context).getBoolean("bekliyor", false)

    fun bekliyorKaydet(context: Context, bekliyor: Boolean) {
        ayar(context).edit().putBoolean("bekliyor", bekliyor).apply()
    }

    internal fun sayi(n: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("tr")).format(n)

    /** Bildirim metni ve ilerleme çubuğu (hazır, toplam). Saf: testte denenir. */
    fun ozet(arama: DizinDurumu): Triple<String, Int, Int> = when (arama) {
        is DizinDurumu.Hazirlaniyor -> Triple(
            "Arama dizini: ${sayi(arama.hazirSayfa)} / ${sayi(arama.toplamSayfa)} sayfa",
            arama.hazirSayfa, arama.toplamSayfa,
        )
        else -> Triple("Dizin hazırlanıyor…", 0, 0)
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
