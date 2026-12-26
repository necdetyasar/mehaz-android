package tr.mehaz.app.model

import android.content.Context
import tr.mehaz.app.UyariAyari
import android.os.Handler
import android.os.Looper
import android.util.Log
import tr.mehaz.app.SorDuzeni
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.AyniMetin
import tr.mehaz.app.core.database.anlam.Ilgililik
import tr.mehaz.app.core.database.anlam.KelimeEsi
import tr.mehaz.app.core.database.anlam.KelimeKapisi
import tr.mehaz.app.core.database.anlam.Parcalayici
import tr.mehaz.app.core.database.anlam.Vektor
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.motor.DilModeli
import tr.mehaz.app.motor.ModelHatasi
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** Sorunun Arapçasının durumu. Metni model yazar; yalnız aramada kullanılır, kaynak sayılmaz. */
sealed interface Ceviri {
    /** Soru zaten Arapça ya da yalnız arama yapılıyor. */
    data object Gereksiz : Ceviri
    data object ModelYok : Ceviri
    data object Suruyor : Ceviri
    data object Olmadi : Ceviri
    data class Hazir(val metin: String) : Ceviri
}

data class SorSonucu(
    val soru: String,
    val modelId: String,
    /** Gösterim sırasıyla (iki dil birleşik). */
    val yerler: List<AnlamDizini.Yer>,
    val ceviri: Ceviri,
    /** Kapsamdaki taranmış ve toplam kitap. */
    val tarananKitap: Int,
    val toplamKitap: Int,
    val dahaVar: Boolean,
    /** Soruyla ilgisiz görüldüğü için gösterilmeyen yer (3.2.0, K82). */
    val elenen: Int = 0,
    /** Sorunun kelimeleri kitaplarda geçmiyor (3.2.1, K83): sonuç gösterilmez, "bulunamadı" denir. */
    val bulunamadi: Boolean = false,
    /** Kitaplarda geçmeyen kelimeler (soru yine de aranmış olsa da). */
    val eksik: List<String> = emptyList(),
    /** Aynı metnin başka kitaplardaki kopyaları; anahtar gösterilen yerin (kitap, sıra)'sı. */
    val kopyalar: Map<Pair<String, Int>, List<AnlamDizini.Yer>> = emptyMap(),
)

/**
 * Sor (3.1.0, K81): soru Anlam modeliyle vektöre çevrilir, kitapların taranmış parçalarında en yakın yerler bulunur.
 * Eleyici varsa (3.7.0, K94) bu yerler ile kelimeleri ve başlıkları tutan sayfalar adaydır; hepsini soruyla birlikte okur,
 * hiçbiri sınırı geçmiyorsa "bulunamadı" denir. Eleyici yoksa eski uzaklık sınırıyla elenir.
 * Türkçe sonuç hemen gösterilir; Dil modeli varsa soruyu Arapçaya çevirir, kitapların kendi başlıklarından cevabın aranacağı
 * bölümleri seçer (K98) ve sonuç ikisiyle yeniden sıralanır.
 * Cevap yazılmaz. Veritabanı işi [AramaServisi]'nin iş parçacığında, çeviri kendi iş parçacığındadır.
 */
object SorServisi {
    const val ADIM = 10
    const val EN_COK = 100
    /** Kısa yazıda, içinde kelimenin geçtiği yerler bu kadar en yakın yerin arasından seçilir. */
    const val KISA_HAVUZ = 200
    private const val CEVIRI_BELIRTEC = 80
    private const val KONU_BELIRTEC = 90
    private const val BOLUM_BELIRTEC = 20
    private const val BOLUM_HARF = 90

    sealed interface Yanit {
        data class Sonuc(val sonuc: SorSonucu, val yenidenSiralandi: Boolean) : Yanit
        data class Olmadi(val mesaj: String, val ayar: UyariAyari? = null) : Yanit
    }

