package tr.mehaz.app.motor

import java.io.File

/** Yazılan metnin parçaları, tam UTF-8. Yerel kod çağırır (adı değişmesin: proguard-rules.pro). false: yazmayı bırak. */
fun interface Akis {
    fun parca(b: ByteArray): Boolean
}

/** Model açılırken 0–1 arası ilerleme. Yerel kod çağırır (adı değişmesin: proguard-rules.pro). false: açmayı bırak. */
fun interface Acilis {
    fun ilerledi(oran: Float): Boolean
}

/** Yerel motorun (llama.cpp) ince yüzü; yalnız [AnlamModeli] ve [DilModeli] kullanır. */
internal object ModelYerel {
    private var hazir = false

    @Synchronized fun hazirla(kitaplikKlasoru: String) {
        if (hazir) return
        try {
            System.loadLibrary("mehaz_model")
        } catch (e: UnsatisfiedLinkError) {
            throw ModelHatasi("Model motoru bu telefonda yüklenemedi.")
        }
        baslat(kitaplikKlasoru.toByteArray())
        hazir = true
    }

    private external fun baslat(klasor: ByteArray)
    external fun ac(yol: ByteArray, anlam: Boolean, baglam: Int, havuz: Int, isSayisi: Int, acilis: Acilis?, hata: IntArray): Long
    external fun kapat(t: Long)
    external fun durdur(t: Long, dur: Boolean)
    external fun boyut(t: Long): Int
    external fun okunan(t: Long): Int
    external fun kunye(t: Long): ByteArray
    external fun vektor(t: Long, metinler: Array<ByteArray>): FloatArray?
    external fun puan(t: Long, soru: ByteArray, metinler: Array<ByteArray>): FloatArray?
    external fun yaz(t: Long, roller: IntArray, metinler: Array<ByteArray>, enCok: Int, sicaklik: Float, tohum: Int, akis: Akis?, hata: IntArray): ByteArray?
}

/** Kullanıcıya gösterilebilir açıklamalı hata. [durduruldu]: hata değil, istek üzerine kesildi. */
class ModelHatasi(mesaj: String, val durduruldu: Boolean = false) : Exception(mesaj)

/** GGUF'un kendi bilgisi: [mimari] (ör. "gemma4"), [ad], [aciklama] (ör. "gemma3 300M Q8_0"). */
data class ModelKunyesi(val mimari: String, val ad: String, val aciklama: String)

/** Açık model: süren işi başka iş parçacığından kesilebilir. */
interface SurenModel : AutoCloseable {
    /** Süren hesabı keser; [surdur] çağrılana dek yeni iş de başlamaz. */
    fun durdur()
    fun surdur()

    /** Süren işte istemin okunan yüzdesi; okunmuyorsa ya da bilinmiyorsa null. Beklemez. */
    fun okunan(): Int?
}

/** llama.cpp ile açık bir model. Bütün çağrılar nesnenin kilidindedir; [durdur] beklemeden süren işi keser. */
abstract class AcikModel internal constructor(private var t: Long) : SurenModel {
    private val durdurKilidi = Any()

    internal fun <T> kullan(blok: (Long) -> T): T = synchronized(this) {
        check(t != 0L) { "model kapalı" }
        blok(t)
    }

    val kunye: ModelKunyesi by lazy {
        val a = kullan { String(ModelYerel.kunye(it), Charsets.UTF_8) }.split('\t')
        ModelKunyesi(a.getOrElse(0) { "" }, a.getOrElse(1) { "" }, a.getOrElse(2) { "" })
    }

    override fun durdur() = synchronized(durdurKilidi) { if (t != 0L) ModelYerel.durdur(t, true) }

    override fun okunan(): Int? = synchronized(durdurKilidi) { if (t != 0L) ModelYerel.okunan(t).takeIf { it >= 0 } else null }

    override fun surdur() = synchronized(durdurKilidi) { if (t != 0L) ModelYerel.durdur(t, false) }

    override fun close() = synchronized(this) {
        synchronized(durdurKilidi) {
            if (t != 0L) ModelYerel.kapat(t)
            t = 0L
        }
    }

    internal companion object {
        fun ac(dosya: File, kitaplikKlasoru: String, anlam: Boolean, baglam: Int, havuz: Int, isSayisi: Int, acilis: Acilis? = null): Long {
            ModelYerel.hazirla(kitaplikKlasoru)
            val hata = IntArray(1)
            val t = ModelYerel.ac(dosya.absolutePath.toByteArray(), anlam, baglam, havuz, isSayisi, acilis, hata)
            if (t != 0L) return t
            if (hata[0] == 5) throw ModelHatasi("Durduruldu.", durduruldu = true)
            throw ModelHatasi(
                when (hata[0]) {
                    1 -> "Model açılamadı: dosya bozuk ya da bu model türü bu sürümde desteklenmiyor."
                    2 -> "Model belleğe sığmadı."
                    3 -> if (havuz == EleyiciModeli.PUAN) "Bu model eleme modeli değil." else if (anlam) "Bu model anlam araması için vektör üretmiyor." else "Bu dosya konuşan bir dil modeli değil (sohbet şablonu yok)."
                    else -> "Model açılırken beklenmeyen hata."
                },
            )
        }
    }
}

/** Anlam modeli: metinden vektör. Metin üretmez. */
class AnlamModeli private constructor(t: Long) : AcikModel(t) {
    val boyut: Int = ModelYerel.boyut(t)

