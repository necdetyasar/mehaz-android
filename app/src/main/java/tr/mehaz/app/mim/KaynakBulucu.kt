package tr.mehaz.app.mim

import android.content.Context
import android.util.Log
import tr.mehaz.app.anlam.AnlamMotoru
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.Kanit
import tr.mehaz.app.core.database.arama.KanitBaglami
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.arama.NakilArama
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Sor için kütüphaneden aday pasaj bulur (Görev 6.6b; K59). Nakil'in kanıt kapısını (K50) kullanır: her aday sayfası,
 * kitabı, sürümü ve alıntısı veritabanında denetlenmiştir; kapı gevşetilmez.
 *
 * İki dilde arar: her Türkçe ve Arapça terim ayrı bir Tüm kelimeler sorgusudur (kelimeler kapıda 480 harflik pencerede
 * birlikte geçmeli: yakınlık penceresi). Anlam modeli etkinse ilk Türkçe sorguya sorunun, ilk Arapça sorguya Arapça
 * terimlerin anlam vektörü eklenir. Adaylar sorgular ve eserler arasında sırayla toplanır (6.6a'nın kelime puanlı
 * sıralaması yok; ilgisizleri model eler). Arama bağlantısı yalnız [AramaServisi]'nin iş parçacığında kullanılır.
 */
object KaynakBulucu {
    /** [eksik]: lafız dizini bitmemiş kitap sayısı (sonuç kısmî); [zamanAsimi]: arama vaktinde bitmedi. */
    data class Bulgu(val kaynaklar: List<Tahkik.Kaynak>, val eksik: Int = 0, val zamanAsimi: Boolean = false)

    /** Bir sorgu: normalize terim, dili, anlam vektörü için metin (yoksa null). */
    private data class Sorgu(val metin: String, val vektorMetni: String?)

    /**
     * Engelleyici; çağıranın arka plan iş parçacığında. [kitaplar] null ise tüm kütüphane (arşiv kapıda elenir).
     * Kanıt yoksa boş liste. Dönen kaynakların [Tahkik.Kaynak.no] değeri aday sırasıdır (numaralandırma elemeden sonra).
     * [eserBilgisi]: kitap kimliğinden (eser adı, müellif).
     */
    fun bul(
        context: Context,
        soru: String,
        terimler: SoruCozumu.Terimler,
        kitaplar: Collection<String>?,
        eserBilgisi: (String) -> Pair<String, String?>,
        iptal: () -> Boolean = { false },
    ): Bulgu {
        val app = context.applicationContext
        if (terimler.bos) return Bulgu(emptyList())
        val sorgular = sorguListesi(soru, terimler)
        var sonuc: List<Tahkik.Kaynak> = emptyList()
        var eksik = 0
        var hata: Throwable? = null
        val bitti = CountDownLatch(1)
        AramaServisi.sirada {
            try {
                if (iptal()) return@sirada
                val kimlik = AnlamMotoru.kimlik(app)
                val vt = KutuphaneDeposu.arama(app)
                val nakil = NakilArama(vt)
                // Her sorgunun kanıtları (eserler arasında sırayla); sonra sorgular arasında sırayla birleşir.
                val listeler = ArrayList<List<Pair<Kanit, List<String>>>>()
                // Model terimleri hiçbir şey bulamazsa Türkçe anahtar kelime denemeleri de yapılır (denetim 6.6).
                val yedekSorgular = if (terimler.modelden) sorguListesi(soru, SoruCozumu.yedek(soru)) else emptyList()
                var yedekte = !terimler.modelden
                for (q in sorgular + yedekSorgular) {
                    if (iptal()) break
                    if (!yedekte && q === yedekSorgular.firstOrNull()) {
                        if (listeler.any { it.isNotEmpty() }) break
                        yedekte = true
                    }
                    val s = LafizSorgusu.olustur(q.metin, AramaNormu.Kip.TUM_KELIMELER) ?: continue
                    val vektor = if (kimlik != null && q.vektorMetni != null) {
                        runCatching { AnlamMotoru.kullan(app) { m -> m.sorgu(q.vektorMetni) } }
                            .onFailure { e -> Log.e(ETIKET, "Anlam vektörü yok, yalnız Lafız", e) }
                            .getOrNull()
                    } else {
                        null
                    }
                    val r = nakil.ara(s, vektor, kimlik?.first?.takeIf { vektor != null }, kitaplar)
                    eksik = maxOf(eksik, r.lafizEksik.size)
                    listeler += Tahkik.sec(r.kitaplar.map { it.kitap }, r.kanitlar, enCok = SORGU_BASINA)
                        .filterNot { Tahkik.yalnizBaslik(it.alinti, it.bolum) }
                        .map { it to s.terimler }
                    // Model terimi yoksa (yedek): ilk kanıt bulunan denemede durulur.
                    if (yedekte && listeler.last().isNotEmpty()) break
                }
                val adaylar = Tahkik.sirayla(listeler, { "${it.first.kitap}|${it.first.sayfaNo}" }, EN_COK_ADAY)
                sonuc = adaylar.mapIndexed { i, (k, t) ->
                    val (eser, muellif) = eserBilgisi(k.kitap)
                    val paragraf = runCatching { KanitBaglami.paragraf(vt, k) }.getOrNull()
                    Tahkik.Kaynak(
                        no = i + 1,
                        kitap = k.kitap,
                        sayfaNo = k.sayfaNo,
                        eser = eser,
                        muellif = muellif,
                        bolum = k.bolum,
                        alinti = k.alinti,
                        katman = k.katman.etiket,
                        terimler = t,
                        baglam = paragraf?.let { Tahkik.kirp(it, k.alinti, PARAGRAF_EN_COK) }?.takeIf { it != k.alinti },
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

    /**
     * Sorgular: modelin terimleri varsa önce Türkçe ve Arapça terimler dönüşümlü (ilk Türkçeye sorunun, ilk Arapçaya
     * Arapça terimlerin anlam vektörü); yoksa Türkçe anahtar kelimelerin denemeleri (hepsi, sonra birer eksik; 6.5c).
     */
    private fun sorguListesi(soru: String, t: SoruCozumu.Terimler): List<Sorgu> {
        if (!t.modelden) {
            val anahtar = t.tr.firstOrNull()?.split(' ').orEmpty()
            return Tahkik.denemeler(anahtar).mapIndexed { i, d -> Sorgu(d.joinToString(" "), soru.trim().takeIf { i == 0 }) }
        }
        val tr = t.tr.mapIndexed { i, q -> Sorgu(q, soru.trim().takeIf { i == 0 }) }
        val ar = t.ar.mapIndexed { i, q -> Sorgu(q, t.ar.joinToString(" ").takeIf { i == 0 }) }
        return Tahkik.sirayla(listOf(tr, ar), { it.metin }, Int.MAX_VALUE)
    }

    private const val EN_COK_BEKLEME_SN = 120L
    /** Bir sorgudan alınan en çok kanıt (eserler arasında sırayla). */
    private const val SORGU_BASINA = 6
    /** Elemeye giden en çok aday (eleme isteği bağlama sığsın: 12 × 360 harf). */
    const val EN_COK_ADAY = 12
    /** Paragraf en çok bu kadar harf saklanır (modele giderken pasaj sayısına göre yeniden kırpılır). */
    private const val PARAGRAF_EN_COK = 1100
    private const val ETIKET = "KaynakBulucu"
}
