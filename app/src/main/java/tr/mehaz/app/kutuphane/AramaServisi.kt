package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.LafizSorgusu
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lafız aramasını arka planda çalıştırır (Görev 3.2). Kendi veritabanı bağlantısını kullanır; okuyucu ve
 * içe aktarma beklemez. Yeni arama başlayınca eskisinin sonucu bırakılır ([nesil]); sonuçlar ana iş
 * parçacığına gönderilir.
 */
object AramaServisi {
    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())
    private val nesil = AtomicInteger()

    /** Bu kadar eserde bulununca pasajlar da birlikte gelir; daha çoksa eser ekrana gelince yüklenir (K97). */
    private const val ONCEDEN = 40

    /** Özet ve ilk eserlerin ilk pasajları. */
    /** [suzgecsizSayfa]: süzgeçle sonuç çıkmadıysa süzgeçsiz kapsamdaki eşleşen sayfa sayısı (Görev 4.4). */
    data class Ilk(val ozet: LafizArama.Ozet, val bulgular: Map<String, List<LafizArama.Bulgu>>, val suzgecsizSayfa: Int? = null)

    /**
     * Yeni arama başlatır; dönen numara [devam] için kullanılır. [sonuc] yalnız bu arama hâlâ günceldeyse çağrılır.
     * [suzgecsizKapsam]: süzgeç varsa süzgeçsiz kapsam (boş liste = bütün kitaplar); sonuç yoksa orada da sayılır.
     * [sayac]: arama uzun sürerse o ana kadar bulunan.
     */
    fun ara(
        context: Context,
        s: LafizSorgusu,
        kapsam: List<String>?,
        ilk: Int,
        suzgecsizKapsam: List<String>? = null,
        sayac: (sayfa: Int) -> Unit = {},
        sonuc: (Result<Ilk>) -> Unit,
    ): Int {
        val app = context.applicationContext
        val no = nesil.incrementAndGet()
        isci.execute {
            if (no != nesil.get()) return@execute
            val r = runCatching {
                val a = LafizArama(KutuphaneDeposu.arama(app))
                val gecerli = { no == nesil.get() }
                val ozet = a.ozet(s, kapsam, gecerli) { o -> ana.post { if (gecerli()) sayac(o.toplamSayfa) } }
                val bulgular = LinkedHashMap<String, List<LafizArama.Bulgu>>()
                if (ozet.kitaplar.size <= ONCEDEN) for (k in ozet.kitaplar) {
                    if (!gecerli()) break
                    bulgular[k.kitap] = a.bulgular(s, k.kitap, -1, ilk)
                }
                val suzgecsiz = if (suzgecsizKapsam != null && ozet.toplamSayfa == 0) {
                    a.ozet(s, suzgecsizKapsam.ifEmpty { null }, gecerli).toplamSayfa
                } else {
                    null
                }
                Ilk(ozet, bulgular, suzgecsiz)
            }.onFailure { Log.e(ETIKET, "Arama yapılamadı", it) }
            ana.post { if (no == nesil.get()) sonuc(r) }
        }
        return no
    }

    /** [kitap] için [sonraki] sırasından sonraki [adet] pasaj (Devamı). */
    fun devam(context: Context, no: Int, s: LafizSorgusu, kitap: String, sonraki: Int, adet: Int, sonuc: (Result<List<LafizArama.Bulgu>>) -> Unit) {
        val app = context.applicationContext
        isci.execute {
            if (no != nesil.get()) return@execute
            val r = runCatching { LafizArama(KutuphaneDeposu.arama(app)).bulgular(s, kitap, sonraki, adet) }
                .onFailure { Log.e(ETIKET, "Devamı yüklenemedi", it) }
            ana.post { if (no == nesil.get()) sonuc(r) }
        }
    }

    /**
     * Okuyucudaki kitapta arama (1.7.0) aynı iş parçacığında çalışır: arama bağlantısı ([KutuphaneDeposu.arama])
     * hiçbir zaman iki iş parçacığından birden kullanılmaz.
     */
    fun sirada(is_: Runnable) = isci.execute(is_)

    /** Görünen sonuçları geçersiz kılar (ör. arama temizlendi). */
    fun birak() {
        nesil.incrementAndGet()
    }

    private const val ETIKET = "Arama"
}
