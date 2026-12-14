package tr.mehaz.app.mim

import android.content.Context
import android.util.Log
import tr.mehaz.app.anlam.AnlamMotoru
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.arama.NakilArama
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Tahkik ve Mütalaa için kütüphaneden kanıt bulur (Görev 6.5c). Nakil'in kanıt kapısını (K50) kullanır: her kaynak
 * sayfası, kitabı, sürümü ve alıntısı veritabanında denetlenmiştir. Anlam modeli etkinse aday listesine anlam
 * eşleşmeleri de girer (Nakil gibi). Arama bağlantısı yalnız [AramaServisi]'nin iş parçacığında kullanılır.
 */
object KaynakBulucu {
    /** [eksik]: lafız dizini bitmemiş kitap sayısı (sonuç kısmî); [zamanAsimi]: arama vaktinde bitmedi. */
    data class Bulgu(val kaynaklar: List<Tahkik.Kaynak>, val eksik: Int = 0, val zamanAsimi: Boolean = false)

    /**
     * Engelleyici; çağıranın arka plan iş parçacığında. [kitaplar] null ise tüm kütüphane (arşiv kapıda elenir).
     * Kanıt yoksa boş liste. [eserBilgisi]: kitap kimliğinden (eser adı, müellif).
     */
    fun bul(
        context: Context,
        soru: String,
        kitaplar: Collection<String>?,
        eserBilgisi: (String) -> Pair<String, String?>,
        iptal: () -> Boolean = { false },
    ): Bulgu {
        val app = context.applicationContext
        val anahtar = Tahkik.anahtarlar(soru)
        if (anahtar.isEmpty()) return Bulgu(emptyList())
        var sonuc: List<Tahkik.Kaynak> = emptyList()
        var eksik = 0
        var hata: Throwable? = null
        val bitti = CountDownLatch(1)
        AramaServisi.sirada {
            try {
                if (iptal()) return@sirada
                val kimlik = AnlamMotoru.kimlik(app)
                // Anlam vektörü sorunun kendisinden (anahtar kelimeler değil); yoksa yalnız Lafız.
                val vektor = kimlik?.let {
                    runCatching { AnlamMotoru.kullan(app) { m -> m.sorgu(soru.trim()) } }
                        .onFailure { e -> Log.e(ETIKET, "Anlam vektörü yok, yalnız Lafız", e) }
                        .getOrNull()
                }
                val nakil = NakilArama(KutuphaneDeposu.arama(app))
                for (d in Tahkik.denemeler(anahtar)) {
                    if (iptal()) break
                    val s = LafizSorgusu.olustur(d.joinToString(" "), AramaNormu.Kip.TUM_KELIMELER) ?: continue
                    val r = nakil.ara(s, vektor, kimlik?.first?.takeIf { vektor != null }, kitaplar)
                    eksik = r.lafizEksik.size
                    val secili = Tahkik.sec(r.kitaplar.map { it.kitap }, r.kanitlar)
                    if (secili.isEmpty()) continue
                    sonuc = secili.mapIndexed { i, k ->
                        val (eser, muellif) = eserBilgisi(k.kitap)
                        Tahkik.Kaynak(
                            no = i + 1,
                            kitap = k.kitap,
                            sayfaNo = k.sayfaNo,
                            eser = eser,
                            muellif = muellif,
                            bolum = k.bolum,
                            alinti = k.alinti,
                            katman = k.katman.etiket,
                            terimler = s.terimler,
                        )
                    }
                    break
                }
            } catch (t: Throwable) {
                hata = t
            } finally {
                bitti.countDown()
            }
        }
        // Kısa aralıklarla beklenir: Durdur'a basılınca hemen döner (kuyruktaki iş kendi denetiminde durur).
        val son = System.nanoTime() + TimeUnit.SECONDS.toNanos(EN_COK_BEKLEME_SN)
        while (!bitti.await(250, TimeUnit.MILLISECONDS)) {
            if (iptal()) return Bulgu(emptyList())
            if (System.nanoTime() > son) return Bulgu(emptyList(), zamanAsimi = true)
        }
        hata?.let { throw it }
        return Bulgu(sonuc, eksik)
    }

    private const val EN_COK_BEKLEME_SN = 120L
    private const val ETIKET = "KaynakBulucu"
}