    /** Metinlerin vektörleri (normalize edilmemiş, sırası korunur). */
    fun vektorler(metinler: List<String>): List<FloatArray> = kullan { t ->
        if (metinler.isEmpty()) return@kullan emptyList()
        val d = ModelYerel.vektor(t, Array(metinler.size) { metinler[it].toByteArray() }) ?: throw ModelHatasi("Anlam modeli hesabı tamamlayamadı.")
        List(metinler.size) { d.copyOfRange(it * boyut, (it + 1) * boyut) }
    }

    companion object {
        /** [havuz]: -1 modelin kendi ayarı, 1 ortalama, 2 cls, 3 son belirteç. [enCok]: bir parçadaki en çok belirteç. */
        fun ac(dosya: File, kitaplikKlasoru: String, enCok: Int, havuz: Int, isSayisi: Int): AnlamModeli =
            AnlamModeli(ac(dosya, kitaplikKlasoru, true, enCok, havuz, isSayisi))
    }
}

/** Eleyici (3.7.0, K94): bir metin soruyu karşılıyor mu, 0–1 arası puan. Metin üretmez. */
class EleyiciModeli private constructor(t: Long) : AcikModel(t) {
    fun puanla(soru: String, metinler: List<String>): List<Double> = kullan { t ->
        if (metinler.isEmpty()) return@kullan emptyList()
        val d = ModelYerel.puan(t, soru.toByteArray(), Array(metinler.size) { metinler[it].toByteArray() }) ?: throw ModelHatasi("Eleyici modeli hesabı tamamlayamadı.")
        d.map { 1 / (1 + Math.exp(-it.toDouble())) }
    }

    companion object {
        internal const val PUAN = 4

        fun ac(dosya: File, kitaplikKlasoru: String, enCok: Int, isSayisi: Int): EleyiciModeli =
            EleyiciModeli(ac(dosya, kitaplikKlasoru, true, enCok, PUAN, isSayisi))
    }
}

/** Dil modeli: sohbet şablonuyla metin üretir. Ürettiği metin hiçbir zaman kaynak sayılmaz. */
abstract class DilModeli internal constructor() : SurenModel {
    enum class Rol { SISTEM, KULLANICI, MODEL }
    data class Mesaj(val rol: Rol, val metin: String)

    abstract val kunye: ModelKunyesi

    /** Grafik çipinde mi çalışıyor. */
    open val grafik: Boolean get() = false
    /** Hızlı yazma (önden tahmin) açık mı (3.8.0, K95). */
    open val hizli: Boolean get() = false

    /**
     * [sicaklik] 0: aynı soruya hep aynı cevap. [akis]: yazıldıkça gelen parçalar. [enCok] 0: metin yalnız işlenir, yazılmaz.
     * Son mesaj modelinse yarım kalmış cevaptır: kaldığı yerden sürer, dönen metin yalnız devamıdır.
     */
    fun yaz(mesajlar: List<Mesaj>, enCok: Int, sicaklik: Float = 0f, tohum: Int = -1, akis: Akis? = null): String {
        val soru = if (mesajlar.lastOrNull()?.rol == Rol.MODEL) mesajlar.getOrNull(mesajlar.size - 2) else mesajlar.lastOrNull()
        require(soru?.rol == Rol.KULLANICI) { "son mesaj kullanıcının ya da ona verilen yarım cevap olmalı" }
        return uret(mesajlar, enCok, sicaklik, tohum, akis)
    }

    protected abstract fun uret(mesajlar: List<Mesaj>, enCok: Int, sicaklik: Float, tohum: Int, akis: Akis?): String

    companion object {
        /** Motor dosyanın türüne göre seçilir: GGUF llama.cpp ile işlemcide, LITERTLM grafik çipinde (olmazsa işlemcide). */
        fun ac(dosya: File, kitaplikKlasoru: String, baglam: Int, isSayisi: Int, acilis: Acilis? = null): DilModeli =
            if (LitertDil.mi(dosya)) LitertDil.ac(dosya, baglam, isSayisi, acilis)
            else GgufDil(AcikModel.ac(dosya, kitaplikKlasoru, false, baglam, -1, isSayisi, acilis))
    }
}

/** llama.cpp ile çalışan Dil modeli (GGUF). */
internal class GgufDil(t: Long) : DilModeli() {
    private val m = object : AcikModel(t) {}
    override val kunye get() = m.kunye
    override fun durdur() = m.durdur()
    override fun surdur() = m.surdur()
    override fun okunan() = m.okunan()
    override fun close() = m.close()

    override fun uret(mesajlar: List<Mesaj>, enCok: Int, sicaklik: Float, tohum: Int, akis: Akis?): String = m.kullan { t ->
        val hata = IntArray(1)
        val b = ModelYerel.yaz(
            t, IntArray(mesajlar.size) { mesajlar[it].rol.ordinal }, Array(mesajlar.size) { mesajlar[it].metin.toByteArray() },
            enCok, sicaklik, tohum, akis, hata,
        ) ?: throw when (hata[0]) {
            1 -> ModelHatasi(SIGMADI)
            3 -> ModelHatasi("Durduruldu.", durduruldu = true)
            4 -> ModelHatasi("Modelin sohbet şablonu çalışmadı.")
            else -> ModelHatasi("Dil modeli yazarken hata verdi.")
        }
        String(b, Charsets.UTF_8)
    }
}

internal const val SIGMADI = "Metin modelin alabileceğinden uzun."
