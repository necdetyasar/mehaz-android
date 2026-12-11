package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.SqliteHatasi
import tr.mehaz.app.core.database.kitap.KitapBilgisi
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.database.kitap.Kitaplik
import java.util.concurrent.Executors

/** Kütüphane rafları için kitap listesi durumu. */
sealed interface KitapListesi {
    data object Yukleniyor : KitapListesi
    data class Hazir(val kitaplar: List<KitapKaydi>) : KitapListesi
    data class Hata(val mesaj: String) : KitapListesi
}

/**
 * `library.db`'deki kitaplar (Görev 2.3). Liste arka planda okunur, Compose'a ana iş parçacığından
 * yazılır. Kütüphane açılınca, okuyucudan dönünce ve içe aktarma bitince yenilenir.
 */
object Kitaplar {
    var liste: KitapListesi by mutableStateOf(KitapListesi.Yukleniyor)
        private set

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())

    /**
     * Okuyucunun son konum yazmasıyla aynı iş parçacığında ([KutuphaneDeposu.yazici]) okunur; böylece
     * okuyucudan dönünce liste son kaydedilen sayfayı gösterir.
     */
    fun yenile(context: Context) {
        val app = context.applicationContext
        KutuphaneDeposu.yazici.execute {
            val yeni = try {
                KitapListesi.Hazir(KutuphaneDeposu.kitaplik(app).liste())
            } catch (t: Throwable) {
                Log.e(ETIKET, "Kitap listesi okunamadı", t)
                // Veritabanı yükseltmesi önce yedek alır; yer yoksa yükseltme yapılmaz, veri olduğu gibi kalır.
                val yerYok = generateSequence(t) { it.cause }.any { it is SqliteHatasi && it.birincilKod == 13 } ||
                    t.message?.contains("No space", ignoreCase = true) == true
                KitapListesi.Hata(
                    if (yerYok) "Telefonda yer kalmadı; kütüphane açılamadı. Biraz yer açıp uygulamayı yeniden açın. Kitapların ve notların silinmedi."
                    else "Kütüphane okunamadı. Uygulamayı kapatıp yeniden açmayı deneyin.",
                )
            }
            ana.post { liste = yeni }
        }
    }

    fun kitap(id: String): KitapKaydi? = (liste as? KitapListesi.Hazir)?.kitaplar?.firstOrNull { it.id == id }

    /**
     * Kitap bilgisini kaydeder; [sonuc] ana iş parçacığında, başarıda null, hatada sade Türkçe sebep ile çağrılır.
     * Yazma ana bağlantıdandır; içe aktarma sürüyorsa o kitap bitene dek bekler.
     */
    fun bilgiKaydet(context: Context, id: String, bilgi: KitapBilgisi, sonuc: (String?) -> Unit) {
        val app = context.applicationContext
        bilgi.hata()?.let { hata -> sonuc(hata); return }
        isci.execute {
            val hata = try {
                val k = Kitaplik(KutuphaneDeposu.vt(app))
                if (k.bilgiGuncelle(id, bilgi)) null else "Kitap bulunamadı."
            } catch (e: IllegalArgumentException) {
                e.message ?: "Bilgi geçersiz."
            } catch (t: Throwable) {
                Log.e(ETIKET, "Kitap bilgisi kaydedilemedi", t)
                "Kaydedilemedi. Telefonda yer kalmamış olabilir."
            }
            ana.post { sonuc(hata) }
            if (hata == null) yenile(app)
        }
    }

    private const val ETIKET = "Kitaplar"
}
