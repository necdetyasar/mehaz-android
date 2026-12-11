package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.core.database.kitap.OkuyucuVerisi
import java.io.File

/** Defterim kayıtları: yer imleri ve vurgular (notlar, notu olan vurgulardır). */
sealed interface DefterDurumu {
    data object Yukleniyor : DefterDurumu
    data class Hazir(val yerImleri: List<Defter.Kayit>, val vurgular: List<Defter.Kayit>) : DefterDurumu {
        val notlar: List<Defter.Kayit> get() = vurgular.filter { it.not.isNotBlank() }
    }
    data class Hata(val mesaj: String) : DefterDurumu
}

/**
 * Defterim'in gerçek verisi (`library.db`). Okuma ve silme okuyucunun yazmalarıyla aynı sırada
 * ([KutuphaneDeposu.yazici]) yapılır. Silmeden önce okuyucunun bekleyen kaydı yazılır; "tümünü sil"
 * öncesinde ayrıca bir kopya `files/yedek/defterim-silme-<zaman>.json` dosyasına yazılır.
 */
object Defterim {
    var durum: DefterDurumu by mutableStateOf(DefterDurumu.Yukleniyor)
        private set

    private val ana = Handler(Looper.getMainLooper())

    fun yenile(context: Context) {
        val app = context.applicationContext
        KutuphaneDeposu.yazici.execute {
            // Okuyucunun bekleyen kaydı yazılamasa da (ör. kitap eklenirken) liste okunur.
            runCatching { KutuphaneDeposu.bekleyenDurumuYaz(app) }
                .onFailure { Log.w(ETIKET, "Bekleyen okuyucu kaydı şimdi yazılamadı", it) }
            val yeni = try {
                val d = Defter(KutuphaneDeposu.okuma(app))
                DefterDurumu.Hazir(d.yerImleri(), d.vurgular())
            } catch (t: Throwable) {
                Log.e(ETIKET, "Defterim okunamadı", t)
                DefterDurumu.Hata("Defterim okunamadı. Uygulamayı kapatıp yeniden açmayı deneyin.")
            }
            ana.post { durum = yeni }
        }
    }

    enum class Silme { YER_IMI, VURGU, NOT }

    /** Tek kayıt siler. [sonuc] ana iş parçacığında; başarıda null, hatada sade Türkçe sebep. */
    fun sil(context: Context, tur: Silme, id: String, sonuc: (String?) -> Unit) =
        calistir(context, yedekAl = false, sonuc) { d ->
            when (tur) {
                Silme.YER_IMI -> d.yerImiSil(id)
                Silme.VURGU -> d.vurguSil(id)
                Silme.NOT -> d.notSil(id)
            }
        }

    /** Bir bölümün tamamını siler; önce kopya alınır, alınamazsa hiçbir şey silinmez. */
    fun tumunuSil(context: Context, tur: Silme, sonuc: (String?) -> Unit) =
        calistir(context, yedekAl = true, sonuc) { d ->
            when (tur) {
                Silme.YER_IMI -> d.tumYerImleriniSil()
                Silme.VURGU -> d.tumVurgulariSil()
                Silme.NOT -> d.tumNotlariSil()
            }
        }

    private fun calistir(context: Context, yedekAl: Boolean, sonuc: (String?) -> Unit, islem: (Defter) -> Any) {
        val app = context.applicationContext
        KutuphaneDeposu.yazici.execute {
            val hata = try {
                KutuphaneDeposu.bekleyenDurumuYaz(app)
                val v = KutuphaneDeposu.okuma(app)
                if (yedekAl) yedekYaz(app, OkuyucuVerisi(v).oku())
                islem(Defter(v))
                null
            } catch (t: Throwable) {
                Log.e(ETIKET, "Defterim'de silinemedi", t)
                "Silinemedi; hiçbir kayıt silinmedi. Biraz sonra yeniden deneyin (kitap ekleniyorsa bitmesini bekleyin)."
            }
            ana.post { sonuc(hata) }
            yenile(app)
        }
    }

    private fun yedekYaz(app: Context, json: String) {
        val klasor = File(app.filesDir, "yedek").apply { mkdirs() }
        val hedef = File(klasor, "defterim-silme-${System.currentTimeMillis()}.json")
        val gecici = File(klasor, hedef.name + ".yaziliyor")
        gecici.writeText(json, Charsets.UTF_8)
        if (!gecici.renameTo(hedef)) throw java.io.IOException("yedek yerine taşınamadı")
    }

    private const val ETIKET = "Defterim"
}