    private class Is(val no: Int, val soru: String, val kapsam: List<String>?, val diller: Set<String>, val model: ModelKaydi?, val eleyici: ModelKaydi?, val yayinla: (Yanit) -> Unit) {
        @Volatile var vektor: FloatArray? = null
        @Volatile var ceviri: Ceviri = Ceviri.Gereksiz
        /** Dil modelinin seçtiği başlıklar (K98). */
        @Volatile var bolumler: List<AnlamDizini.Baslik> = emptyList()
        /** Sorunun konusunun kitaplardaki adının vektörleri (K98). */
        @Volatile var konular: List<FloatArray> = emptyList()
        @Volatile var gosterildi = false
        @Volatile var adet = ADIM
        /** Kullanıcı "yine de göster" dedi: ilgisizler elenmez. */
        @Volatile var hepsi = false
        /** Eleyici'nin verdiği puanlar: (soru metni, kitap, sayfa, parça) → puan. Yalnız eleyici iş parçacığında. */
        val puanlar = HashMap<List<Any>, Double>()
    }

    private val nesil = AtomicInteger()
    private val ceviriIsci = Executors.newSingleThreadExecutor { Thread(it, "sor-ceviri").apply { isDaemon = true } }
    private val eleyiciIsci = Executors.newSingleThreadExecutor { Thread(it, "sor-eleyici").apply { isDaemon = true } }
    private val ana = Handler(Looper.getMainLooper())
    @Volatile private var simdiki: Is? = null
    @Volatile private var yazan: DilModeli? = null
    private val kesilsin = Any()

