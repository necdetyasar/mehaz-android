package tr.mehaz.app.dizin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu
import tr.mehaz.app.sor.Hazirlayici
import tr.mehaz.app.sor.HazirlikDurumu

/**
 * Dizin işlerinin tek kapısı: kelime (arama) dizinleyicisini başlatır; yapılacak iş varsa dizinleyici onu arka planda
 * sürdüren [DizinHizmeti]'ni açar. Kitap eklenince, silinince, geri yüklenince ve uygulama açılınca çağrılır.
 * Kelime dizini kendiliğinden kurulur; Sor hazırlığı yapay zekâ anahtarı varsa çalışır (K101).
 */
object Dizinler {
    private fun ayar(context: Context) = context.applicationContext.getSharedPreferences("dizin", Context.MODE_PRIVATE)

    fun baslat(context: Context) {
        AramaDizinleyici.baslat(context.applicationContext)
        // 4.1.0 (K101): Sor hazırlığı; yapay zekâ anahtarı yoksa hemen biter.
        Hazirlayici.baslat(context.applicationContext)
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
    fun baslik(arama: DizinDurumu, tarama: HazirlikDurumu): String = if (sorIsi(arama, tarama)) "Sor iyileştiriliyor" else "Arama dizini hazırlanıyor"

    /** Süren iş kelime dizini değil, Sor'un iyileştirmesi mi. */
    fun sorIsi(arama: DizinDurumu, tarama: HazirlikDurumu): Boolean =
        arama !is DizinDurumu.Hazirlaniyor && (tarama is HazirlikDurumu.Suruyor || tarama is HazirlikDurumu.Bekliyor)

    /** Sor'un isteğe bağlı iyileştirmesi: kitaplar bu bitmeden de aranır, yazı önce onu söyler (K103). */
    fun iyilestirme(hazir: Int, toplam: Int, sebep: String): String =
        listOf("Kitaplar aranabilir", "%${hazir * 100L / toplam.coerceAtLeast(1)}", sebep).filter { it.isNotEmpty() }.joinToString(" · ")

    /** İki işin birlikte bildirimi: önce kelime dizini, o bitince Sor hazırlığı gösterilir. */
    fun ozet(arama: DizinDurumu, tarama: HazirlikDurumu): Triple<String, Int, Int> = when {
        arama is DizinDurumu.Hazirlaniyor -> ozet(arama)
        tarama is HazirlikDurumu.Suruyor -> Triple(iyilestirme(tarama.hazir, tarama.toplam, ""), tarama.hazir, tarama.toplam)
        tarama is HazirlikDurumu.Bekliyor -> Triple(iyilestirme(tarama.hazir, tarama.toplam, tarama.sebep), tarama.hazir, tarama.toplam)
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
