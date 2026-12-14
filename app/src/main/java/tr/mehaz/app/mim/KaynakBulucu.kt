package tr.mehaz.app.mim

import android.content.Context
import android.util.Log
import tr.mehaz.app.anlam.AnlamMotoru
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.EslesmeTuru
import tr.mehaz.app.core.database.arama.Kanit
import tr.mehaz.app.core.database.arama.KanitBaglami
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.arama.NakilArama
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Sor için kütüphaneden aday pasaj bulur (Görev 6.6b; K59, K63). Nakil'in kanıt kapısını (K50) kullanır: her aday sayfası,
 * kitabı, sürümü ve alıntısı veritabanında denetlenmiştir; kapı gevşetilmez.
 *
 * K63: ana yol anlam aramasıdır. Sorunun anlam vektörü (EmbeddingGemma, çok dilli) bütün Türkçe ve Arapça parçalarla
 * karşılaştırılır; Türkçe anahtar kelime araması yanında yürür (Hibrit, RRF). Sözlük ve modelle terim çıkarma yok:
 * Türkçe soru Arapça pasajı anlamıyla bulur. Kelimeler bulunmazsa birer eksik denemeler yapılır. Arama bağlantısı yalnız
 * [AramaServisi]'nin iş parçacığında kullanılır.
 */
object KaynakBulucu {
    /**
     * [eksik]: lafız dizini bitmemiş kitap sayısı (sonuç kısmî); [zamanAsimi]: arama vaktinde bitmedi.
     * [anlamVar]: anlam vektörüyle arandı (anlam modeli etkin); [aranan]: Türkçe anahtar kelimeler ("Aranan:" satırı).
     */
    data class Bulgu(
        val kaynaklar: List<Tahkik.Kaynak>,
        val eksik: Int = 0,
        val zamanAsimi: Boolean = false,
        val anlamVar: Boolean = false,
        val aranan: List<String> = emptyList(),
    )

