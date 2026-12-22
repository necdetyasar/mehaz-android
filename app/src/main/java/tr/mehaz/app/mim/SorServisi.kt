package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import tr.mehaz.app.SorDuzeni
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.Ilgililik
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
)

/**
 * Sor (3.1.0, K81): soru Anlam modeliyle vektöre çevrilir, kitapların taranmış parçalarında en yakın yerler bulunur.
 * Türkçe sonuç hemen gösterilir; Dil modeli varsa soru Arapçaya da çevrilir ve iki dille yeniden sıralanır.
 * Cevap yazılmaz. Veritabanı işi [AramaServisi]'nin iş parçacığında, çeviri kendi iş parçacığındadır.
 */
object SorServisi {
    const val ADIM = 10
    private const val EN_COK = 100
    private const val CEVIRI_BELIRTEC = 80

    sealed interface Yanit {
        data class Sonuc(val sonuc: SorSonucu, val yenidenSiralandi: Boolean) : Yanit
        data class Olmadi(val mesaj: String, val mimAyari: Boolean = false) : Yanit
    }

    private class Is(val no: Int, val soru: String, val kapsam: List<String>?, val diller: Set<String>, val model: ModelKaydi, val yayinla: (Yanit) -> Unit) {
        @Volatile var vektor: FloatArray? = null
        @Volatile var ceviri: Ceviri = Ceviri.Gereksiz
        @Volatile var adet = ADIM
        /** Kullanıcı "yine de göster" dedi: ilgisizler elenmez. */
        @Volatile var hepsi = false
    }

    private val nesil = AtomicInteger()
    private val ceviriIsci = Executors.newSingleThreadExecutor { Thread(it, "mim-ceviri").apply { isDaemon = true } }
    private val ana = Handler(Looper.getMainLooper())
    @Volatile private var simdiki: Is? = null
    @Volatile private var yazan: DilModeli? = null
    private val kesilsin = Any()

