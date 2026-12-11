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

    /**
     * Özet ve her eserin ilk [ilk] pasajı. [suzgecsiz]: sonuç yoksa ve süzgeç seçiliyse, süzgeç olmadan
     * bulunacak sonuç (Görev 4.4: "süzgeç yüzünden sonuç yok" yalnız gerçekten öyleyse söylenir).
     */
    data class Ilk(
        val ozet: LafizArama.Ozet,
        val bulgular: Map<String, List<LafizArama.Bulgu>>,
        val suzgecsiz: LafizArama.Ozet? = null,
    )

    /** Süzgeçsiz kapsam: [kitaplar] null ise bütün kitaplar. */
    data class SuzgecsizKapsam(val kitaplar: List<String>?)

    /**
     * Yeni arama başlatır; dönen numara [devam] için kullanılır. [sonuc] yalnız bu arama hâlâ günceldeyse çağrılır.
     * [suzgecsiz] verildiyse (süzgeç seçili) ve sonuç çıkmazsa aynı sorgu süzgeçsiz kapsamda da sayılır.
     */
    fun ara(
        context: Context,
        s: LafizSorgusu,
        kapsam: List<String>?,
        ilk: Int,
        suzgecsiz: SuzgecsizKapsam? = null,
        sonuc: (Result<Ilk>) -> Unit,
    ): Int {
        val app = context.applicationContext
        val no = nesil.incrementAndGet()
        isci.execute {
            if (no != nesil.get()) return@execute
            val r = runCatching {
                val a = LafizArama(KutuphaneDeposu.arama(app))
                val ozet = a.ozet(s, kapsam)
                val bulgular = LinkedHashMap<String, List<LafizArama.Bulgu>>()
                for (k in ozet.kitaplar) {
                    if (no != nesil.get()) break
                    bulgular[k.kitap] = a.bulgular(s, k.kitap, -1, ilk)
                }
                val genis = if (suzgecsiz != null && ozet.toplamSayfa == 0 && no == nesil.get()) a.ozet(s, suzgecsiz.kitaplar) else null
                Ilk(ozet, bulgular, genis)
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

    /** Görünen sonuçları geçersiz kılar (ör. arama temizlendi). */
    fun birak() {
        nesil.incrementAndGet()
    }

    private const val ETIKET = "Arama"
}