    /** Son çeviriler ve konular: aynı soru yeniden sorulunca model beklenmez. Anahtar: model + soru. */
    private val hafiza = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, String>) = size > 100
    }

    fun birak() {
        nesil.incrementAndGet()
        simdiki = null
        synchronized(kesilsin) { yazan?.durdur() }
    }

    /** [yayinla] ana iş parçacığında bir ya da iki kez çağrılır (önce Türkçe, sonra Arapça soruyla birlikte). */
    fun sor(c: Context, soru: String, kapsam: List<String>?, diller: Set<String>, yayinla: (Yanit) -> Unit) {
        val app = c.applicationContext
        val no = nesil.incrementAndGet()
        AramaServisi.sirada {
            if (no != nesil.get()) return@sirada
            try {
                val model = Modeller.model(app, ModelRolu.ANLAM)
                val eleyici = Modeller.model(app, ModelRolu.ELEYICI)
                if (model == null && eleyici == null) {
                    gonder(no, yayinla, Yanit.Olmadi("Anlam modeli pasif.", UyariAyari.MODELLER))
                    return@sirada
                }
                // Eleyici varken taranmamış kitap da kelimeleriyle bulunur.
                val taranan = model?.let { AnlamDizini(KutuphaneDeposu.arama(app)).durum(it.id, kapsam).hazirSayfa } ?: 0
                if (taranan == 0 && eleyici == null) {
                    gonder(
                        no, yayinla,
                        Yanit.Olmadi("Kitaplar daha taranmadı.", UyariAyari.ARAMA),
                    )
                    return@sirada
                }
                val i = Is(no, soru, kapsam, diller, model, eleyici, yayinla)
                if (model != null && taranan > 0) i.vektor = Motorlar.soruVektoru(app, model, soru)
                val dil = Modeller.model(app, ModelRolu.DIL)
                val arapca = Parcalayici.dil(soru) == "ar"
                i.ceviri = when {
                    dil == null -> if (arapca) Ceviri.Gereksiz else Ceviri.ModelYok
                    // Arapça soruda çeviri yok, bölüm seçimi Eleyici'li aramada işe yarar.
                    arapca && (eleyici == null || i.vektor == null) -> Ceviri.Gereksiz
                    else -> Ceviri.Suruyor
                }
                if (no != nesil.get()) return@sirada
                simdiki = i
                araVeGonder(app, i, false)
                if (i.ceviri == Ceviri.Suruyor) ceviriIsci.execute { cevirVeSirala(app, i, dil!!, arapca) }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Sorulamadı", t)
                gonder(no, yayinla, Yanit.Olmadi((t as? ModelHatasi)?.message ?: "Arama yapılamadı.", if (t is ModelHatasi) UyariAyari.MODELLER else null))
            }
        }
    }

    /** Her dilde [ADIM] yer daha; başlatıldıysa true. */
    fun daha(c: Context): Boolean = yenile(c) { it.adet = minOf(it.adet + ADIM, EN_COK) }

    /** İlgisiz görülüp elenen yerleri de göster. */
    fun hepsiniGoster(c: Context): Boolean = yenile(c) { it.hepsi = true }

    private fun yenile(c: Context, degistir: (Is) -> Unit): Boolean {
        val app = c.applicationContext
        val i = simdiki ?: return false
        degistir(i)
        AramaServisi.sirada {
            if (i.no != nesil.get()) return@sirada
            runCatching { araVeGonder(app, i, false) }
                .onFailure { Log.e(ETIKET, "Devamı yüklenemedi", it) }
        }
        return true
    }

    private fun gonder(no: Int, yayinla: (Yanit) -> Unit, y: Yanit) = ana.post { if (no == nesil.get()) yayinla(y) }

    /** Arama iş parçacığında çağrılır. Eleyici'li aramada adaylar burada toplanır, okuma ayrı iş parçacığında sürer. */
    private fun araVeGonder(app: Context, i: Is, siralandi: Boolean) {
        val el = i.eleyici
        if (el == null) { i.gosterildi = true; gonder(i.no, i.yayinla, Yanit.Sonuc(ara(app, i), siralandi)); return }
        val t = topla(app, i)
        val suruyor = i.ceviri == Ceviri.Suruyor
        eleyiciIsci.execute {
            if (i.no != nesil.get()) return@execute
            try {
                // Dil modeli daha çalışırken boş sonuç gösterilmez; "bulunamadı" son sözdür.
                ele(app, i, el, t)?.takeIf { it.yerler.isNotEmpty() || !suruyor }?.let {
                    i.gosterildi = true
                    gonder(i.no, i.yayinla, Yanit.Sonuc(it, siralandi))
                }
            } catch (h: Throwable) {
                Log.e(ETIKET, "Elenemedi", h)
                gonder(i.no, i.yayinla, Yanit.Olmadi((h as? ModelHatasi)?.message ?: "Arama yapılamadı.", if (h is ModelHatasi) UyariAyari.MODELLER else null))
            }
        }
    }

    private fun topla(app: Context, i: Is): SorAramasi.Toplanan =
        SorAramasi(KutuphaneDeposu.arama(app)).topla(
            SorAramasi.Istek(i.soru, (i.ceviri as? Ceviri.Hazir)?.metin, i.model?.id, i.vektor, i.kapsam, i.diller, i.adet, i.hepsi, i.bolumler, i.konular),
        )

    /** Yeni soru gelirse null. Puanlar saklanır: çeviri gelince ya da "Daha fazla"da yalnız okunmamış yer okunur. */
    private fun ele(app: Context, i: Is, el: ModelKaydi, t: SorAramasi.Toplanan): SorSonucu? {
        val e = SorAramasi.ele(t, i.puanlar, el.tarif, { i.no == nesil.get() }) { soru, metinler -> Motorlar.eleme(app, el, soru, metinler) } ?: return null
        return SorSonucu(
            i.soru, i.model?.id ?: el.id, e.yerler, i.ceviri, t.durum?.hazirKitap ?: 0, t.durum?.toplamKitap ?: 0,
            dahaVar = e.dahaVar, elenen = e.elenen, bulunamadi = e.yerler.isEmpty(), eksik = t.eksik, kopyalar = t.kopyalar,
        )
    }

    /** Eleyici'siz arama (3.2.0–3.6.0): uzaklık sınırıyla. */
    private fun ara(app: Context, i: Is): SorSonucu {
        val dizin = AnlamDizini(KutuphaneDeposu.arama(app))
        val model = i.model!!
        val v = i.vektor!!
        val arapca = (i.ceviri as? Ceviri.Hazir)?.metin
        val d = dizin.durum(model.id, i.kapsam)
        // Önce kapı (3.2.1, K83): kelime kitaplarda yoksa "en yakın" yerler hiç aranmaz. Karar kodun, modelin değil.
        val kapi = if (i.hepsi) null else KelimeKapisi(KutuphaneDeposu.arama(app)).bak(i.soru, arapca, i.kapsam)
        if (kapi?.gecti == false) {
            return SorSonucu(i.soru, model.id, emptyList(), i.ceviri, d.hazirKitap, d.toplamKitap, dahaVar = false, bulunamadi = true, eksik = kapi.eksik)
        }
        val kelimeli = kapi?.takeIf { it.kisa }
        val sinir = if (i.hepsi || kelimeli != null) null else IlgiSiniri.al(app, model, dizin)
        val bicim = if (arapca != null) Ilgililik.Bicim.IKISI else if (Parcalayici.dil(i.soru) == "ar") Ilgililik.Bicim.AR else Ilgililik.Bicim.TR
        var elenen = 0
        var dahaVar = false
        val l = listOf("tr", "ar").associateWith { dil ->
            if (dil !in i.diller) return@associateWith emptyList()
            // Aynı eser birkaç kitap olarak yüklüyse kopyalar listeyi doldurmasın diye fazlası istenir, sonra birleştirilir.
            val havuz = if (kelimeli != null) KISA_HAVUZ else i.adet * 3
            val ham = dizin.ara(model.id, v, dil, i.kapsam, havuz)
            val kalan = if (kelimeli != null) {
                // Bir iki kelimelik yazıda gösterilen her yerde kelimenin kendisi geçer ve boyanır.
                ham.mapNotNull { y -> KelimeEsi.yerler(kelimeli.kelimeler, y.metin).takeIf { it.isNotEmpty() }?.let { r -> y.copy(bulgu = y.bulgu.copy(pasaj = y.bulgu.pasaj.copy(vurgular = r))) } }
            } else {
                IlgiSuzgeci.suz(ham, i.soru, arapca, sinir?.al(bicim, dil)).also { elenen += it.elenen }.kalan
            }
            val tek = AyniMetin.birlestir(kalan)
            if (tek.size > i.adet || (kelimeli == null && ham.size == havuz && kalan.any { it in ham.takeLast(ADIM) })) dahaVar = true
            tek.take(i.adet)
        }
        val yerler = SorDuzeni.birlestir(l.getValue("tr").map { it.first }, l.getValue("ar").map { it.first })
        return SorSonucu(
            i.soru, model.id, yerler, i.ceviri, d.hazirKitap, d.toplamKitap, dahaVar = i.adet < EN_COK && dahaVar, elenen = elenen,
            eksik = kapi?.eksik.orEmpty(),
            kopyalar = l.values.flatten().filter { it.second.isNotEmpty() }.associate { (y, k) -> (y.bulgu.kitap to y.bulgu.sira) to k },
        )
    }

    /** Çeviri iş parçacığında: önce Arapça soru, sonra (Eleyici varsa) bölüm seçimi, en son tek yeni sonuç. */
    private fun cevirVeSirala(app: Context, i: Is, dil: ModelKaydi, arapca: Boolean) {
        if (i.no != nesil.get()) return
        val gecerli = { i.no == nesil.get() }
        val metin = if (arapca) null else dene(i, "Soru çevrilemedi") { cevir(app, dil, i.soru, gecerli) }
        val konular = if (i.eleyici == null || i.vektor == null) emptyList() else dene(i, "Konu bulunamadı") { konular(app, dil, i.soru, gecerli) }.orEmpty()
        AramaServisi.sirada {
            if (i.no != nesil.get()) return@sirada
            var basliklar = emptyList<AnlamDizini.Baslik>()
            try {
                val turkce = i.vektor
                if (i.model != null && turkce != null) {
                    val ar = metin?.let { Motorlar.soruVektoru(app, i.model, it) }
                    // İki vektörün toplamı: Türkçe ve Arapça sorunun puanları toplanmış olur.
                    if (ar != null) i.vektor = Vektor.topla(listOf(turkce, ar))
                    if (i.eleyici != null) {
                        i.konular = konular.map { Motorlar.soruVektoru(app, i.model, it) }
                        basliklar = SorAramasi(KutuphaneDeposu.arama(app)).basliklar(i.model.id, listOfNotNull(turkce, ar) + i.konular, i.kapsam)
                    }
                }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Arapça soruyla aranamadı", t)
            }
            ceviriIsci.execute {
                if (basliklar.isNotEmpty()) i.bolumler = dene(i, "Bölüm seçilemedi") { bolumSec(app, dil, i.soru, basliklar) { i.no == nesil.get() } }.orEmpty()
                AramaServisi.sirada {
                    if (i.no != nesil.get()) return@sirada
                    i.ceviri = metin?.let { Ceviri.Hazir(it) } ?: if (arapca) Ceviri.Gereksiz else Ceviri.Olmadi
                    runCatching { araVeGonder(app, i, metin != null || i.bolumler.isNotEmpty()) }.onFailure {
                        Log.e(ETIKET, "Yeniden sıralanamadı", it)
                        if (!i.gosterildi) gonder(i.no, i.yayinla, Yanit.Olmadi("Arama yapılamadı."))
                    }
                }
            }
        }
    }

    /** Dil modeli kapalıysa, hata verirse ya da bu arada yeni soru geldiyse null; arama onsuz sürer. */
    private fun <T> dene(i: Is, hata: String, blok: () -> T?): T? = try {
        if (i.no == nesil.get()) blok() else null
    } catch (t: Throwable) {
        if ((t as? ModelHatasi)?.durduruldu != true) Log.e(ETIKET, hata, t)
        null
    }

    /** Sorunun Arapçası; model işe yarar bir çeviri yazmadıysa null. Uzun sürer, arka planda çağrılır. */
    private fun cevir(app: Context, dil: ModelKaydi, soru: String, gecerli: () -> Boolean): String? =
        hatirla("c|${dil.id}|${dil.tarif.ceviri.hashCode()}|$soru") {
            Istemler.ceviriyiDenetle(yazdir(app, dil, Modeller.ceviriMesajlari(dil.tarif, soru), CEVIRI_BELIRTEC, gecerli))
        }

    /** Sorunun konusunun kitaplardaki adı (Türkçe, Arapça); yalnız başlık adayı bulur. */
    private fun konular(app: Context, dil: ModelKaydi, soru: String, gecerli: () -> Boolean): List<String> = Istemler.konular(
        hatirla("k|${dil.id}|$soru") {
            val ornekler = Istemler.KONU_ORNEKLERI.flatMap { (s, c) -> listOf(DilModeli.Mesaj(DilModeli.Rol.KULLANICI, s), DilModeli.Mesaj(DilModeli.Rol.MODEL, c)) }
            yazdir(app, dil, listOf(DilModeli.Mesaj(DilModeli.Rol.SISTEM, Istemler.KONU)) + ornekler + DilModeli.Mesaj(DilModeli.Rol.KULLANICI, soru), KONU_BELIRTEC, gecerli)
        }.orEmpty(),
    )

    private fun hatirla(anahtar: String, blok: () -> String?): String? =
        synchronized(hafiza) { hafiza[anahtar] } ?: blok()?.also { synchronized(hafiza) { hafiza[anahtar] = it } }

    private fun bolumSec(app: Context, dil: ModelKaydi, soru: String, l: List<AnlamDizini.Baslik>, gecerli: () -> Boolean): List<AnlamDizini.Baslik> {
        val mesajlar = listOf(
            DilModeli.Mesaj(DilModeli.Rol.SISTEM, Istemler.BOLUM),
            DilModeli.Mesaj(DilModeli.Rol.KULLANICI, Istemler.bolumSorusu(l.map { Parcalayici.modelMetni(it.baslik).trim().take(BOLUM_HARF) }, soru)),
        )
        return Istemler.bolumSecimi(yazdir(app, dil, mesajlar, BOLUM_BELIRTEC, gecerli), l.size).map { l[it] }
    }

    private fun yazdir(app: Context, dil: ModelKaydi, mesajlar: List<DilModeli.Mesaj>, belirtec: Int, gecerli: () -> Boolean): String {
        if (!Modeller.aktifMi(dil)) throw ModelHatasi("Dil modeli pasif.", durduruldu = true)
        return Motorlar.dil(app, dil) { m ->
            synchronized(kesilsin) {
                if (!gecerli()) throw ModelHatasi("Durduruldu.", durduruldu = true)
                m.surdur()
                yazan = m
            }
            try {
                m.yaz(mesajlar, belirtec)
            } finally {
                synchronized(kesilsin) { yazan = null }
            }
        }
    }

    private const val ETIKET = "MehazSor"
}
