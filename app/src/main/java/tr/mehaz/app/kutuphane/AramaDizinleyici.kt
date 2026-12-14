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
    data class YerYok(val hazirSayfa: Int, val toplamSayfa: Int) : DizinDurumu
    /** Eksik var ama kullanıcı Kurulum'da "Başlat"a basmadı (1.23.0, K64). */
    data class BaslatBekliyor(val hazirSayfa: Int, val toplamSayfa: Int) : DizinDurumu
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
    private val durumIstendi = AtomicBoolean(false)
    /**
     * Dizinleme bu kadar boş yer kalınca durur: telefon dolarsa not, vurgu ve konum da yazılamaz.
     * Dizin kaynak metnin yaklaşık 2–3 katı yer kaplar; bir parti (200 sayfa) birkaç MB'tır.
     */
    private const val EN_AZ_BOS_YER = 300L * 1024 * 1024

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
                // İş sürerken durum istendiyse (kapı kapalı, yeni kitap): şimdi hesaplansın (denetim 1.23.0).
                else if (durumIstendi.getAndSet(false)) durumYenile(app)
            }
        }
    }

    /** İş yapmadan durumu hesaplar ("Başlat" beklenirken). Çalışan iş varsa ona dokunmaz. */
    fun durumYenile(context: Context) {
        val app = context.applicationContext
        if (calisiyor.get()) {
            durumIstendi.set(true)
            return
        }
        Thread({
            runCatching { AramaDizini(KutuphaneDeposu.vt(app)).durum() }.getOrNull()?.let { d ->
                ana.post {
                    if (calisiyor.get()) return@post
                    durum = if (d.hazir) DizinDurumu.Hazir(d.toplamSayfa) else DizinDurumu.BaslatBekliyor(d.hazirSayfa, d.toplamSayfa)
                }
            }
        }, "arama-durum").start()
    }

    private fun calistir(app: Context) {
        try {
            val vt = KutuphaneDeposu.vt(app)
            val dizin = AramaDizini(vt)
            val ilk = dizin.durum()
            yayinla(ilk)
            // İş varsa arka plan hizmeti açılır: uygulama kapansa da ekran kilitlense de sürer (Görev 6.3 düzeltmesi).
            if (!ilk.hazir) tr.mehaz.app.dizin.DizinHizmeti.baslat(app)
            val klasor = vt.dosya?.parentFile ?: app.filesDir
            val sonuc = dizin.calis(yerVar = { klasor.usableSpace >= EN_AZ_BOS_YER }, ilerleme = ::yayinla)
            val d = dizin.durum()
            if (sonuc == AramaDizini.Sonuc.YER_YOK) {
                ana.post { durum = DizinDurumu.YerYok(d.hazirSayfa, d.toplamSayfa) }
            } else if (!d.hazir && !tr.mehaz.app.dizin.Dizinler.baslatildi(app)) {
                // Kapı bu arada kapandı (yeni kitap): kalan iş "Başlat" bekler, "hazırlanıyor"da takılı kalmaz.
                ana.post { durum = DizinDurumu.BaslatBekliyor(d.hazirSayfa, d.toplamSayfa) }
            } else {
                yayinla(d)
            }
        } catch (t: Throwable) {
            Log.e(ETIKET, "Arama dizini hazırlanamadı", t)
            ana.post {
                if (durum !is DizinDurumu.Hata) Sistem.olay(app, "DIZIN_TAMAMLANAMADI")
                durum = DizinDurumu.Hata("Arama dizini şimdi hazırlanamadı; uygulama yeniden açılınca kaldığı yerden sürer. Kitaplar etkilenmedi.")
            }
        }
    }

    private fun yayinla(d: AramaDizini.Durum) {
        val yeni = if (d.hazir) DizinDurumu.Hazir(d.toplamSayfa) else DizinDurumu.Hazirlaniyor(d.hazirSayfa, d.toplamSayfa)
        ana.post { durum = yeni }
    }

    private const val ETIKET = "AramaDizini"
}
