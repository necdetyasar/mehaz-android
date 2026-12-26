package tr.mehaz.app.dizin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu
import tr.mehaz.app.model.AnlamDizinleyici
import tr.mehaz.app.model.TaramaDurumu

/**
 * Dizin işlerinin tek kapısı: kelime (arama) dizinleyicisini başlatır; yapılacak iş varsa dizinleyici onu arka planda
 * sürdüren [DizinHizmeti]'ni açar. Kitap eklenince, silinince, geri yüklenince ve uygulama açılınca çağrılır.
 * Kelime dizini kendiliğinden kurulur; anlam dizini yalnız kullanıcı bir Anlam modeli eklediyse (3.1.0, K81).
 */
object Dizinler {
    private fun ayar(context: Context) = context.applicationContext.getSharedPreferences("dizin", Context.MODE_PRIVATE)

    fun baslat(context: Context) {
        AramaDizinleyici.baslat(context.applicationContext)
        // 3.1.0 (K81): Anlam modeli seçiliyse kitaplar anlam araması için de taranır; model yoksa hemen biter.
        AnlamDizinleyici.baslat(context.applicationContext)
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

    /** Bildirim başlığı: iki ayrı iş karışmasın (3.2.1, K83). */
    fun baslik(arama: DizinDurumu, tarama: TaramaDurumu): String = when {
        arama !is DizinDurumu.Hazirlaniyor && (tarama is TaramaDurumu.Suruyor || tarama is TaramaDurumu.Bekliyor) -> "Sor için kitaplar taranıyor"
        else -> "Arama dizini hazırlanıyor"
    }

    /** İki işin birlikte bildirimi: önce kelime dizini, o bitince kitap taraması gösterilir. */
    fun ozet(arama: DizinDurumu, tarama: TaramaDurumu): Triple<String, Int, Int> = when {
        arama is DizinDurumu.Hazirlaniyor -> ozet(arama)
        tarama is TaramaDurumu.Suruyor -> Triple(
            "${sayi(tarama.hazir)} / ${sayi(tarama.toplam)} sayfa · %${tarama.hazir * 100L / tarama.toplam.coerceAtLeast(1)}", tarama.hazir, tarama.toplam,
        )
        tarama is TaramaDurumu.Bekliyor -> Triple("Tarama bekliyor: ${tarama.sebep}", tarama.hazir, tarama.toplam)
        else -> ozet(arama)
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