    /** Son çeviriler: aynı soru yeniden sorulunca model beklenmez. Anahtar: model + soru. */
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
                val model = Modeller.aramaModeli(app)
                if (model == null) {
                    gonder(no, yayinla, Yanit.Olmadi("Sor'un çalışması için bir Anlam modeli gerekli. Model telefonda çalışır, internete çıkmaz.", mimAyari = true))
                    return@sirada
                }
                val d = AnlamDizini(KutuphaneDeposu.arama(app)).durum(model.id, kapsam)
                if (d.hazirSayfa == 0) {
                    gonder(
                        no, yayinla,
                        Yanit.Olmadi("Aranacak kitaplar daha taranmadı. Tarama Ayarlar › Mim'de görünür; ilk kitaplar bitince Sor çalışmaya başlar.", mimAyari = true),
                    )
                    return@sirada
                }
                val i = Is(no, soru, kapsam, diller, model, yayinla)
                i.vektor = Motorlar.soruVektoru(app, model, soru)
                val dil = Modeller.model(app, ModelRolu.DIL)
                i.ceviri = when {
                    Parcalayici.dil(soru) == "ar" -> Ceviri.Gereksiz
                    dil == null -> Ceviri.ModelYok
                    else -> Ceviri.Suruyor
                }
                if (no != nesil.get()) return@sirada
                simdiki = i
                gonder(no, yayinla, Yanit.Sonuc(ara(app, i), false))
                if (i.ceviri == Ceviri.Suruyor) ceviriIsci.execute { cevirVeSirala(app, i, dil!!) }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Sorulamadı", t)
                gonder(no, yayinla, Yanit.Olmadi((t as? ModelHatasi)?.message ?: "Arama şimdi yapılamadı. Uygulamayı kapatıp yeniden açmayı dene; kitapların etkilenmedi.", mimAyari = t is ModelHatasi))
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
            runCatching { ara(app, i) }
                .onSuccess { gonder(i.no, i.yayinla, Yanit.Sonuc(it, false)) }
                .onFailure { Log.e(ETIKET, "Devamı yüklenemedi", it) }
        }
        return true
    }

    private fun gonder(no: Int, yayinla: (Yanit) -> Unit, y: Yanit) = ana.post { if (no == nesil.get()) yayinla(y) }

    private fun ara(app: Context, i: Is): SorSonucu {
        val dizin = AnlamDizini(KutuphaneDeposu.arama(app))
        val v = i.vektor!!
        val sinir = if (i.hepsi) null else IlgiSiniri.al(app, i.model, dizin)
        val arapca = (i.ceviri as? Ceviri.Hazir)?.metin
        val bicim = if (arapca != null) Ilgililik.Bicim.IKISI else if (Parcalayici.dil(i.soru) == "ar") Ilgililik.Bicim.AR else Ilgililik.Bicim.TR
        var elenen = 0
        var dahaVar = false
        val l = listOf("tr", "ar").associateWith { dil ->
            if (dil !in i.diller) return@associateWith emptyList()
            val ham = dizin.ara(i.model.id, v, dil, i.kapsam, i.adet)
            val s = IlgiSuzgeci.suz(ham, i.soru, arapca, sinir?.al(bicim, dil))
            elenen += s.elenen
            // Son grupta ilgili yer kalmadıysa arkası daha da uzaktır.
            if (ham.size == i.adet && s.kalan.any { it in ham.takeLast(ADIM) }) dahaVar = true
            s.kalan
        }
        val d = dizin.durum(i.model.id, i.kapsam)
        return SorSonucu(
            i.soru, i.model.id, SorDuzeni.birlestir(l.getValue("tr"), l.getValue("ar")), i.ceviri,
            d.hazirKitap, d.toplamKitap, dahaVar = i.adet < EN_COK && dahaVar, elenen = elenen,
        )
    }

    private fun cevirVeSirala(app: Context, i: Is, dil: ModelKaydi) {
        if (i.no != nesil.get()) return
        val metin = try {
            cevir(app, dil, i.soru) { i.no == nesil.get() }
        } catch (t: Throwable) {
            if ((t as? ModelHatasi)?.durduruldu == true || i.no != nesil.get()) return
            Log.e(ETIKET, "Soru çevrilemedi", t)
            null
        }
        AramaServisi.sirada {
            if (i.no != nesil.get()) return@sirada
            var siralandi = false
            try {
                if (metin != null) {
                    // İki vektörün toplamı: Türkçe ve Arapça sorunun puanları toplanmış olur.
                    i.vektor = Vektor.topla(listOf(i.vektor!!, Motorlar.soruVektoru(app, i.model, metin)))
                    siralandi = true
                }
                i.ceviri = metin?.let { Ceviri.Hazir(it) } ?: Ceviri.Olmadi
                gonder(i.no, i.yayinla, Yanit.Sonuc(ara(app, i), siralandi))
            } catch (t: Throwable) {
                Log.e(ETIKET, "Arapça soruyla sıralanamadı", t)
            }
        }
    }

    /** Sorunun Arapçası; model işe yarar bir çeviri yazmadıysa null. Uzun sürer, arka planda çağrılır. */
    fun cevir(app: Context, dil: ModelKaydi, soru: String, gecerli: () -> Boolean = { true }): String? {
        val anahtar = "${dil.id}|${dil.tarif.ceviri.hashCode()}|${soru.trim()}"
        synchronized(hafiza) { hafiza[anahtar] }?.let { return it }
        val ham = Motorlar.dil(app, dil) { m ->
            synchronized(kesilsin) {
                if (!gecerli()) throw ModelHatasi("Durduruldu.", durduruldu = true)
                m.surdur()
                yazan = m
            }
            try {
                m.yaz(Modeller.ceviriMesajlari(dil.tarif, soru), CEVIRI_BELIRTEC)
            } finally {
                synchronized(kesilsin) { yazan = null }
            }
        }
        return MimIstemleri.ceviriyiDenetle(ham)?.also { synchronized(hafiza) { hafiza[anahtar] = it } }
    }

    private const val ETIKET = "MehazSor"
}
