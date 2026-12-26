package tr.mehaz.app.sor

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import tr.mehaz.app.core.database.arama.Kelimeler
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.SorArama
import tr.mehaz.app.core.database.arama.SorKesiti
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.yz.YapayZeka
import tr.mehaz.app.yz.YzIsi
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** Sor'un gösterdiği yer; [terimler]: okuyucuda boyanacak ifadeler. */
data class SorYeri(val bulgu: LafizArama.Bulgu, val terimler: List<String>)

/** Cevabın bir cümlesi ve onu ispat eden yer. */
data class SorCumlesi(val metin: String, val yer: SorYeri)

/**
 * [cevap]: her cümlesinin alıntısı kitapta bulunmuş cevap. [yerler]: en ilgilisi önce. [yakin]: cevap vermeyen ama aranan en yakın
 * sayfalar. [not]: yapay zekâya ulaşılamadıysa sebebi; o zaman yalnız sorunun kelimeleri aranmıştır.
 */
data class SorSonucu(val soru: String, val cevap: List<SorCumlesi>, val yerler: List<SorYeri>, val yakin: List<SorYeri> = emptyList(), val not: YapayZeka.Durdu? = null)

/**
 * Sor (4.1.0, K101): soru → yapay zekâ arama ifadeleri yazar → telefon bütün kitapları arar ([SorArama]) → yapay zekâ bulunan
 * sayfalardan cevap verenleri seçer ve yalnız onlara dayanan kısa cevabı yazar → kod her cümlenin alıntısını sayfada arar,
 * bulamadığı cümleyi göstermez. Yapay zekâya ulaşılamazsa sorunun kelimeleri aranır.
 */
object SorServisi {
    enum class Adim(val yazi: String) { SORU("Soru inceleniyor"), KITAP("Kitaplar aranıyor"), CEVAP("Sayfalar okunuyor") }

    private val nesil = AtomicInteger()
    private val isci = Executors.newCachedThreadPool { Thread(it, "sor").apply { isDaemon = true } }
    private val ana = Handler(Looper.getMainLooper())

    fun birak() { nesil.incrementAndGet() }

    /** [adim] ve [sonuc] ana iş parçacığında, yalnız bu soru günceldeyken çağrılır. */
    fun sor(c: Context, soru: String, kapsam: List<String>?, adim: (Adim) -> Unit, sonuc: (Result<SorSonucu>) -> Unit) {
        val app = c.applicationContext
        val no = nesil.incrementAndGet()
        val gecerli = { no == nesil.get() }
        fun ekrana(is_: () -> Unit) = ana.post { if (gecerli()) is_() }
        isci.execute {
            val r = runCatching { cevapla(app, soru, kapsam, gecerli) { a -> ekrana { adim(a) } } }
            r.exceptionOrNull()?.let { Log.e(ETIKET, "Soru cevaplanamadı", it) }
            ekrana { sonuc(r) }
        }
    }

    private fun cevapla(app: Context, soru: String, kapsam: List<String>?, gecerli: () -> Boolean, adim: (Adim) -> Unit): SorSonucu {
        adim(Adim.SORU)
        var not: YapayZeka.Durdu? = null
        val ifadeler = try {
            // Okunamayan cevapta sorunun kendi kelimeleriyle sürer.
            SorIstemi.sorguCoz(YapayZeka.sor(app, YzIsi.SOR, SorIstemi.SORGU, soru, YEDEK_SORGU_SN, json = true).second)
        } catch (e: YapayZeka.Durdu) {
            not = e
            null
        }
        if (ifadeler != null && ifadeler.isEmpty()) return SorSonucu(soru, emptyList(), emptyList())
        adim(Adim.KITAP)
        val kokler = (ifadeler.orEmpty() + soru).flatMapTo(HashSet(), Kelimeler::kokler)
        // Arama bağlantısı yalnız arama iş parçacığında kullanılır.
        val bulunan = CompletableFuture<List<SorArama.Yer>>()
        AramaServisi.sirada {
            try {
                bulunan.complete(SorArama(KutuphaneDeposu.arama(app)).ara(soru, ifadeler.orEmpty(), kapsam, ADAY) { !gecerli() })
            } catch (t: Throwable) {
                bulunan.completeExceptionally(t)
            }
        }
        val adaylar = bulunan.get()
        fun yer(y: SorArama.Yer, aralik: IntRange? = null) = y.bulgu(kokler, aralik).let { b ->
            SorYeri(b, Kelimeler.boyama(if (aralik == null) b.pasaj.metin else y.metin.substring(aralik)))
        }
        fun yakin() = adaylar.take(YAKIN).map { yer(it) }
        if (adaylar.isEmpty() || not != null) return SorSonucu(soru, emptyList(), yakin(), not = not)
        adim(Adim.CEVAP)
        val sayfalar = adaylar.map { y -> y.ad to Kelimeler.sade(y.metin.substring(SorKesiti.sec(y.metin, kokler, SAYFA_HARF))) }
        val cevap = try {
            val istek = SorIstemi.cevapSorusu(soru, sayfalar)
            fun iste(i: String) = SorIstemi.cevapCoz(YapayZeka.sor(app, YzIsi.SOR, SorIstemi.CEVAP, i, YEDEK_CEVAP_SN, json = true).second, adaylar.map { it.esli })
            val ilk = iste(istek)
            if (ilk != null && (ilk.cumleler.isNotEmpty() || ilk.atilan == 0) || !gecerli()) ilk
            else runCatching { iste(istek + SorIstemi.YENIDEN) }.getOrNull() ?: ilk
        } catch (e: YapayZeka.Durdu) {
            return SorSonucu(soru, emptyList(), yakin(), not = e)
        } ?: return SorSonucu(soru, emptyList(), yakin(), not = YapayZeka.Durdu(YapayZeka.Sebep.YOGUN, "Cevap okunamadı; yeniden dene."))
        val alinti = cevap.cumleler.groupBy { it.sayfa }.mapValues { it.value.first().yer }
        return SorSonucu(
            soru, cevap.cumleler.map { SorCumlesi(it.metin, yer(adaylar[it.sayfa], it.yer)) },
            cevap.sayfalar.map { yer(adaylar[it], alinti[it]) },
            yakin = if (cevap.sayfalar.isEmpty()) yakin() else emptyList(),
        )
    }

    /** Yapay zekâya giden sayfa sayısı ve sayfa başına harf; sınavdaki gibi (docs/07_KALITE/SOR_SINAVI.md). */
    private const val ADAY = 40
    private const val SAYFA_HARF = 3000
    private const val YAKIN = 10
    private const val YEDEK_SORGU_SN = 5L
    private const val YEDEK_CEVAP_SN = 10L
    private const val ETIKET = "Sor"
}
