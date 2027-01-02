package tr.mehaz.app.sor

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.arama.Hazirlik
import tr.mehaz.app.core.database.arama.Kelimeler
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.yz.YapayZeka
import tr.mehaz.app.yz.YzAyari
import tr.mehaz.app.yz.YzIsi
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Hazırlığın ekrandaki durumu. */
sealed interface HazirlikDurumu {
    /** Yapay zekâ anahtarı yok ya da sağlayıcı bu iş için model vermiyor. */
    data object Yok : HazirlikDurumu
    data class Suruyor(val hazir: Int, val toplam: Int) : HazirlikDurumu
    /** Bugünlük bitti ya da ulaşılamadı; uygulama açılınca kendiliğinden sürer. */
    data class Bekliyor(val sebep: String, val hazir: Int, val toplam: Int) : HazirlikDurumu
    data class Durduruldu(val hazir: Int, val toplam: Int) : HazirlikDurumu
    data class Hazir(val sayfa: Int) : HazirlikDurumu
}

/**
 * Kitapları Sor'a hazırlar (4.1.0, K101): yapay zekâ her sayfanın cevapladığı soruları yazar, arama onlara da bakar. Kitap zaten
 * eklendiği anda aranır; hazırlık yalnız dolaylı soruda isabeti artırır. Kesilirse kaldığı yerden sürer. Ücretli anahtarda
 * da gider sınırlı kalsın diye günde en çok [GUNLUK] sayfa hazırlanır (ücretsiz hak da bu kadardır).
 */
object Hazirlayici {
    var durum: HazirlikDurumu by mutableStateOf(HazirlikDurumu.Yok)
        private set

