package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.SqliteHatasi
import tr.mehaz.app.core.database.kitap.AyniEser
import tr.mehaz.app.core.database.kitap.KitapBilgisi
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.database.kitap.Kitaplik
import java.util.concurrent.Executors

/** Kütüphane rafları için kitap listesi durumu. */
sealed interface KitapListesi {
    data object Yukleniyor : KitapListesi
    /** [kitaplar]: raftakiler (raflar, arama, süzgeç); [arsiv]: arşivdekiler (Görev 4.5), arşive kaldırılma sırasıyla. [ayniEser]: [AyniEser.kumeler]. */
    data class Hazir(val kitaplar: List<KitapKaydi>, val arsiv: List<KitapKaydi> = emptyList(), val ayniEser: Map<String, String> = emptyMap()) : KitapListesi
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
                val (arsiv, raf) = KutuphaneDeposu.kitaplik(app).liste().partition { it.arsivlenme != null }
                KitapListesi.Hazir(raf, arsiv.sortedByDescending { it.arsivlenme }, ayniEserler(raf))
            } catch (t: Throwable) {
                Log.e(ETIKET, "Kitap listesi okunamadı", t)
                // Veritabanı yükseltmesi önce yedek alır; yer yoksa yükseltme yapılmaz, veri olduğu gibi kalır.
                val yerYok = generateSequence(t) { it.cause }.any { it is SqliteHatasi && it.birincilKod == 13 } ||
                    t.message?.contains("No space", ignoreCase = true) == true
                KitapListesi.Hata(
                    if (yerYok) "Yer kalmadı; kütüphane açılamadı. Kitapların ve notların silinmedi."
                    else "Kütüphane okunamadı. Uygulamayı yeniden aç.",
                )
            }
            ana.post { liste = yeni }
        }
    }

    private var eserler: Pair<Any, Map<String, String>>? = null

    /** Adlar değişmedikçe yeniden hesaplanmaz; yalnız [KutuphaneDeposu.yazici] iş parçacığında. */
    private fun ayniEserler(l: List<KitapKaydi>): Map<String, String> {
        val anahtar = l.map { listOf(it.id, it.baslik, it.arapcaBaslik, it.muellif, it.dil, it.ayniEser) }
        eserler?.let { if (it.first == anahtar) return it.second }
        return AyniEser.kumeler(l).also { eserler = anahtar to it }
    }

    /** Raftaki veya arşivdeki kitap. */
    fun kitap(id: String): KitapKaydi? = (liste as? KitapListesi.Hazir)?.let { h -> h.kitaplar.firstOrNull { it.id == id } ?: h.arsiv.firstOrNull { it.id == id } }

    /** Son arşivleme: Kütüphane'de "… arşive kaldırıldı · Geri al" olarak bir kez gösterilir. */
    var arsivBildirimi: Pair<String, String>? by mutableStateOf(null)

    /**
     * Kitabı arşive kaldırır veya rafa geri alır (Görev 4.5). Yalnız arşiv işareti değişir; kitap, sayfaları ve
     * kişisel kayıtlar silinmez. [sonuc] ana iş parçacığında, başarıda null, hatada sade Türkçe sebep ile çağrılır.
     */
    fun arsivle(context: Context, id: String, arsivde: Boolean, sonuc: (String?) -> Unit = {}) {
        val app = context.applicationContext
        val baslik = kitap(id)?.baslik ?: ""
        KutuphaneDeposu.yazici.execute {
            val hata = try {
                if (Kitaplik(KutuphaneDeposu.vt(app)).arsivle(id, arsivde)) null else "Kitap bulunamadı."
            } catch (t: Throwable) {
                Log.e(ETIKET, "Arşiv durumu kaydedilemedi", t)
                "Kaydedilemedi. Telefonda yer kalmamış olabilir."
            }
            ana.post {
                if (hata == null) arsivBildirimi = if (arsivde) id to baslik else null
                sonuc(hata)
            }
            if (hata == null) yenile(app)
        }
    }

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
