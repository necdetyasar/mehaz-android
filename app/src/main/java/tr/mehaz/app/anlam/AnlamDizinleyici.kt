package tr.mehaz.app.anlam

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.llm.DilModeli
import tr.mehaz.app.model.ModelDenemesi
import tr.mehaz.app.model.merkez.ModelMerkezi
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Anlam dizininin ekrandaki durumu ("hazır" yalnız gerçekten hazırken; ARAMA.md 3). */
sealed interface AnlamDurumu {
    /** Etkin anlam modeli yok: Lafız çalışır, Hibrit seçilemez. */
    data object ModelYok : AnlamDurumu
    data object Bilinmiyor : AnlamDurumu
    data class Hazirlaniyor(val hazirSayfa: Int, val toplamSayfa: Int) : AnlamDurumu
    /** Durdu, sonra kendiliğinden sürer: [sebep] kullanıcıya yazılır. */
    data class Bekliyor(val sebep: String, val hazirSayfa: Int, val toplamSayfa: Int) : AnlamDurumu
    data class Hazir(val toplamSayfa: Int) : AnlamDurumu
    data class Hata(val mesaj: String) : AnlamDurumu
}

/**
 * Anlam dizinini arka planda kurar (Görev 6.3b). Uygulama öne geldiğinde, kitap eklenince ve anlam modeli
 * etkinleşince başlar; kaldığı yerden sürer (ilerleme veritabanında). Dil modeli yüklüyken, başka bir model işi
 * sürerken, telefon ısınmışken (ciddi ve üstü) ya da pil tasarrufu açıkken bekler ve bir dakika sonra yeniden dener.
 * Kitap metnine dokunmaz; dizin türetilmiş veridir.
 */
object AnlamDizinleyici {
    private const val ETIKET = "MehazAnlamDizini"
    private const val YENIDEN_DENE = 60_000L
    private const val EN_AZ_BOS_YER = 300L * 1024 * 1024

    var durum: AnlamDurumu by mutableStateOf(AnlamDurumu.Bilinmiyor)
        private set

    private val isci = Executors.newSingleThreadExecutor { r ->
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "anlam-dizini")
    }
    private val ana = Handler(Looper.getMainLooper())
    private val calisiyor = AtomicBoolean(false)
    private val tekrar = AtomicBoolean(false)
    @Volatile private var durdur = false
    private var bekleyenVar = false

    fun baslat(context: Context) {
        val app = context.applicationContext
        durdur = false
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

    /** Sürmekte olan partiden sonra durur (ör. anlam modeli siliniyor). Sonraki [baslat] sürdürür. */
    fun durdur() {
        durdur = true
    }

    /** Neden beklenmeli? null: çalışılabilir. */
    private fun beklemeSebebi(app: Context): String? {
        if (DilModeli.yukluDosya != null || ModelMerkezi.mesgul || ModelDenemesi.mesgul) return "dil modeli çalışırken bekler"
        val pm = app.getSystemService(PowerManager::class.java)
        if (pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) return "telefon ısındı, soğuyunca sürer"
        if (pm.isPowerSaveMode) return "pil tasarrufu açıkken bekler"
        return null
    }

    private fun calistir(app: Context) {
        val g = try {
            AnlamMotoru.gomucu(app)
        } catch (t: Throwable) {
            null
        }
        if (g == null) {
            ana.post { durum = AnlamDurumu.ModelYok }
            return
        }
        try {
            val vt = KutuphaneDeposu.vt(app)
            val dizin = AnlamDizini(vt)
            val ilk = dizin.durum(g.modelOzeti, g.boyut)
            yayinla(ilk)
            if (ilk.hazir && dizin.kusak(g.modelOzeti, g.boyut)?.etkin == true) return
            var sebep: String? = beklemeSebebi(app)
            if (sebep != null) {
                bekle(app, sebep, ilk)
                return
            }
            val klasor = vt.dosya?.parentFile ?: app.filesDir
            val sonuc = dizin.calis(
                g,
                iptalMi = {
                    sebep = if (durdur) "durduruldu" else beklemeSebebi(app)
                    sebep != null
                },
                yerVar = { klasor.usableSpace >= EN_AZ_BOS_YER },
                ilerleme = ::yayinla,
            )
            val d = dizin.durum(g.modelOzeti, g.boyut)
            when (sonuc) {
                AnlamDizini.Sonuc.HAZIR -> yayinla(d)
                AnlamDizini.Sonuc.YER_YOK -> ana.post { durum = AnlamDurumu.Bekliyor("telefonda yer az (en az 300 MB gerekir)", d.hazirSayfa, d.toplamSayfa) }
                AnlamDizini.Sonuc.IPTAL -> if (!durdur) bekle(app, sebep ?: "durdu", d) else yayinla(d)
            }
            // Dizin bitince model bellekte boşuna durmasın.
            if (sonuc == AnlamDizini.Sonuc.HAZIR) AnlamMotoru.bosalt()
        } catch (t: Throwable) {
            Log.e(ETIKET, "anlam dizini", t)
            val mesaj = (t as? AnlamModeliHatasi)?.message
                ?: "Anlam dizini şimdi hazırlanamadı; uygulama yeniden açılınca kaldığı yerden sürer. Kitaplar etkilenmedi."
            ana.post { durum = AnlamDurumu.Hata(mesaj) }
            runCatching { AnlamMotoru.bosalt() }
        }
    }

    private fun bekle(app: Context, sebep: String, d: AnlamDizini.Durum) {
        ana.post {
            durum = AnlamDurumu.Bekliyor(sebep, d.hazirSayfa, d.toplamSayfa)
            if (!bekleyenVar) {
                bekleyenVar = true
                ana.postDelayed({
                    bekleyenVar = false
                    if (!durdur) baslat(app)
                }, YENIDEN_DENE)
            }
        }
    }

    private fun yayinla(d: AnlamDizini.Durum) {
        val yeni = if (d.hazir) AnlamDurumu.Hazir(d.toplamSayfa) else AnlamDurumu.Hazirlaniyor(d.hazirSayfa, d.toplamSayfa)
        ana.post { durum = yeni }
    }
}
