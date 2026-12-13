package tr.mehaz.app.llm

import android.content.Context
import android.os.SystemClock
import android.util.Log
import java.io.File

/**
 * Yerel dil modeli (Görev 6.1). Aynı anda tek model (MODELLER.md: tek ağır model).
 * Bütün işler [kilit] altında sırayla yürür; yalnız [iptal] beklemeden çalışır.
 * Çağrılar engelleyicidir: arayüz iş parçacığından değil, arka plandan çağrılır.
 * Modelin ürettiği metin kaynak değildir; bu sınıf yalnız metni ve ölçümü verir.
 */
object DilModeli {
    private const val ETIKET = "MehazLlm"
    private val kilit = Any()

    @Volatile private var baslatildi = false
    val baslatildiMi: Boolean get() = baslatildi
    @Volatile var yukluModel: ModelOzeti? = null
        private set
    /** Yüklü modelin dosyası (Model Merkezi ve Model denemesi aynı motoru paylaşır; kim yüklediğini buradan anlar). */
    @Volatile var yukluDosya: File? = null
        private set

    /** Yerel kütüphaneler yüklenemezse (desteklenmeyen işlemci, eksik dosya) açıklamalı hata. */
    fun baslat(context: Context) = synchronized(kilit) {
        if (baslatildi) return@synchronized
        try {
            System.loadLibrary("mehaz_llm")
        } catch (e: UnsatisfiedLinkError) {
            Log.e(ETIKET, "yerel kütüphane yüklenemedi", e)
            throw ModelHatasi("Yerel model kütüphanesi bu cihazda yüklenemedi.")
        }
        YerelMotor.baslat(context.applicationInfo.nativeLibraryDir)
        baslatildi = true
    }

    fun sistemBilgisi(): String = synchronized(kilit) {
        check(baslatildi) { "önce baslat()" }
        YerelMotor.sistemBilgisi()
    }

    /** Önceki model boşaltılır, yenisi yüklenir. Dönen süre milisaniyedir. */
    fun yukle(dosya: File, baglam: Int, isParcacigi: Int): Pair<ModelOzeti, Long> = synchronized(kilit) {
        check(baslatildi) { "önce baslat()" }
        require(baglam in 256..32768) { "bağlam" }
        require(isParcacigi in 1..16) { "iş parçacığı" }
        yukluModel = null
        yukluDosya = null
        val t0 = SystemClock.elapsedRealtime()
        when (YerelMotor.yukle(dosya.absolutePath, baglam, isParcacigi)) {
            0 -> Unit
            1 -> throw ModelHatasi("Model açılamadı: dosya bozuk ya da bu model mimarisi desteklenmiyor.")
            3 -> throw ModelHatasi("Modelin sohbet şablonu okunamadı; bu model bu sürümle kullanılamıyor.")
            else -> throw ModelHatasi("Model belleğe sığmadı ya da hazırlanamadı (bağlam: $baglam).", bellekHatasi = true)
        }
        val sure = SystemClock.elapsedRealtime() - t0
        val ozet = ModelOzeti.coz(YerelMotor.modelOzeti().toString(Charsets.UTF_8), dosya.name)
        yukluModel = ozet
        yukluDosya = dosya
        ozet to sure
    }

    /**
     * İptal bayrağını kaldırır. Bir soru dizisinin başında bir kez çağrılır; [cevapla] kendisi sıfırlamaz,
     * böylece sorular arasında basılan Durdur kaybolmaz.
     */
    fun iptaliSifirla() {
        if (!baslatildi) return
        iptalIstendi = false
        YerelMotor.iptaliSifirla()
    }

    /**
     * Tek soru, tek cevap (önceki konuşma hatırlanmaz). [parca] her yeni metin parçasında çağrılır.
     * İptal edilirse o ana kadarki cevap ve ölçüm döner ([UretimOlcumu.iptal] = true).
     */
    fun cevapla(sistem: String, soru: String, enCok: Int, parca: (String) -> Unit = {}): UretimOlcumu = synchronized(kilit) {
        check(yukluModel != null) { "model yüklü değil" }
        val t0 = SystemClock.elapsedRealtime()
        val soruBelirteci = YerelMotor.hazirla(sistem.toByteArray(Charsets.UTF_8), soru.toByteArray(Charsets.UTF_8), enCok)
        when (soruBelirteci) {
            -1 -> throw ModelHatasi("Soru bağlama sığmadı.")
            -3 -> return@synchronized UretimOlcumu(0, 0, null, SystemClock.elapsedRealtime() - t0, "", iptal = true)
            -4 -> throw ModelHatasi("Modelin sohbet şablonu çalışmadı.")
            -5 -> throw ModelHatasi("Model yüklü değil.")
        }
        if (soruBelirteci < 0) throw ModelHatasi("Soru işlenemedi (kod $soruBelirteci).")
        val tSoru = SystemClock.elapsedRealtime()
        val metin = StringBuilder()
        var belirtec = 0
        var ilk: Long? = null
        var tSon = tSoru
        while (true) {
            val b = YerelMotor.sonraki() ?: break
            val simdi = SystemClock.elapsedRealtime()
            if (ilk == null) ilk = simdi - t0
            tSon = simdi
            belirtec++
            if (b.isNotEmpty()) {
                val s = b.toString(Charsets.UTF_8)
                metin.append(s)
                parca(s)
            }
        }
        val bitis = YerelMotor.bitisNedeni()
        // İşleme hatasıyla yarıda kalan cevap normal bitmiş gibi sayılmaz (ölçümü bozmasın).
        if (bitis == 4) throw ModelHatasi("Cevap üretilirken model hata verdi (${belirtec} belirteçten sonra).")
        val iptalEdildi = bitis == 3 || iptalIstendi
        UretimOlcumu(
            soruBelirteci = soruBelirteci,
            uretilenBelirtec = belirtec,
            ilkBelirtecMs = ilk,
            toplamMs = tSon - t0,
            metin = metin.toString(),
            iptal = iptalEdildi,
            uretimMs = if (ilk != null) tSon - (t0 + ilk) else 0,
            soruIslemeMs = tSoru - t0,
        )
    }

    @Volatile private var iptalIstendi = false

    /** Başka iş parçacığından: soru işlenirken ya da üretim sürerken durdurur. */
    fun iptal() {
        if (!baslatildi) return
        iptalIstendi = true
        YerelMotor.iptal()
    }

    fun bosalt() = synchronized(kilit) {
        if (!baslatildi) return@synchronized
        YerelMotor.bosalt()
        yukluModel = null
        yukluDosya = null
    }
}

/** [bellekHatasi]: model bellekte hazırlanamadı; planlayıcı bir kez daha düşük profille dener. */
class ModelHatasi(mesaj: String, val bellekHatasi: Boolean = false) : Exception(mesaj)
