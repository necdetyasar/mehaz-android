package tr.mehaz.app.mim

import android.content.Context
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.IsiHizi
import tr.mehaz.app.PilIsisi
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Kitap taramasının (anlam dizini) ekrandaki durumu. */
sealed interface TaramaDurumu {
    /** Anlam modeli seçili değil ya da daha bakılmadı. */
    data object Yok : TaramaDurumu
    data class Suruyor(val model: String, val hazir: Int, val toplam: Int, val kalanDakika: Int?) : TaramaDurumu
    data class Bekliyor(val sebep: String, val hazir: Int, val toplam: Int) : TaramaDurumu
    data class Durduruldu(val hazir: Int, val toplam: Int) : TaramaDurumu
    data class Hazir(val kitap: Int, val sayfa: Int) : TaramaDurumu
    data class Hata(val mesaj: String) : TaramaDurumu
}

/**
 * Kitapları seçili Anlam modeliyle arka planda tarar (3.1.0, K81). Kesilirse kaldığı yerden sürer; ısınmada, pil
 * azken ve pil tasarrufunda bekler. Karşılaştırma için istenen iş önce yapılır.
 */
object AnlamDizinleyici {
    var durum: TaramaDurumu by mutableStateOf(TaramaDurumu.Yok)
        private set

    /** Karşılaştırma hazırlığı: modeller ve kitaplar; bitince null. */
    var deneme: Pair<List<String>, List<String>>? by mutableStateOf(null)
        private set

