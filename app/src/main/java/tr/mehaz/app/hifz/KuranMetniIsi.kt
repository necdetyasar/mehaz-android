package tr.mehaz.app.hifz

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.domain.hifz.HifzSemasi
import tr.mehaz.app.domain.hifz.KuranMetni
import tr.mehaz.app.domain.hifz.TanzilHatasi
import tr.mehaz.app.domain.hifz.TanzilOkuyucu
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors

/** Yönetim › Kur'an metni kartının durumu. */
sealed interface KuranMetniDurumu {
    data object Bos : KuranMetniDurumu
    data object Yukleniyor : KuranMetniDurumu
    data class Bitti(val yazi: String) : KuranMetniDurumu
    data class Hata(val mesaj: String) : KuranMetniDurumu
}

/**
 * `hifz.db` bağlantısı ve Tanzil Kur'an metni yükleme işi (Görev 5.1). Veritabanı ilk kullanımda
 * `files/hifz.db` olarak açılır; şema yükseltmesinden önce yedek `files/yedek/` altına yazılır.
 * İşler tek iş parçacığında yürür; durum Compose'a ana iş parçacığından yazılır.
 */
object KuranMetniIsi {
    var durum: KuranMetniDurumu by mutableStateOf(KuranMetniDurumu.Bos)
        private set

    /** Yüklü metnin bilgisi; null: yüklü değil. [okundu] false iken henüz bakılmadı. */
    var baski: KuranMetni.Baski? by mutableStateOf(null)
        private set
    var okundu: Boolean by mutableStateOf(false)
        private set

    @Volatile private var acik: Veritabani? = null
    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())

    /** Ana iş parçacığında çağrılmamalıdır. */
    @Synchronized
    fun vt(context: Context): Veritabani {
        acik?.let { return it }
        val app = context.applicationContext
        val vt = HifzSemasi.ac(File(app.filesDir, HifzSemasi.DOSYA_ADI), File(app.filesDir, "yedek").apply { mkdirs() })
        acik = vt
        return vt
    }

    fun metin(context: Context): KuranMetni = KuranMetni(vt(context))

    /** Yüklü metin bilgisini okur (kart ve Hakkında için). */
    fun yenile(context: Context) {
        val app = context.applicationContext
        isci.execute {
            val b = runCatching { metin(app).etkin() }
                .onFailure { Log.e(ETIKET, "Kur'an metni bilgisi okunamadı", it) }
                .getOrNull()
            ana.post { baski = b; okundu = true }
        }
    }

    fun yukle(context: Context, uri: Uri) {
        if (durum == KuranMetniDurumu.Yukleniyor) return
        val app = context.applicationContext
        durum = KuranMetniDurumu.Yukleniyor
        isci.execute {
            val sonuc: KuranMetniDurumu = try {
                val baytlar = oku(app, uri)
                val paket = TanzilOkuyucu.oku(baytlar)
                when (val s = metin(app).iceAktar(paket, System.currentTimeMillis())) {
                    is KuranMetni.Sonuc.ZatenVar -> KuranMetniDurumu.Bitti("Bu metin zaten yüklü; değişiklik yok.")
                    is KuranMetni.Sonuc.Eklendi -> KuranMetniDurumu.Bitti(
                        (if (s.oncekiVardi) "Önceki metnin yerine geçti · " else "") + "6.236 ayet yüklendi; sayı ve biçim denetlendi.",
                    )
                }
            } catch (e: TanzilHatasi) {
                KuranMetniDurumu.Hata(e.message ?: "Dosya Tanzil metni değil.")
            } catch (e: Throwable) {
                Log.e(ETIKET, "Kur'an metni yüklenemedi", e)
                KuranMetniDurumu.Hata("Yüklenemedi; önceki durum değişmedi. (${e.javaClass.simpleName})")
            }
            val b = runCatching { metin(app).etkin() }.getOrNull()
            ana.post {
                durum = sonuc
                baski = b
                okundu = true
            }
        }
    }

    /** Ekrandan çıkınca başarı yazısı kaybolur, hata kalır (Yönetim düzeni, K36). */
    fun basariyiKaldir() {
        if (durum is KuranMetniDurumu.Bitti) durum = KuranMetniDurumu.Bos
    }

    private fun oku(app: Context, uri: Uri): ByteArray {
        val giris = app.contentResolver.openInputStream(uri) ?: throw TanzilHatasi("Dosya açılamadı.")
        return giris.use { g ->
            val cikti = ByteArrayOutputStream()
            val tampon = ByteArray(64 * 1024)
            while (true) {
                val n = g.read(tampon)
                if (n < 0) break
                cikti.write(tampon, 0, n)
                if (cikti.size() > TanzilOkuyucu.EN_BUYUK_BAYT) throw TanzilHatasi("Dosya çok büyük; Tanzil Kur'an metni değil.")
            }
            cikti.toByteArray()
        }
    }

    private const val ETIKET = "KuranMetniIsi"
}
