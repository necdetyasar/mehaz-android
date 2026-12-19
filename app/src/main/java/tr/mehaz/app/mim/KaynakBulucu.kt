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
        /** 1.24.1 (K67): sözlükten aranan Arapça terimler ("Aranan" satırında görünür). */
        val arapcaTerimler: List<String> = emptyList(),
        /** Sıralamaya giden soru çözümü (yeni yöntemde sözlük satırları ve ipuçlarıyla). */
        val cozum: Tahkik.Cozum? = null,
        /** Kapsamda taranan (arşivde olmayan) kitap sayısı (tahric ve konu taramasında söylenir). */
        val taranan: Int? = null,
        /** Arama izi (Arama ölçümü): hangi adımda kaç aday. Kaydedilmez. */
        val iz: Iz = Iz(),
        /** Yeni yöntemle mi arandı (sıralama da ona göre). */
        val yeni: Boolean = false,
        /** 1.25.0: yeni sıralamanın ayarları (yöntemden). */
        val siralama: Tahkik.SiralamaAyari = Tahkik.SiralamaAyari.VARSAYILAN,
        /** 1.25.0: kanal izi (yalnız ölçümde, [Yontem.ayrinti]); kaydedilmez. */
        val kanal: AramaOlcumu.Iz? = null,
    )

    /**
     * Arama izi (1.24.1, ölçüm): [turkceAday] Türkçe aramadan gelen kanıt, [sozlukAday] sözlüklü Arapça kelime
     * aramasından, [arapcaAnlamAday] Arapça anlam aramasından gelen kanıt; [atilanTerim] kütüphanede hiç geçmediği ya
     * da çok sık geçtiği için atılan sözlük terimleri; [sozlukSatiri] sorudaki sözlük eşleşmeleri ("Türkçe → Arapça").
     */
    data class Iz(
        val turkceAday: Int = 0,
        val sozlukAday: Int = 0,
        val arapcaAnlamAday: Int = 0,
        val atilanTerim: List<String> = emptyList(),
        val sozlukSatiri: List<String> = emptyList(),
    )

    /**
     * Arama yöntemi (1.24.1, K67): [yeni] false 1.24.0 (K65: Arapça eşik ve pencere); true dil başına sıra ve kota,
     * soru türü. [sozluk] verilirse Türkçe terimler Arapçaya çevrilip Arapça kitaplarda aranır (yalnız yeni yöntemde).
     * 1.25.0: [arapcaAday] Arapça aramadan en çok kanıt, [enCokAday] sıralamaya giden en çok aday, [sorguBasina] bir
     * kelime aramasından en çok kanıt, [siralama] yeni sıralamanın ayarları; [ayrinti] ölçümde kanal izi ve ham anlam
     * araması (Sor'da kapalı: ek sorgu yapılmaz).
     */
    data class Yontem(
        val yeni: Boolean = false,
        val sozluk: Sozluk? = null,
        val arapcaAday: Int = ARAPCA_ADAY_YENI,
        val enCokAday: Int = EN_COK_ADAY,
        val sorguBasina: Int = SORGU_BASINA,
        val siralama: Tahkik.SiralamaAyari = Tahkik.SiralamaAyari.VARSAYILAN,
        val ayrinti: Boolean = false,
    ) {
        companion object {
            val ESKI = Yontem()
        }
    }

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
        yontem: Yontem = Yontem.ESKI,
    ): Bulgu {
        val sorguBasina = yontem.sorguBasina
        val app = context.applicationContext
        var cozum = Tahkik.cozumle(soru, yontem.yeni)
        val anahtar = cozum.zorunlu
        if (anahtar.isEmpty()) return Bulgu(emptyList())
        val denemeler = Tahkik.denemeler(anahtar, cozum.tur)
        val eslesmeler = if (yontem.yeni) yontem.sozluk?.eslestir(soru).orEmpty() else emptyList()
        var arapcaTerimler: List<String> = emptyList()
        var iz = Iz(sozlukSatiri = eslesmeler.map { e -> "${e.turkce} → ${e.arapca.take(3).joinToString("، ")}" + (if (e.soru) " (ipucu)" else "") })
        var taranan = 0
        var sonuc: List<Tahkik.Kaynak> = emptyList()
        var eksik = 0
        var anlamVar = false
        var arapcaKitap = 0
        var enYakinArapca: Double? = null
        var ayirt: Set<String> = emptySet()
        var kanal: AramaOlcumu.Iz? = null
        // Ölçüm izi (kitap|sayfa, sırayla): soru kelimesi ve anlamı (bütün kapsam), Arapça kelime ve anlam, tabanın altında kalan Arapça.
        val trKelime = ArrayList<String>()
        val trAnlam = ArrayList<String>()
        val arKelime = ArrayList<String>()
        val arAnlam = ArrayList<String>()
        val esikAlti = ArrayList<String>()
        fun ekle(l: MutableList<String>, k: Kanit) { val a = AramaOlcumu.anahtar(k.kitap, k.sayfaNo); if (a !in l) l += a }
        val ozgunHarita = eslesmeler.flatMap { e -> e.arapca.zip(e.arapcaOzgun) }.toMap()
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
                iz = iz.copy(turkceAday = listeler.sumOf { it.size })
                for (l in listeler) for ((k, _) in l) ekle(if (k.eslesme == EslesmeTuru.ANLAM) trAnlam else trKelime, k)
                taranan = kapsamSayisi(vt, kitaplar)
                // K65: Arapça kitaplar ayrıca aranır. Türkçe soru ile Arapça parça arasındaki benzerlik diller arası
                // olduğu için düşüktür; ortak listede Türkçe parçalar Arapça yeri doldurur. Arapça kendi en iyisine
                // göre ([ARAPCA_PENCERE]) ve taban eşiğiyle ([ARAPCA_TABAN]) seçilir; kanıt kapısı aynıdır (metin,
                // sayfa ve sürüm veritabanından).
                val arapKitaplar = arapcaKitaplar(vt, kitaplar)
                arapcaKitap = arapKitaplar.size
                if (yontem.yeni && arapKitaplar.isNotEmpty() && !iptal()) {
                    val y = arapcaYeni(vt, anahtar, eslesmeler, vektor, kimlik?.first, arapKitaplar, listeler, iptal, yontem.arapcaAday)
                    y.kelimeSira.forEach { a -> if (a !in arKelime) arKelime += a }
                    y.anlamSira.forEach { a -> if (a !in arAnlam) arAnlam += a }
                    y.tabanAlti.forEach { a -> if (a !in esikAlti) esikAlti += a }
                    if (y.liste.isNotEmpty()) listeler.add(minOf(1, listeler.size), y.liste)
                    enYakinArapca = y.enYakin
                    arapcaTerimler = y.terimler
                    cozum = cozum.copy(
                        arapca = y.satirlar,
                        arapIpucu = (cozum.arapIpucu + eslesmeler.filter { it.soru }.flatMap { it.arapca }).distinct(),
                        arapcaOzgun = y.terimler.mapNotNull { ozgunHarita[it] }.distinct(),
                    )
                    iz = iz.copy(sozlukAday = y.sozlukAday, arapcaAnlamAday = y.anlamAday, atilanTerim = y.atilan)
                } else if (vektor != null && kimlik != null && arapKitaplar.isNotEmpty() && !iptal()) {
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
                        for (k in kanitlar.sortedByDescending { it.benzerlik ?: 0.0 }) ekle(if ((k.benzerlik ?: 0.0) >= alt) arAnlam else esikAlti, k)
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
                // Yeni yöntem: aynı sayfa bir kez (bir oy).
                val adaylar = Tahkik.sirayla(
                    listeler,
                    { if (yontem.yeni) "${it.first.kitap}|${it.first.sayfaNo}" else "${it.first.kitap}|${it.first.sayfaNo}|${it.first.alintiBas}" },
                    yontem.enCokAday,
                )
                if (yontem.ayrinti) {
                    // Ham anlam araması (kanıt kapısından önce): beklenen sayfa anlamca hiç yakın mı?
                    val ham = if (vektor != null && kimlik != null && !iptal()) hamAnlam(vt, vektor, kimlik.first, kitaplar) else emptyList()
                    kanal = AramaOlcumu.Iz(
                        linkedMapOf(
                            AramaOlcumu.KANAL_TR_KELIME to trKelime.toList(), AramaOlcumu.KANAL_TR_ANLAM to trAnlam.toList(),
                            AramaOlcumu.KANAL_AR_KELIME to arKelime.toList(), AramaOlcumu.KANAL_AR_ANLAM to arAnlam.toList(),
                        ),
                        adaylar.map { (k, _) -> AramaOlcumu.anahtar(k.kitap, k.sayfaNo) }.distinct(),
                        esikAlti.toList(),
                        ham,
                    )
                }
                val dil = HashMap<String, String?>()
                sonuc = adaylar.mapIndexed { i, (k, t) -> kaynak(vt, k, t, i + 1, eserBilgisi, dil) }
                // Madde 6: "kaç / ne kadar" sorusunda cevabı taşıyan cümle (paragraftan birebir).
                if (yontem.yeni) sonuc = sonuc.map { Tahkik.alintiyiSoruyaGore(it, cozum) }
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
        return Bulgu(
            sonuc, eksik, anlamVar = anlamVar, aranan = anahtar, arapcaKitap = arapcaKitap, enYakinArapca = enYakinArapca, ayirt = ayirt,
            arapcaTerimler = arapcaTerimler, cozum = cozum, taranan = taranan, iz = iz, yeni = yontem.yeni,
            siralama = yontem.siralama, kanal = kanal,
        )
    }

    private class ArapcaSonuc(
        val liste: List<Pair<Kanit, List<String>>>,
        val enYakin: Double?,
        val terimler: List<String>,
        val satirlar: List<List<String>>,
        val sozlukAday: Int,
        val anlamAday: Int,
        val atilan: List<String>,
        /** Ölçüm izi: kelime kanıtları sırayla, anlam kanıtları benzerliğe göre (tabanı geçen), tabanın altında kalanlar. */
        val kelimeSira: List<String> = emptyList(),
        val anlamSira: List<String> = emptyList(),
        val tabanAlti: List<String> = emptyList(),
    )

    /** Ham anlam araması (ölçüm): sorunun vektörüne en yakın [AramaOlcumu.HAM_ADAY] sayfa, kanıt kapısından önce. */
    private fun hamAnlam(vt: tr.mehaz.app.core.database.Veritabani, vektor: FloatArray, ozet: String, kitaplar: Collection<String>?): List<String> =
        runCatching {
            AnlamDizini(vt).ara(vektor, ozet, kitaplar, AramaOlcumu.HAM_ADAY).mapNotNull { e ->
                vt.tek("SELECT no FROM page WHERE id=?", e.sayfaId) { it.int(0) }?.let { AramaOlcumu.anahtar(e.kitap, it) }
            }
        }.getOrDefault(emptyList())

    /**
     * Yeni yöntemde Arapça arama (1.24.1, K67). Sözlük eşleşmesi varsa: her satırın kütüphanede geçen (ama Arapça
     * sayfaların en çok [SIK_ORAN] kadarında geçen) en çok iki karşılığı seçilir; önce satırların ilk terimleri
     * birlikte (soru vektörüyle), sonra her terim tek başına aranır. Sözlük yoksa ya da terim kalmadıysa yalnız soru
     * vektörüyle anlam araması. Anlam adayı sırayla alınır (sabit pencere yok); güvenlik tabanı [ARAPCA_SIRA_TABAN],
     * Türkçe kanıt da Arapça kelime kanıtı da yoksa [ARAPCA_YALNIZ_TABAN]. Kanıt kapısı aynıdır.
     */
    private fun arapcaYeni(
        vt: tr.mehaz.app.core.database.Veritabani,
        anahtar: List<String>,
        eslesmeler: List<Sozluk.Eslesme>,
        vektor: FloatArray?,
        ozet: String?,
        arapKitaplar: List<String>,
        listeler: List<List<Pair<Kanit, List<String>>>>,
        iptal: () -> Boolean,
        enCok: Int = ARAPCA_ADAY_YENI,
    ): ArapcaSonuc {
        val arapSet = arapKitaplar.toHashSet()
        val turkceVar = listeler.any { l -> l.any { (k, _) -> k.kitap !in arapSet } }
        val toplam = vt.tek(
            "SELECT count(*) FROM page p WHERE p.searchable=1 AND p.book_id IN (${arapKitaplar.joinToString(",") { "?" }})",
            *arapKitaplar.toTypedArray(),
        ) { it.int(0) } ?: 0
        val sinir = maxOf(SIK_EN_AZ, (toplam * SIK_ORAN).toInt())
        val atilan = ArrayList<String>()
        val satirlar = ArrayList<List<String>>()
        for (e in eslesmeler.filterNot { it.soru }) {
            if (iptal()) break
            // Sözlük sırasıyla (ilk karşılık ana terimdir); her satırdan en çok iki. Üç harften kısa terim trigram
            // dizininde aranamaz: sayılmaz, "atılan" da yazılmaz.
            val secilen = ArrayList<String>()
            for (t in e.arapca) {
                if (secilen.size >= SATIR_BASINA_TERIM) break
                if (t.replace(" ", "").length < 3) continue
                val n = arapcaSay(vt, t, arapKitaplar, sinir)
                if (n in 1..sinir) secilen += t else atilan += t
            }
            if (secilen.isNotEmpty()) satirlar += secilen
        }
        val sorgular = ArrayList<Pair<LafizSorgusu, Boolean>>()
        if (satirlar.size >= 2) {
            LafizSorgusu.olustur(satirlar.joinToString(" ") { it.first() }, AramaNormu.Kip.TUM_KELIMELER)?.let { sorgular += it to true }
        }
        for (satir in satirlar) for (t in satir) {
            val kip = if (' ' in t) AramaNormu.Kip.TAM_IFADE else AramaNormu.Kip.TUM_KELIMELER
            LafizSorgusu.olustur(t, kip)?.let { sorgular += it to sorgular.isEmpty() }
        }
        if (sorgular.isEmpty()) LafizSorgusu.olustur(anahtar.joinToString(" "), AramaNormu.Kip.TUM_KELIMELER)?.let { sorgular += it to true }
        val liste = ArrayList<Pair<Kanit, List<String>>>()
        val gorulen = listeler.flatten().map { (k, _) -> "${k.kitap}|${k.sayfaNo}" }.toHashSet()
        var sozlukAday = 0
        var anlamAday = 0
        var enYakin: Double? = null
        val kelimeKanit = ArrayList<Pair<Kanit, List<String>>>()
        val anlamKanit = ArrayList<Pair<Kanit, List<String>>>()
        for ((s, vektorlu) in sorgular) {
            if (iptal()) break
            val v = vektor.takeIf { vektorlu }
            val r = NakilArama(vt, anlamEsigi = ARAPCA_SIRA_TABAN).ara(s, v, ozet?.takeIf { v != null }, arapKitaplar)
            r.kanitlar.values.flatten().mapNotNull { it.benzerlik }.maxOrNull()?.let { b -> enYakin = maxOf(enYakin ?: b, b) }
            for (k in Tahkik.sec(r.kitaplar.map { it.kitap }, r.kanitlar, enCok = enCok)) {
                if (Tahkik.yalnizBaslik(k.alinti, k.bolum)) continue
                if (k.eslesme == EslesmeTuru.ANLAM) anlamKanit += k to s.terimler else kelimeKanit += k to s.terimler
            }
        }
        // Kelime kanıtı önce; anlam adayı sırayla (benzerliğe göre), Türkçe ve Arapça kelime kanıtı yoksa yüksek tabanla.
        val anlamTaban = if (!turkceVar && kelimeKanit.isEmpty()) ARAPCA_YALNIZ_TABAN else ARAPCA_SIRA_TABAN
        for ((k, t) in kelimeKanit) if (liste.size < enCok && gorulen.add("${k.kitap}|${k.sayfaNo}")) { liste += k to t; sozlukAday++ }
        val anlamSirali = anlamKanit.sortedByDescending { it.first.benzerlik ?: 0.0 }
        for ((k, t) in anlamSirali) {
            if (liste.size >= enCok) break
            if ((k.benzerlik ?: 0.0) >= anlamTaban && gorulen.add("${k.kitap}|${k.sayfaNo}")) { liste += k to t; anlamAday++ }
        }
        val kelimeSira = kelimeKanit.map { (k, _) -> AramaOlcumu.anahtar(k.kitap, k.sayfaNo) }.distinct()
        val (ustu, alti) = anlamSirali.partition { (k, _) -> (k.benzerlik ?: 0.0) >= anlamTaban }
        if (enYakin == null && vektor != null && ozet != null) {
            enYakin = AnlamDizini(vt).ara(vektor, ozet, arapKitaplar, 1).firstOrNull()?.let { 1.0 - it.uzaklik }
        }
        return ArapcaSonuc(
            liste, enYakin, satirlar.flatten(), satirlar, sozlukAday, anlamAday, atilan,
            kelimeSira, ustu.map { (k, _) -> AramaOlcumu.anahtar(k.kitap, k.sayfaNo) }.distinct(),
            alti.map { (k, _) -> AramaOlcumu.anahtar(k.kitap, k.sayfaNo) }.distinct(),
        )
    }

    /** Arapça terimin Arapça kitaplardaki sayfa sayısı, [sinir]+1'de kesilir (bütün kütüphane sayılmaz). */
    private fun arapcaSay(vt: tr.mehaz.app.core.database.Veritabani, terim: String, kitaplar: List<String>, sinir: Int): Int = runCatching {
        vt.tek(
            "SELECT count(*) FROM (SELECT 1 FROM page_fts f JOIN page p ON p.id=f.rowid WHERE page_fts MATCH ? AND p.searchable=1" +
                " AND p.book_id IN (${kitaplar.joinToString(",") { "?" }}) LIMIT ?)",
            "\"" + terim.replace("\"", "\"\"") + "\"", *kitaplar.toTypedArray(), sinir + 1,
        ) { it.int(0) } ?: 0
    }.getOrDefault(0)

    /** Kapsamdaki (arşivde olmayan) kitap sayısı. */
    private fun kapsamSayisi(vt: tr.mehaz.app.core.database.Veritabani, kitaplar: Collection<String>?): Int =
        vt.tek(
            "SELECT count(*) FROM book WHERE archived_at IS NULL" +
                (if (kitaplar == null) "" else " AND id IN (${kitaplar.joinToString(",") { "?" }})"),
            *(kitaplar?.toTypedArray() ?: emptyArray()),
        ) { it.int(0) } ?: 0

    /**
     * Bulunan adayları istek türüne göre sıralar (Sor ve Arama ölçümü aynı yolu kullanır). Yeni yöntemde ([Bulgu.cozum]
     * sözlük satırları ve ipuçlarıyla) [Tahkik.sirala] yeni sıralamayla çalışır.
     */
    fun sirala(b: Bulgu, tur: IstekTuru, sorgu: String): List<Tahkik.Kaynak> {
        val c = b.cozum ?: Tahkik.cozumle(sorgu)
        val yeni = b.yeni
        return when (tur) {
            IstekTuru.TAHRIC -> b.kaynaklar
            IstekTuru.GORUS -> Tahkik.sirala(b.kaynaklar, c, enCok = GORUS_EN_COK, ayirt = b.ayirt, kitapBasina = 1, dilKotasi = false, yeni = yeni, ayar = b.siralama)
            IstekTuru.TARAMA -> Tahkik.kitapKitap(Tahkik.sirala(b.kaynaklar, c, enCok = TARAMA_EN_COK, ayirt = b.ayirt, kitapBasina = 2, dilKotasi = false, yeni = yeni, ayar = b.siralama))
            IstekTuru.ISTILAH -> Tahkik.sirala(b.kaynaklar, c, ayirt = b.ayirt, oncelik = { IstekTuru.tarifMi(it.baglam ?: it.alinti) }, yeni = yeni, ayar = b.siralama)
            IstekTuru.SORU -> Tahkik.sirala(b.kaynaklar, c, ayirt = b.ayirt, yeni = yeni, ayar = b.siralama)
        }
    }
    /** 6.9: görüş karşılaştırmada ve konu taramasında en çok kart. */
    private const val GORUS_EN_COK = 8
    private const val TARAMA_EN_COK = 10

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
        var taranan = 0
        var hata: Throwable? = null
        val bitti = CountDownLatch(1)
        AramaServisi.sirada {
            try {
                if (iptal()) return@sirada
                val vt = KutuphaneDeposu.arama(app)
                val r = NakilArama(vt).ara(s, null, null, kitaplar)
                eksik = r.lafizEksik.size
                taranan = kapsamSayisi(vt, kitaplar)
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
        return Bulgu(sonuc, eksik, aranan = listOf(s.terimler.joinToString(" ")), taranan = taranan)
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
    /** K67 yeni yöntem: Arapça anlam adayı için güvenlik tabanı (pencere yok; sıra ve kota belirler). */
    const val ARAPCA_SIRA_TABAN = 0.25
    /** K67: Arapça aramadan alınan en çok kanıt (kelime + anlam). */
    const val ARAPCA_ADAY_YENI = 6
    /** K67: sözlük terimi Arapça sayfaların en çok bu oranında geçmeli (ör. "عود" gibi çok sık kelimeler atılır). */
    private const val SIK_ORAN = 0.25
    /** K67: bir sözlük satırından en çok terim. */
    private const val SATIR_BASINA_TERIM = 2
    /** K67: küçük kütüphanede "çok sık" sınırı en az bu kadar sayfa (ana terim atılmasın). */
    private const val SIK_EN_AZ = 20
    /** Ayırt edici kelime: sayfaların en çok bu oranında geçer (küçük kütüphanede en az [SEYREK_EN_AZ] sayfa). */
    private const val SEYREK_ORAN = 0.05
    private const val SEYREK_EN_AZ = 3
    /** Bir sorgudan alınan en çok kanıt (eserler arasında sırayla). */
    const val SORGU_BASINA = 9
    /** Sıralamaya giden en çok aday (K62: sıralama kodda, ucuz). */
    const val EN_COK_ADAY = 18
    /** Çevre en çok bu kadar harf saklanır (modele giderken pasaj sayısına göre yeniden kırpılır). */
    private const val PARAGRAF_EN_COK = 1100
    private const val ETIKET = "KaynakBulucu"
}
