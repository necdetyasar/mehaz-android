package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.arama.AramaDizini
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Arama dizininin ekranda gösterilen durumu (ARAMA.md 3: "dizin hazır" yalnız gerçekten hazırken). */
sealed interface DizinDurumu {
    data object Bilinmiyor : DizinDurumu
    data class Hazirlaniyor(val hazirSayfa: Int, val toplamSayfa: Int) : DizinDurumu
    data class Hazir(val toplamSayfa: Int) : DizinDurumu
    data class Hata(val mesaj: String) : DizinDurumu
}

/**
 * Lafız dizinini arka planda tamamlar (Görev 3.1). Uygulama her öne geldiğinde ve kitap eklenince başlatılır;
 * zaten çalışıyorsa bitince bir tur daha döner. Uygulama kapanırsa iş kaldığı yerden sonraki açılışta sürer
 * (ilerleme veritabanında). Ana bağlantıdan yazar; içe aktarma sürerken o kitap bitene dek bekler.
 */
object AramaDizinleyici {
    var durum: DizinDurumu by mutableStateOf(DizinDurumu.Bilinmiyor)
        private set

    private val isci = Executors.newSingleThreadExecutor { r ->
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "arama-dizini")
    }
    private val ana = Handler(Looper.getMainLooper())
    private val calisiyor = AtomicBoolean(false)
    private val tekrar = AtomicBoolean(false)
    /** Bütünlük denetimi uygulama oturumunda bir kez (büyük dizinde birkaç saniye sürer). */
    @Volatile private var denetlendi = false

    fun baslat(context: Context) {
        val app = context.applicationContext
        tekrar.set(true)
        if (!calisiyor.compareAndSet(false, true)) return
        isci.execute {
            try {
                while (tekrar.getAndSet(false)) calistir(app)
            } finally {
                calisiyor.set(false)
                // Bu arada yeni istek geldiyse kaçmasın.
                if (tekrar.get()) baslat(app)
            }
        }
    }

    private fun calistir(app: Context) {
        try {
            val dizin = AramaDizini(KutuphaneDeposu.vt(app))
            yayinla(dizin.durum())
            dizin.calis(butunlukDenetimi = !denetlendi, ilerleme = ::yayinla)
            denetlendi = true
            yayinla(dizin.durum())
        } catch (t: Throwable) {
            Log.e(ETIKET, "Arama dizini hazırlanamadı", t)
            val yerYok = t.message?.contains("full", ignoreCase = true) == true || t.message?.contains("No space", ignoreCase = true) == true
            ana.post {
                durum = DizinDurumu.Hata(
                    if (yerYok) "Telefonda yer kalmadı; arama dizini tamamlanamadı. Kitaplar etkilenmedi."
                    else "Arama dizini şimdi hazırlanamadı; uygulama yeniden açılınca kaldığı yerden sürer. Kitaplar etkilenmedi.",
                )
            }
        }
    }

    private fun yayinla(d: AramaDizini.Durum) {
        val yeni = if (d.hazir) DizinDurumu.Hazir(d.toplamSayfa) else DizinDurumu.Hazirlaniyor(d.hazirSayfa, d.toplamSayfa)
        ana.post { durum = yeni }
    }

    private const val ETIKET = "AramaDizini"
}
