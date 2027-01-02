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
import tr.mehaz.app.yz.TelefonModeli
import tr.mehaz.app.yz.YapayZeka
import tr.mehaz.app.yz.YzIsi
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** Sor'un gösterdiği yer; [terimler]: okuyucuda boyanacak ifadeler. [cumleler]: cevabın, alıntısı bu sayfada bulunan cümleleri. */
data class SorYeri(val bulgu: LafizArama.Bulgu, val terimler: List<String>, val cumleler: List<String> = emptyList())

/**
 * [yerler]: cevap ve dayandığı yerler; cümlesi olan önce. [yakin]: cevap vermeyen ama aranan en yakın sayfalar. [not]: yapay
 * zekâya ulaşılamadıysa sebebi; o zaman yalnız arama yapılmıştır.
 */
data class SorSonucu(val soru: String, val yerler: List<SorYeri> = emptyList(), val yakin: List<SorYeri> = emptyList(), val not: YapayZeka.Durdu? = null) {
    /** Ekrana kendiliğinden gelen yerler: yapay zekâya ulaşılamadıysa bulunan yakın yerler. */
    val gosterilecek: List<SorYeri> get() = if (not != null) yerler.ifEmpty { yakin } else yerler
}

/**
 * Sor (4.1.0, K101): soru → yapay zekâ arama ifadeleri yazar → telefon bütün kitapları arar ([SorArama]) → yapay zekâ bulunan
 * sayfalardan cevap verenleri seçer ve yalnız onlara dayanan kısa cevabı yazar → kod her cümlenin alıntısını sayfada arar,
 * bulamadığı cümleyi göstermez. Yapay zekâya ulaşılamazsa sorunun kelimeleri, telefonda model varsa çevirisiyle birlikte aranır (K103).
 */
object SorServisi {
    enum class Adim(val yazi: String) { SORU("Soru inceleniyor"), TELEFON("Soru telefonda çevriliyor"), KITAP("Kitaplar aranıyor"), CEVAP("Sayfalar okunuyor") }

    private val nesil = AtomicInteger()
    private val isci = Executors.newCachedThreadPool { Thread(it, "sor").apply { isDaemon = true } }
    private val ana by lazy { Handler(Looper.getMainLooper()) }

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

    /** Devam sorusunu önceki soruyla birleştirip tek başına anlaşılan soru yapar; [sonuc] ana iş parçacığında. */
    fun birlestir(c: Context, onceki: String, devam: String, sonuc: (String) -> Unit) {
        val app = c.applicationContext
        val no = nesil.incrementAndGet()
        isci.execute {
            val tam = birlestir(onceki, devam) { sistem, istek -> YapayZeka.sor(app, YzIsi.SOR, sistem, istek, YEDEK_SORGU_SN, json = true).second }
            ana.post { if (no == nesil.get()) sonuc(tam) }
        }
    }

    /** Yapay zekâya ulaşılamazsa iki soru yan yana kalır: aramada ikisinin kelimeleri de geçer. */
    internal fun birlestir(onceki: String, devam: String, yz: (String, String) -> String): String =
        runCatching { SorIstemi.devamCoz(yz(SorIstemi.DEVAM, SorIstemi.devamSorusu(onceki, devam))) }.getOrNull() ?: "$onceki $devam"

    private fun cevapla(app: Context, soru: String, kapsam: List<String>?, gecerli: () -> Boolean, adim: (Adim) -> Unit): SorSonucu = cevapla(
        soru, gecerli, adim,
        yz = { sistem, istek, yedekSn -> YapayZeka.sor(app, YzIsi.SOR, sistem, istek, yedekSn, json = true).second },
        ara = { ifadeler ->
            // Arama bağlantısı yalnız arama iş parçacığında kullanılır.
            val bulunan = CompletableFuture<List<SorArama.Yer>>()
            AramaServisi.sirada {
                try {
                    bulunan.complete(SorArama(KutuphaneDeposu.arama(app)).ara(soru, ifadeler, kapsam, ADAY) { !gecerli() })
                } catch (t: Throwable) {
                    bulunan.completeExceptionally(t)
                }
            }
            bulunan.get()
        },
        telefon = if (TelefonModeli.hazir(app)) ({
            runCatching { TelefonModeli.cevir(app, soru, if (Kelimeler.dil(soru) == "ar") "tr" else "ar") }.onFailure { Log.w(ETIKET, "Soru telefonda çevrilemedi", it) }.getOrNull()
        }) else null,
    )

