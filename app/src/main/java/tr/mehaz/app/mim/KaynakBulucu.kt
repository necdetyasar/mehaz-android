package tr.mehaz.app.mim

import android.content.Context
import android.util.Log
import tr.mehaz.app.anlam.AnlamMotoru
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.arama.Kanit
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
        val cozum = Tahkik.cozumle(soru)
        val anahtar = cozum.zorunlu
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
                // 6.6a: adaylar birkaç denemeden toplanır (yeterince aday olunca durulur), sonra soruya isabetle
                // sıralanır; ilk bulunanların hepsi değil, en isabetlileri kaynak olur.
                val adaylar = ArrayList<Pair<Kanit, List<String>>>()
                val gorulen = HashSet<String>()
                for (d in Tahkik.denemeler(anahtar)) {
                    if (iptal() || adaylar.size >= ADAY_HEDEFI) break
                    val s = LafizSorgusu.olustur(d.joinToString(" "), AramaNormu.Kip.TUM_KELIMELER) ?: continue
                    val r = nakil.ara(s, vektor, kimlik?.first?.takeIf { vektor != null }, kitaplar)
                    eksik = r.lafizEksik.size
                    for (k in Tahkik.sec(r.kitaplar.map { it.kitap }, r.kanitlar, enCok = ADAY_HEDEFI)) {
                        if (gorulen.add("${k.kitap}|${k.sayfaNo}|${k.alinti}")) adaylar += k to s.terimler
                    }
                }
                val secili = Tahkik.enIsabetliler(adaylar, cozum, { it.first.alinti }, { it.first.bolum })
                sonuc = secili.mapIndexed { i, (k, terimler) ->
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
                        terimler = terimler,
                    )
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
    /** Bu kadar aday toplanınca yeni deneme yapılmaz (isabet sıralaması bunlar arasından). */
    private const val ADAY_HEDEFI = 18
    private const val ETIKET = "KaynakBulucu"
}
