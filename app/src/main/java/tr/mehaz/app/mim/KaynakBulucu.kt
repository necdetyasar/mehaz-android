package tr.mehaz.app.mim

import android.content.Context
import android.util.Log
import tr.mehaz.app.anlam.AnlamMotoru
import tr.mehaz.app.core.database.anlam.AnlamDizini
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
     * [arapcaKitap]: kapsamdaki Arapça kitap sayısı; [enYakinArapca]: Arapça parçalarda en yakın anlam benzerliği
     * (Arapça anlam dizini yoksa null; K65 eşik ayarı için ekranda). [ayirt]: sorunun kütüphanede seyrek geçen
     * (ayırt edici) anahtarları; sıralamada konu kapısı ([Tahkik.sirala]).
     */
    data class Bulgu(
        val kaynaklar: List<Tahkik.Kaynak>,
        val eksik: Int = 0,
        val zamanAsimi: Boolean = false,
        val anlamVar: Boolean = false,
        val aranan: List<String> = emptyList(),
        val arapcaKitap: Int = 0,
        val enYakinArapca: Double? = null,
        val ayirt: Set<String> = emptySet(),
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
        var arapcaKitap = 0
        var enYakinArapca: Double? = null
        var ayirt: Set<String> = emptySet()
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
                // K65: Arapça kitaplar ayrıca aranır. Türkçe soru ile Arapça parça arasındaki benzerlik diller arası
                // olduğu için düşüktür; ortak listede Türkçe parçalar Arapça yeri doldurur. Arapça kendi en iyisine
                // göre ([ARAPCA_PENCERE]) ve taban eşiğiyle ([ARAPCA_TABAN]) seçilir; kanıt kapısı aynıdır (metin,
                // sayfa ve sürüm veritabanından).
                val arapKitaplar = arapcaKitaplar(vt, kitaplar)
                arapcaKitap = arapKitaplar.size
                if (vektor != null && kimlik != null && arapKitaplar.isNotEmpty() && !iptal()) {
                    // Türkçe hiç kanıt yoksa Arapça tek başına daha yüksek tabanla gelir (kütüphanede olmayan konu
                    // için uzak Arapça pasajlar "bulundu" sayılmasın).
                    val arapSet = arapKitaplar.toHashSet()
                    val turkceVar = listeler.any { l -> l.any { (k, _) -> k.kitap !in arapSet } }
                    val taban = if (turkceVar) ARAPCA_TABAN else ARAPCA_YALNIZ_TABAN
                    val s0 = LafizSorgusu.olustur(anahtar.joinToString(" "), AramaNormu.Kip.TUM_KELIMELER)
                    // Tek tarama: taban eşiğiyle kanıtlar; pencere (en iyiden en çok [ARAPCA_PENCERE] düşük) kodda.
                    val r = s0?.let { NakilArama(vt, anlamEsigi = taban).ara(it, vektor, kimlik.first, arapKitaplar) }
                    val kanitlar = r?.kanitlar?.values?.flatten().orEmpty()
                    val enIyi = kanitlar.mapNotNull { it.benzerlik }.maxOrNull()
                    // Eşiği geçen yoksa en yakın değer yalnız ekrandaki not için ayrıca okunur.
                    enYakinArapca = enIyi ?: AnlamDizini(vt).ara(vektor, kimlik.first, arapKitaplar, 1).firstOrNull()?.let { 1.0 - it.uzaklik }
                    if (r != null && s0 != null && enIyi != null) {
                        val alt = enIyi - ARAPCA_PENCERE
                        val gorulen = listeler.flatten().map { (k, _) -> "${k.kitap}|${k.sayfaNo}" }.toHashSet()
                        val suzulmus = r.kanitlar.mapValues { (_, l) -> l.filter { (it.benzerlik ?: 0.0) >= alt } }
                        val ar = Tahkik.sec(r.kitaplar.map { it.kitap }, suzulmus, enCok = ARAPCA_ADAY)
                            .filterNot { Tahkik.yalnizBaslik(it.alinti, it.bolum) }
                            // Ana listede aynı sayfa varsa ikinci kart olmaz (denetim 1.23.1).
                            .filter { gorulen.add("${it.kitap}|${it.sayfaNo}") }
                            .map { it to s0.terimler }
                        // İkinci sıraya: sirayla() her listenin ilkini önce alır, Arapça aday kesilmez.
                        if (ar.isNotEmpty()) listeler.add(minOf(1, listeler.size), ar)
                    }
                }
                if (!iptal()) ayirt = ayirtEdiciler(vt, anahtar, kitaplar)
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
        return Bulgu(sonuc, eksik, anlamVar = anlamVar, aranan = anahtar, arapcaKitap = arapcaKitap, enYakinArapca = enYakinArapca, ayirt = ayirt)
    }

    /**
     * Tahric (6.9, K66): [ifade] kapsamdaki kitaplarda **tam ifade** olarak (harekesiz, normalize) aranır; anlam yok.
     * Yalnız bulunan yerler, kanıt kapısından geçmiş, eser başına en çok [NakilArama.ESER_BASINA], toplam en çok
     * [TAHRIC_EN_COK]; kitap kitap sırayla. Engelleyici; arka plan iş parçacığında.
     */
    fun tahric(
        context: Context,
        ifade: String,
        kitaplar: Collection<String>?,
        eserBilgisi: (String) -> Pair<String, String?>,
        iptal: () -> Boolean = { false },
    ): Bulgu {
        val app = context.applicationContext
        val s = LafizSorgusu.olustur(ifade, AramaNormu.Kip.TAM_IFADE) ?: return Bulgu(emptyList())
        var sonuc: List<Tahkik.Kaynak> = emptyList()
        var eksik = 0
        var hata: Throwable? = null
        val bitti = CountDownLatch(1)
        AramaServisi.sirada {
            try {
                if (iptal()) return@sirada
                val vt = KutuphaneDeposu.arama(app)
                val r = NakilArama(vt).ara(s, null, null, kitaplar)
                eksik = r.lafizEksik.size
                val dil = HashMap<String, String?>()
                // Kitap kitap: her eserin bulunan yerleri sayfa sırasıyla, eserler arama sırasıyla.
                val kanitlar = r.kitaplar.map { it.kitap }.flatMap { id -> r.kanitlar[id].orEmpty().sortedBy { it.sayfaNo } }
                    .filterNot { Tahkik.yalnizBaslik(it.alinti, it.bolum) }
                    .take(TAHRIC_EN_COK)
                sonuc = kanitlar.mapIndexed { i, k -> kaynak(vt, k, s.terimler, i + 1, eserBilgisi, dil) }
            } catch (t: Throwable) {
                hata = t
            } finally {
                bitti.countDown()
            }
        }
        val son = System.nanoTime() + TimeUnit.SECONDS.toNanos(EN_COK_BEKLEME_SN)
        while (!bitti.await(250, TimeUnit.MILLISECONDS)) {
            if (iptal()) return Bulgu(emptyList())
            if (System.nanoTime() > son) return Bulgu(emptyList(), zamanAsimi = true)
        }
        hata?.let { throw it }
        return Bulgu(sonuc, eksik, aranan = listOf(s.terimler.joinToString(" ")))
    }
    /** Tahricte en çok kart. */
    const val TAHRIC_EN_COK = 24

    /** Kapsamdaki (arşivde olmayan) Arapça kitaplar. */
    private fun arapcaKitaplar(vt: tr.mehaz.app.core.database.Veritabani, kitaplar: Collection<String>?): List<String> =
        vt.sorgu(
            "SELECT id FROM book WHERE lang='ar' AND archived_at IS NULL" +
                (if (kitaplar == null) "" else " AND id IN (${kitaplar.joinToString(",") { "?" }})"),
            *(kitaplar?.toTypedArray() ?: emptyArray()),
        ) { it.metin(0) ?: "" }.filter { it.isNotEmpty() }

    /**
     * Ayırt edici anahtarlar (K65): kapsamdaki aranabilir sayfaların en çok [SEYREK_ORAN] kadarında geçen (ama en az
     * birinde geçen) kelimeler, ör. "misvak", "kulleteyn". Sık kelimeler ("hüküm", "vakit") ayırt etmez. Yalnız
     * Türkçe anahtarlar; sayım kelime dizininden.
     */
    private fun ayirtEdiciler(vt: tr.mehaz.app.core.database.Veritabani, anahtar: List<String>, kitaplar: Collection<String>?): Set<String> {
        if (anahtar.size < 2) return emptySet()
        val (kapsam, kapsamDeger) = if (kitaplar == null) "" to emptyList<Any>()
            else " AND p.book_id IN (${kitaplar.joinToString(",") { "?" }})" to kitaplar.toList()
        // Yalnız Türkçe kitaplar sayılır: Türkçe kelime Arapça sayfada geçmez, oran şişmesin (denetim 1.23.1).
        val arsiv = " AND p.book_id IN (SELECT id FROM book WHERE archived_at IS NULL AND lang='tr')"
        val toplam = vt.tek("SELECT count(*) FROM page p WHERE p.searchable=1$arsiv$kapsam", *kapsamDeger.toTypedArray()) { it.int(0) } ?: 0
        if (toplam == 0) return emptySet()
        val sinir = maxOf(SEYREK_EN_AZ, (toplam * SEYREK_ORAN).toInt())
        return anahtar.filter { it.length >= 4 }.distinct().filter { t ->
            // Sayım sınırda kesilir (sınırın bir fazlası yeter; bütün kütüphane sayılmaz).
            val n = runCatching {
                vt.tek(
                    "SELECT count(*) FROM (SELECT 1 FROM page_fts f JOIN page p ON p.id=f.rowid WHERE page_fts MATCH ?$arsiv$kapsam LIMIT ?)",
                    "\"" + t.replace("\"", "\"\"") + "\"", *kapsamDeger.toTypedArray(), sinir + 1,
                ) { it.int(0) } ?: 0
            }.getOrDefault(0)
            n in 1..sinir
        }.toSet()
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
    /** K65: Arapça parça için en az benzerlik (diller arası; telefonda "en yakın Arapça" sayılarıyla ayarlanır). */
    const val ARAPCA_TABAN = 0.30
    /** K65: Türkçe kanıt yokken Arapça parça için en az benzerlik. */
    const val ARAPCA_YALNIZ_TABAN = 0.40
    /** K65: Arapça parça, Arapçadaki en iyi sonuçtan en çok bu kadar düşük olabilir. */
    const val ARAPCA_PENCERE = 0.08
    /** K65: Arapça aramadan alınan en çok kanıt. */
    private const val ARAPCA_ADAY = 4
    /** Ayırt edici kelime: sayfaların en çok bu oranında geçer (küçük kütüphanede en az [SEYREK_EN_AZ] sayfa). */
    private const val SEYREK_ORAN = 0.05
    private const val SEYREK_EN_AZ = 3
    /** Bir sorgudan alınan en çok kanıt (eserler arasında sırayla). */
    private const val SORGU_BASINA = 9
    /** Sıralamaya giden en çok aday (K62: sıralama kodda, ucuz). */
    const val EN_COK_ADAY = 18
    /** Çevre en çok bu kadar harf saklanır (modele giderken pasaj sayısına göre yeniden kırpılır). */
    private const val PARAGRAF_EN_COK = 1100
    private const val ETIKET = "KaynakBulucu"
}