    /** [yz]: sistem yazısı, istek, yedek süresi → cevap. [telefon]: sorunun öteki dile çevirisi (telefondaki model), çeviremezse null. */
    internal fun cevapla(
        soru: String, gecerli: () -> Boolean, adim: (Adim) -> Unit, yz: (String, String, Long) -> String,
        ara: (List<String>) -> List<SorArama.Yer>, telefon: (() -> String?)?,
    ): SorSonucu {
        adim(Adim.SORU)
        var not: YapayZeka.Durdu? = null
        val ifadeler = try {
            // Okunamayan cevapta sorunun kendi kelimeleriyle sürer.
            SorIstemi.sorguCoz(yz(SorIstemi.SORGU, soru, YEDEK_SORGU_SN))
        } catch (e: YapayZeka.Durdu) {
            not = e
            null
        }
        if (ifadeler != null && ifadeler.isEmpty()) return SorSonucu(soru)
        val ceviri = if (not != null && telefon != null && gecerli()) { adim(Adim.TELEFON); telefon() } else null
        adim(Adim.KITAP)
        val kokler = (ifadeler.orEmpty() + soru).flatMapTo(HashSet(), Kelimeler::kokler)
        // Telefonun çevirisi ayrı aranır, iki sonuç sırayla karışır: sınavda tek aramadan iyi çıktı (SOR_SINAVI.md).
        val asil = ara(ifadeler.orEmpty())
        val adaylar = if (ceviri == null) asil else ara(listOf(ceviri)).let { c ->
            (0 until maxOf(asil.size, c.size)).flatMap { listOfNotNull(asil.getOrNull(it), c.getOrNull(it)) }.distinctBy { it.kitap to it.sayfaNo }
        }
        fun yer(y: SorArama.Yer, araliklar: List<IntRange> = emptyList()) = y.bulgu(kokler, araliklar.firstOrNull()).let { b ->
            SorYeri(b, if (araliklar.isEmpty()) Kelimeler.boyama(b.pasaj.metin) else araliklar.flatMap { Kelimeler.boyama(y.metin.substring(it)) }.distinct())
        }
        fun yakin() = adaylar.take(YAKIN).map { yer(it) }
        if (adaylar.isEmpty() || not != null) return SorSonucu(soru, yakin = yakin(), not = not)
        adim(Adim.CEVAP)
        val sayfalar = adaylar.map { y -> y.ad to Kelimeler.sade(y.metin.substring(SorKesiti.sec(y.metin, kokler, SAYFA_HARF))) }
        val cevap = try {
            val istek = SorIstemi.cevapSorusu(soru, sayfalar)
            fun iste(i: String) = SorIstemi.cevapCoz(yz(SorIstemi.CEVAP, i, YEDEK_CEVAP_SN), adaylar.map { it.esli })
            val ilk = iste(istek)
            if (ilk != null && (ilk.cumleler.isNotEmpty() || ilk.atilan == 0) || !gecerli()) ilk
            else runCatching { iste(istek + SorIstemi.YENIDEN) }.getOrNull() ?: ilk
        } catch (e: YapayZeka.Durdu) {
            return SorSonucu(soru, yakin = yakin(), not = e)
        } ?: return SorSonucu(soru, yakin = yakin(), not = YapayZeka.Durdu(YapayZeka.Sebep.YOGUN, "Cevap okunamadı; yeniden dene."))
        // Cümlesi olan sayfalar önce gelir; bir sayfanın bütün cümleleri kendi yerinde görünür.
        val cumleler = cevap.cumleler.groupBy { it.sayfa }
        return SorSonucu(
            soru,
            yerler = (cumleler.keys + cevap.sayfalar).map { s -> yer(adaylar[s], cumleler[s].orEmpty().map { it.yer }).copy(cumleler = cumleler[s].orEmpty().map { it.metin }) },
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