    /**
     * Engelleyici; çağıranın arka plan iş parçacığında. [kitaplar] null ise tüm kütüphane (arşiv kapıda elenir).
     * Kanıt yoksa boş liste. Dönen kaynakların [Tahkik.Kaynak.no] değeri aday sırasıdır (numaralandırma sıralamada, [Tahkik.sirala]).
     * [eserBilgisi]: kitap kimliğinden (eser adı, müellif).
     */
    fun bul(
        context: Context,
        soru: String,
        kitaplar: Collection<String>?,
        eserBilgisi: (String) -> Pair<String, String?>,
        iptal: () -> Boolean = { false },
        sorguBasina: Int = SORGU_BASINA,
    ): Bulgu {
        val app = context.applicationContext
        val anahtar = Tahkik.cozumle(soru).zorunlu
        if (anahtar.isEmpty()) return Bulgu(emptyList())
        val denemeler = Tahkik.denemeler(anahtar)
        var sonuc: List<Tahkik.Kaynak> = emptyList()
        var eksik = 0
        var anlamVar = false
        var hata: Throwable? = null
        val bitti = CountDownLatch(1)
        AramaServisi.sirada {
            try {
                if (iptal()) return@sirada
                val kimlik = AnlamMotoru.kimlik(app)
                val vt = KutuphaneDeposu.arama(app)
                val nakil = NakilArama(vt)
                // Sorunun anlam vektörü bir kez (yalnız ilk denemeye; öbürleri kelime denemesi).
                val vektor = if (kimlik != null) {
                    runCatching { AnlamMotoru.kullan(app) { m -> m.sorgu(soru.trim()) } }
                        .onFailure { e -> Log.e(ETIKET, "Anlam vektörü yok, yalnız Lafız", e) }
                        .getOrNull()
                } else {
                    null
                }
                anlamVar = vektor != null
                val listeler = ArrayList<List<Pair<Kanit, List<String>>>>()
                for ((i, d) in denemeler.withIndex()) {
                    if (iptal()) break
                    val s = LafizSorgusu.olustur(d.joinToString(" "), AramaNormu.Kip.TUM_KELIMELER) ?: continue
                    val v = vektor.takeIf { i == 0 }
                    val r = nakil.ara(s, v, kimlik?.first?.takeIf { v != null }, kitaplar)
                    eksik = maxOf(eksik, r.lafizEksik.size)
                    listeler += Tahkik.sec(r.kitaplar.map { it.kitap }, r.kanitlar, enCok = sorguBasina)
                        .filterNot { Tahkik.yalnizBaslik(it.alinti, it.bolum) }
                        .map { it to s.terimler }
                    // Kelimeli kanıt bulunduysa birer eksik denemelere gerek yok (anlam adayları ilk denemede geldi).
                    if (listeler.last().any { (k, _) -> k.eslesme != EslesmeTuru.ANLAM }) break
                }
                val adaylar = Tahkik.sirayla(listeler, { "${it.first.kitap}|${it.first.sayfaNo}|${it.first.alintiBas}" }, EN_COK_ADAY)
                val dil = HashMap<String, String?>()
                sonuc = adaylar.mapIndexed { i, (k, t) -> kaynak(vt, k, t, i + 1, eserBilgisi, dil) }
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
        return Bulgu(sonuc, eksik, anlamVar = anlamVar, aranan = anahtar)
    }

    /** Kanıttan kaynak kartı: metin, sayfa ve çevre veritabanından (model yok). */
    private fun kaynak(
        vt: tr.mehaz.app.core.database.Veritabani,
        k: Kanit,
        t: List<String>,
        no: Int,
        eserBilgisi: (String) -> Pair<String, String?>,
        dil: HashMap<String, String?>,
    ): Tahkik.Kaynak {
        val (eser, muellif) = eserBilgisi(k.kitap)
        val cevre = runCatching { KanitBaglami.cevre(vt, k) ?: KanitBaglami.paragraf(vt, k) }.getOrNull()
        return Tahkik.Kaynak(
            no = no,
            kitap = k.kitap,
            sayfaNo = k.sayfaNo,
            eser = eser,
            muellif = muellif,
            bolum = k.bolum,
            alinti = k.alinti,
            katman = k.katman.etiket,
            terimler = t,
            baglam = cevre?.let { Tahkik.kirp(it, k.alinti, PARAGRAF_EN_COK) }?.takeIf { it != k.alinti },
            benzerlik = k.benzerlik,
            kitapDili = dil.getOrPut(k.kitap) { runCatching { vt.tek("SELECT lang FROM book WHERE id=?", k.kitap) { it.metin(0) } }.getOrNull() },
        )
    }

    /**
     * Lügat araması (Görev 6.7c): [kelime] yalnız [lugatlar] (ilim dalı Sözlük) kitaplarında, kelimeyle (anlam yok);
     * kanıt kapısından geçen en çok [EN_COK_MADDE] madde. Kelimenin başındaki و/ب/ف/ل ve "ال" atılır (lügat maddesi
     * yalın biçimdedir). Engelleyici; arka plan iş parçacığında.
     */
    fun lugat(context: Context, kelime: String, lugatlar: Collection<String>, eserBilgisi: (String) -> Pair<String, String?>): List<Tahkik.Kaynak> {
        if (lugatlar.isEmpty()) return emptyList()
        val app = context.applicationContext
        val govde = Tahkik.arapGovde(AramaNormu.normallestir(kelime).trim().substringBefore(' '))
        val s = LafizSorgusu.olustur(govde, AramaNormu.Kip.TUM_KELIMELER) ?: return emptyList()
        var sonuc: List<Tahkik.Kaynak> = emptyList()
        var hata: Throwable? = null
        val bitti = CountDownLatch(1)
        AramaServisi.sirada {
            try {
                val vt = KutuphaneDeposu.arama(app)
                val r = NakilArama(vt).ara(s, null, null, lugatlar)
                val dil = HashMap<String, String?>()
                sonuc = Tahkik.sec(r.kitaplar.map { it.kitap }, r.kanitlar, enCok = EN_COK_MADDE)
                    .mapIndexed { i, k -> kaynak(vt, k, s.terimler, i + 1, eserBilgisi, dil).copy(elendi = true) }
            } catch (t: Throwable) {
                hata = t
            } finally {
                bitti.countDown()
            }
        }
        // Vaktinde bitmezse "bulunamadı" denmez (denetim 1.22.0).
        if (!bitti.await(EN_COK_BEKLEME_SN, TimeUnit.SECONDS)) throw java.util.concurrent.TimeoutException("lügat araması")
        hata?.let { throw it }
        return sonuc
    }
    private const val EN_COK_MADDE = 3

    private const val EN_COK_BEKLEME_SN = 120L
    /** Bir sorgudan alınan en çok kanıt (eserler arasında sırayla). */
    private const val SORGU_BASINA = 9
    /** Sıralamaya giden en çok aday (K62: sıralama kodda, ucuz). */
    const val EN_COK_ADAY = 18
    /** Çevre en çok bu kadar harf saklanır (modele giderken pasaj sayısına göre yeniden kırpılır). */
    private const val PARAGRAF_EN_COK = 1100
    private const val ETIKET = "KaynakBulucu"
}
