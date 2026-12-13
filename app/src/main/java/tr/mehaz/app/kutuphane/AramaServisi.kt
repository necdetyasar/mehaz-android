package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import tr.mehaz.app.anlam.AnlamModeliHatasi
import tr.mehaz.app.anlam.AnlamMotoru
import tr.mehaz.app.core.database.arama.HibritArama
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.arama.NakilArama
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

    /** Özet ve her eserin ilk [ilk] pasajı. */
    /** [suzgecsizSayfa]: süzgeçle sonuç çıkmadıysa süzgeçsiz kapsamdaki eşleşen sayfa sayısı (Görev 4.4). */
    data class Ilk(val ozet: LafizArama.Ozet, val bulgular: Map<String, List<LafizArama.Bulgu>>, val suzgecsizSayfa: Int? = null)

    /**
     * Yeni arama başlatır; dönen numara [devam] için kullanılır. [sonuc] yalnız bu arama hâlâ günceldeyse çağrılır.
     * [suzgecsizKapsam]: süzgeç varsa süzgeçsiz kapsam (boş liste = bütün kitaplar); sonuç yoksa orada da sayılır.
     */
    fun ara(
        context: Context,
        s: LafizSorgusu,
        kapsam: List<String>?,
        ilk: Int,
        suzgecsizKapsam: List<String>? = null,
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
                val suzgecsiz = if (suzgecsizKapsam != null && ozet.toplamSayfa == 0) {
                    a.ozet(s, suzgecsizKapsam.ifEmpty { null }).toplamSayfa
                } else {
                    null
                }
                Ilk(ozet, bulgular, suzgecsiz)
            }.onFailure { Log.e(ETIKET, "Arama yapılamadı", it) }
            ana.post { if (no == nesil.get()) sonuc(r) }
        }
        return no
    }

    /**
     * Hibrit arama (Görev 6.3c): sorgu anlam modeliyle vektöre çevrilir (model kısa süre bellekte kalır), lafız ve
     * anlam listeleri RRF ile birleşir. Anlam modeli yoksa [AnlamModeliHatasi] ile biter.
     */
    fun hibrit(context: Context, s: LafizSorgusu, kapsam: List<String>?, sonuc: (Result<HibritArama.Sonuc>) -> Unit): Int {
        val app = context.applicationContext
        val no = nesil.incrementAndGet()
        isci.execute {
            if (no != nesil.get()) return@execute
            val r = runCatching {
                val (ozet, _) = AnlamMotoru.kimlik(app)
                    ?: throw AnlamModeliHatasi("Anlam araması için model gerekli: Müzakere › Ayarlar › Anlam modeli. Şimdilik Lafız ile arayın.")
                val vektor = AnlamMotoru.kullan(app) { it.sorgu(s.ham.trim()) }
                    ?: throw AnlamModeliHatasi("Anlam modeli bulunamadı.")
                HibritArama(KutuphaneDeposu.arama(app)).ara(s, vektor, ozet, kapsam)
            }.onFailure { Log.e(ETIKET, "Hibrit arama yapılamadı", it) }
            ana.post { if (no == nesil.get()) sonuc(r) }
        }
        return no
    }

    /**
     * Nakil (Görev 6.4): anlam modeli etkinse adaylar Hibrit'ten, değilse yalnız Lafız'dan gelir; hepsi kanıt
     * kapısından geçer. Model yalnız sorguyu vektöre çevirir; ekrandaki her metin veritabanındandır.
     */
    fun nakil(context: Context, s: LafizSorgusu, kapsam: List<String>?, sonuc: (Result<NakilArama.Sonuc>) -> Unit): Int {
        val app = context.applicationContext
        val no = nesil.incrementAndGet()
        isci.execute {
            if (no != nesil.get()) return@execute
            val r = runCatching {
                val kimlik = AnlamMotoru.kimlik(app)
                val vektor = kimlik?.let {
                    runCatching { AnlamMotoru.kullan(app) { m -> m.sorgu(s.ham.trim()) } }
                        .onFailure { e -> Log.e(ETIKET, "Nakil: anlam vektörü yok, yalnız Lafız", e) }
                        .getOrNull()
                }
                NakilArama(KutuphaneDeposu.arama(app)).ara(s, vektor, kimlik?.first?.takeIf { vektor != null }, kapsam)
            }.onFailure { Log.e(ETIKET, "Nakil araması yapılamadı", it) }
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