    private val isci = Executors.newSingleThreadExecutor { r ->
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "anlam-dizini")
    }
    private val ana = Handler(Looper.getMainLooper())
    private val calisiyor = AtomicBoolean(false)
    private val tekrar = AtomicBoolean(false)
    @Volatile private var durdu = false
    /** Yalnız tarama iş parçacığında. */
    private var hiz = IsiHizi.TAM

    private fun ayar(c: Context) = c.getSharedPreferences("mim", Context.MODE_PRIVATE)

    /** Taranacak kitaplar; null: hepsi. */
    fun kapsam(c: Context): List<String>? = ayar(c).getStringSet("taranacak", null)?.toList()?.takeIf { it.isNotEmpty() }

    fun kapsamSec(c: Context, kitaplar: Set<String>) {
        ayar(c).edit().apply { if (kitaplar.isEmpty()) remove("taranacak") else putStringSet("taranacak", kitaplar) }.apply()
        yenidenBasla(c)
    }

    fun durdur(c: Context) {
        ayar(c).edit().putBoolean("tarama_durdu", true).apply()
        durdu = true
        yenidenBasla(c)
    }

    /** Tarama yalnız şarjda mı sürsün (3.5.0, K92). */
    fun yalnizSarj(c: Context): Boolean = ayar(c).getBoolean("tarama_sarjda", false)

    fun yalnizSarjSec(c: Context, y: Boolean) {
        ayar(c).edit().putBoolean("tarama_sarjda", y).apply()
        yenidenBasla(c)
    }

    fun surdur(c: Context) {
        ayar(c).edit().putBoolean("tarama_durdu", false).apply()
        durdu = false
        yenidenBasla(c)
    }

    fun denemeyeHazirla(c: Context, modeller: List<String>, kitaplar: List<String>) {
        deneme = modeller to kitaplar
        surdur(c)
    }

    /** Bu modelin dizini silinip baştan kurulur (tarifi değişti). Silme, taramayla aynı iş parçacığındadır. */
    fun sifirla(c: Context, id: String) {
        sifirlanacak.add(id)
        yenidenBasla(c)
    }

    /** Tarama işi elde mi (beklerken de true). */
    val isVar: Boolean get() = calisiyor.get()

    private val sifirlanacak = java.util.concurrent.ConcurrentLinkedQueue<String>()

    /** Seçim değişti: süren iş küçük adımın sonunda bırakılır, yeni duruma göre başlar. */
    fun yenidenBasla(c: Context) = baslat(c)

    fun baslat(c: Context) {
        val app = c.applicationContext
        tekrar.set(true)
        if (!calisiyor.compareAndSet(false, true)) return
        isci.execute {
            try {
                while (tekrar.getAndSet(false)) calistir(app)
            } finally {
                calisiyor.set(false)
                if (tekrar.get()) baslat(app)
            }
        }
    }

    private class Is(val model: ModelKaydi, val kitaplar: List<String>?, val deneme: Boolean)

    private fun calistir(app: Context) {
        try {
            durdu = ayar(app).getBoolean("tarama_durdu", false)
            val modeller = Modeller.oku(app)
            val dizin = AnlamDizini(KutuphaneDeposu.vt(app))
            // Kaldırılan modellerin dizini yer tutmasın (türetilmiş veri; kitaplara dokunmaz).
            dizin.kalanlariSil(modeller.map { it.id })
            while (true) (sifirlanacak.poll() ?: break).let { dizin.sil(it); IlgiSiniri.sifirla(app, it); HatirlamaServisi.modelDegisti(app, it) }
            IlgiSiniri.temizle(app, modeller.map { it.id })
            val d = deneme
            val isler = d?.first.orEmpty().mapNotNull { id -> modeller.firstOrNull { it.id == id }?.let { Is(it, d!!.second, true) } } +
                listOfNotNull(Modeller.model(app, ModelRolu.ANLAM)?.let { Is(it, kapsam(app), false) })
            if (isler.isEmpty()) { yaz(TaramaDurumu.Yok); return }
            for (i in isler) {
                val ilk = dizin.durum(i.model.id, i.kitaplar)
                if (!ilk.hazir) {
                    if (durdu) { yaz(TaramaDurumu.Durduruldu(ilk.hazirSayfa, ilk.toplamSayfa)); return }
                    yaz(TaramaDurumu.Suruyor(i.model.ad, ilk.hazirSayfa, ilk.toplamSayfa, null))
                    tr.mehaz.app.dizin.DizinHizmeti.baslat(app)
                    val pil = PilOlcumu(app)
                    val bitti = tara(app, dizin, i, ilk)
                    pil.yaz(PilOlcumu.Is.TARAMA)
                    if (!bitti) return
                }
                // Tarama bitince ilgisizlik sınırı bir kez ölçülür (3.2.0); ölçülemezse Sor yine çalışır.
                // Eleyici varsa sınır gerekmez.
                if (!durdu && Modeller.model(app, ModelRolu.ELEYICI) == null) runCatching { IlgiSiniri.al(app, i.model, dizin, taze = true) }.onFailure { Log.w(ETIKET, "İlgi sınırı ölçülemedi", it) }
                if (i.deneme && i === isler.last { it.deneme }) ana.post { if (deneme === d) deneme = null }
                if (!i.deneme) dizin.durum(i.model.id, i.kitaplar).let { s -> yaz(TaramaDurumu.Hazir(s.hazirKitap, s.toplamSayfa)) }
            }
            if (isler.all { it.deneme }) yaz(TaramaDurumu.Yok)
        } catch (t: Throwable) {
            Log.e(ETIKET, "Kitaplar taranamadı", t)
            yaz(TaramaDurumu.Hata((t as? tr.mehaz.app.motor.ModelHatasi)?.message ?: "Tarama durdu"))
        }
    }

    /** true: iş bitti; false: seçim değişti ya da durduruldu. */
    private fun tara(app: Context, dizin: AnlamDizini, i: Is, ilk: AnlamDizini.Durum): Boolean {
        val g = Motorlar.gomucu(app, i.model)
        var bas = SystemClock.elapsedRealtime()
        var basSayfa = ilk.hazirSayfa
        var sonYayin = 0L
        var sonBakis = 0L
        var sebep: String? = null
        var sonParca = SystemClock.elapsedRealtime()
        hiz = IsiHizi.TAM
        while (true) {
            val r = dizin.calis(
                g, i.kitaplar,
                devamMi = {
                    val simdi = SystemClock.elapsedRealtime()
                    if (simdi - sonBakis > 5_000) { sonBakis = simdi; sebep = beklemeSebebi(app) }
                    // 38 derecede her parçadan sonra o parça kadar ara verilir (3.3.2, K87).
                    if (hiz == IsiHizi.YAVAS && sebep == null) Thread.sleep(IsiHizi.ara(simdi - sonParca))
                    sonParca = SystemClock.elapsedRealtime()
                    !durdu && !tekrar.get() && sebep == null
                },
                ilerleme = {
                    val simdi = SystemClock.elapsedRealtime()
                    if (simdi - sonYayin > 3_000) {
                        sonYayin = simdi
                        val d = dizin.durum(i.model.id, i.kitaplar)
                        yaz(TaramaDurumu.Suruyor(i.model.ad, d.hazirSayfa, d.toplamSayfa, TaramaKurali.kalanDakika(simdi - bas, d.hazirSayfa - basSayfa, d.toplamSayfa - d.hazirSayfa)))
                    }
                },
            )
            if (r == AnlamDizini.Sonuc.HAZIR) return true
            val d = dizin.durum(i.model.id, i.kitaplar)
            if (durdu) { yaz(TaramaDurumu.Durduruldu(d.hazirSayfa, d.toplamSayfa)); return false }
            if (tekrar.get()) return false
            yaz(TaramaDurumu.Bekliyor(sebep ?: "Kısa bir ara verildi", d.hazirSayfa, d.toplamSayfa))
            while (sebep != null && !durdu && !tekrar.get()) {
                Thread.sleep(5_000)
                val yeni = beklemeSebebi(app)
                if (yeni != null && yeni != sebep) yaz(TaramaDurumu.Bekliyor(yeni, d.hazirSayfa, d.toplamSayfa))
                sebep = yeni
            }
            sonParca = SystemClock.elapsedRealtime()
            bas = SystemClock.elapsedRealtime()
            basSayfa = d.hazirSayfa
        }
    }

    private fun beklemeSebebi(c: Context): String? {
        val pm = c.getSystemService(PowerManager::class.java)
        val bm = c.getSystemService(BatteryManager::class.java)
        return TaramaKurali.beklemeSebebi(
            isi = pm.currentThermalStatus, pil = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), sarjda = bm.isCharging,
            tasarruf = PilTasarrufu.etkin(c), yalnizSarj = yalnizSarj(c), bosYer = c.filesDir.usableSpace,
        ) ?: PilIsisi.oku(c).let { derece ->
            hiz = IsiHizi.sonraki(hiz, derece)
            if (hiz == IsiHizi.BEKLE) IsiHizi.yazi(derece) else null
        }
    }

    private fun yaz(d: TaramaDurumu) { ana.post { durum = d } }

    private const val ETIKET = "AnlamDizini"
}

/** Taramanın saf kuralları (testte denenir). */
internal object TaramaKurali {
    /** Şarjda değilken tarama bu yüzdede durur (3.2.1, K83: 15'ten 30'a). */
    const val EN_AZ_PIL = 30

    fun beklemeSebebi(isi: Int, pil: Int, sarjda: Boolean, tasarruf: Boolean, bosYer: Long, yalnizSarj: Boolean = false): String? = when {
        bosYer < 300L * 1024 * 1024 -> "Telefonda yer az; biraz yer aç"
        isi >= PowerManager.THERMAL_STATUS_SEVERE -> "Telefon ısındı, soğuyunca sürecek"
        !sarjda && yalnizSarj -> "Şarja takınca sürecek"
        !sarjda && pil in 0..EN_AZ_PIL -> "Pil %$EN_AZ_PIL'un altında, şarja takınca sürecek"
        !sarjda && tasarruf -> "Pil tasarrufu açık, şarja takınca sürecek"
        else -> null
    }

    fun kalanDakika(gecenMs: Long, taranan: Int, kalan: Int): Int? =
        if (taranan < 10 || gecenMs < 10_000) null else (gecenMs.toDouble() / taranan * kalan / 60_000).toInt() + 1
}