    private val isci = Executors.newSingleThreadExecutor { r ->
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "hazirlik")
    }
    private val ana = Handler(Looper.getMainLooper())
    private val calisiyor = AtomicBoolean(false)
    private val tekrar = AtomicBoolean(false)
    @Volatile private var durdu = false

    private fun ayar(c: Context) = c.getSharedPreferences("hazirlik", Context.MODE_PRIVATE)

    val isVar: Boolean get() = calisiyor.get()

    fun durdur(c: Context) { ayar(c).edit().putBoolean("durdu", true).apply(); durdu = true; baslat(c) }
    fun surdur(c: Context) { ayar(c).edit().putBoolean("durdu", false).apply(); durdu = false; baslat(c) }

    /** Yapılacak iş varsa sürdürür; çalışıyorsa bitince bir tur daha bakar. */
    fun baslat(c: Context) {
        val app = c.applicationContext
        tekrar.set(true)
        if (!calisiyor.compareAndSet(false, true)) return
        isci.execute {
            try {
                while (tekrar.getAndSet(false)) calistir(app)
            } catch (t: Throwable) {
                Log.e(ETIKET, "Hazırlık durdu", t)
            } finally {
                calisiyor.set(false)
                if (tekrar.get()) baslat(app)
            }
        }
    }

    private fun calistir(app: Context) {
        durdu = ayar(app).getBoolean("durdu", false)
        if (!YzAyari.isVar(app, YzIsi.HAZIRLIK)) return yaz(HazirlikDurumu.Yok)
        val vt = KutuphaneDeposu.vt(app)
        val h = Hazirlik(vt)
        val ilk = h.durum()
        if (ilk.hazir >= ilk.toplam) return yaz(HazirlikDurumu.Hazir(ilk.toplam))
        if (durdu) return yaz(HazirlikDurumu.Durduruldu(ilk.hazir, ilk.toplam))
        yaz(HazirlikDurumu.Suruyor(ilk.hazir, ilk.toplam))
        tr.mehaz.app.dizin.DizinHizmeti.baslat(app)
        var sebep: String? = null
        var parti = 0
        try {
            kitap@ for (k in h.kitaplar()) {
                var sira = 0
                while (true) {
                    if (durdu || tekrar.get()) break@kitap
                    val l = h.bekleyen(k, sira, SAYFA)
                    if (l.isEmpty()) break
                    val metinler = l.map { Kelimeler.sade(it.metin).take(SAYFA_HARF) }
                    // Kapak ve boş sayfa sorulmaz.
                    val (bos, dolu) = l.indices.partition { metinler[it].count(Char::isLetter) < EN_AZ_HARF }
                    bos.forEach { h.yaz(l[it], emptyList()) }
                    // İstek uzunluğu sınırlı kalır; sığmayan sayfa sonraki isteğe kalır.
                    var harf = 0
                    val giden = dolu.takeWhile { i -> harf += metinler[i].length; harf <= ISTEK_HARF || harf == metinler[i].length }
                    sira = (if (giden.size < dolu.size) l[dolu[giden.size]].sira else l.last().sira + 1)
                    if (giden.isEmpty()) continue
                    if (app.getSystemService(PowerManager::class.java).isPowerSaveMode) { sebep = "Pil tasarrufu açık"; break@kitap }
                    if (bugunku(app) + giden.size > GUNLUK) { sebep = ""; break@kitap }
                    val cevap = try {
                        iste(app, giden.map { metinler[it] })
                    } catch (e: YapayZeka.Durdu) {
                        sebep = when (e.sebep) {
                            YapayZeka.Sebep.HAK -> ""
                            else -> e.message
                        }
                        break@kitap
                    }
                    // Cevapta olmayan sayfa işaretlenmez; sonraki açılışta yeniden denenir.
                    cevap?.forEach { (i, sorular) -> h.yaz(l[giden[i]], sorular) }
                    if (cevap != null) hakDus(app, giden.size)
                    if (++parti % 5 == 0) {
                        // Yazılan sorular aramaya hemen girer; dizini tek iş parçacığı yazar.
                        AramaDizinleyici.baslat(app)
                        h.durum().let { yaz(HazirlikDurumu.Suruyor(it.hazir, it.toplam)) }
                    }
                }
            }
        } finally {
            AramaDizinleyici.baslat(app)
        }
        val d = h.durum()
        yaz(
            when {
                durdu -> HazirlikDurumu.Durduruldu(d.hazir, d.toplam)
                d.hazir >= d.toplam -> HazirlikDurumu.Hazir(d.toplam)
                else -> HazirlikDurumu.Bekliyor(sebep ?: "Sonra sürecek", d.hazir, d.toplam)
            },
        )
    }

    /** Sunucu yoğunsa birkaç kez bekleyip yeniden dener; cevap okunamazsa null. */
    private fun iste(app: Context, sayfalar: List<String>): Map<Int, List<String>>? {
        var deneme = 0
        while (true) try {
            return SorIstemi.hazirlikCoz(YapayZeka.sor(app, YzIsi.HAZIRLIK, SorIstemi.HAZIRLIK, SorIstemi.hazirlikSorusu(sayfalar), null, json = true).second, sayfalar.size)
        } catch (e: YapayZeka.Durdu) {
            if (e.sebep != YapayZeka.Sebep.YOGUN || ++deneme > DENEME) throw e
            repeat(65) { if (!durdu && !tekrar.get()) Thread.sleep(1000) }
            if (durdu || tekrar.get()) return null
        }
    }

    private fun bugunku(app: Context): Int = ayar(app).let { if (it.getString("gun", null) == YapayZeka.bugun()) it.getInt("sayfa", 0) else 0 }

    /** Yalnız cevabı gelen sayfa haktan düşer (4.3.0). */
    private fun hakDus(app: Context, sayfa: Int) = ayar(app).edit().putInt("sayfa", bugunku(app) + sayfa).putString("gun", YapayZeka.bugun()).apply()

    private fun yaz(d: HazirlikDurumu) { ana.post { durum = d } }

    private const val SAYFA = 8
    private const val SAYFA_HARF = 3400
    private const val ISTEK_HARF = 14_000
    private const val EN_AZ_HARF = 40
    private const val DENEME = 5
    private const val GUNLUK = 4000
    private const val ETIKET = "Hazirlik"
}
