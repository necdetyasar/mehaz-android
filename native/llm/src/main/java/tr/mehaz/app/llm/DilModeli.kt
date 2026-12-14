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
    /** Yüklü model LiteRT-LM motorunda mı (`.litertlm`, 1.22.0); değilse llama.cpp. */
    @Volatile private var liteRt = false
    private var onbellek: File? = null

    /** LiteRT-LM motorunun açıldığı işlemci ("GPU" ya da "CPU"); llama.cpp için null. */
    val arkaUc: String? get() = if (liteRt) LiteRtMotoru.arkaUc else null

    /** Dosya LiteRT-LM biçiminde mi (uzantı ya da baş imzası). */
    fun liteRtDosyasi(dosya: File): Boolean = dosya.name.endsWith(".litertlm", ignoreCase = true) || LiteRtMotoru.dosyaMi(dosya)

    /** Yerel kütüphaneler yüklenemezse (desteklenmeyen işlemci, eksik dosya) açıklamalı hata. */
    fun baslat(context: Context) = synchronized(kilit) {
        if (baslatildi) return@synchronized
        onbellek = File(context.cacheDir, "litertlm").apply { mkdirs() }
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
        if (liteRtDosyasi(dosya)) {
            // İki motor aynı anda bellekte durmaz.
            YerelMotor.bosalt()
            val ozet = LiteRtMotoru.yukle(dosya, baglam, isParcacigi, onbellek)
            liteRt = true
            yukluModel = ozet
            yukluDosya = dosya
            return@synchronized ozet to (SystemClock.elapsedRealtime() - t0)
        }
        LiteRtMotoru.bosalt()
        liteRt = false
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
        LiteRtMotoru.iptaliSifirla()
        YerelMotor.iptaliSifirla()
    }

    /**
     * Tek soru, tek cevap (önceki konuşma hatırlanmaz). [parca] her yeni metin parçasında çağrılır.
     * İptal edilirse o ana kadarki cevap ve ölçüm döner ([UretimOlcumu.iptal] = true).
     */
    fun cevapla(sistem: String, soru: String, enCok: Int, parca: (String) -> Unit = {}): UretimOlcumu = synchronized(kilit) {
        check(yukluModel != null) { "model yüklü değil" }
        if (liteRt) return@synchronized LiteRtMotoru.sohbet(sistem, listOf(Tur(true, soru)), enCok, "", -1, parca)
        val t0 = SystemClock.elapsedRealtime()
        val n = YerelMotor.hazirla(sistem.toByteArray(Charsets.UTF_8), soru.toByteArray(Charsets.UTF_8), enCok)
        uret(n, t0, parca)
    }

    /** Sohbette bir tur: kullanıcının mı modelin mi yazdığı ve metni. */
    data class Tur(val kullanici: Boolean, val metin: String)

    /**
     * Çok turlu sohbet (Görev 6.5): [turlar] eskiden yeniye, sonuncusu kullanıcının sorusu. Önceki turlar modele
     * verilir; bağlama sığmayan en eski turlar atılır ([UretimOlcumu.atilanMesaj]). Ardışık aynı roldeki turlar
     * birleştirilir, boş turlar atlanır (sohbet şablonları sıra ister).
     * [onek]: modelin cevabının verilen başı ("Devam et"); dönen metin yalnız devamıdır.
     * [tohum]: >= 0 ise örnekleyici bu tohumla kurulur ("Yeniden yaz" başka cevap versin); -1 öncekiyle sürer.
     * Önceki soruda modelin belleğinde kalan ortak baş yeniden işlenmez (1.14.2).
     */
    fun sohbet(
        sistem: String,
        turlar: List<Tur>,
        enCok: Int,
        onek: String = "",
        tohum: Int = -1,
        parca: (String) -> Unit = {},
    ): UretimOlcumu = synchronized(kilit) {
        check(yukluModel != null) { "model yüklü değil" }
        val duz = sirala(turlar)
        require(duz.isNotEmpty() && duz.last().kullanici) { "son tur kullanıcının olmalı" }
        if (liteRt) return@synchronized LiteRtMotoru.sohbet(sistem, duz, enCok, onek, tohum, parca)
        val t0 = SystemClock.elapsedRealtime()
        val n = YerelMotor.hazirlaSohbet(
            sistem.toByteArray(Charsets.UTF_8),
            IntArray(duz.size) { if (duz[it].kullanici) 0 else 1 },
            Array(duz.size) { duz[it].metin.toByteArray(Charsets.UTF_8) },
            enCok,
            onek.takeIf { it.isNotEmpty() }?.toByteArray(Charsets.UTF_8),
            tohum,
        )
        val atilan = if (n >= 0) YerelMotor.atilanMesaj() else 0
        val yeniden = if (n >= 0) YerelMotor.yenidenKullanilan() else 0
        uret(n, t0, parca).copy(atilanMesaj = atilan, yenidenKullanilan = yeniden)
    }

    private fun uret(soruBelirteci: Int, t0: Long, parca: (String) -> Unit): UretimOlcumu {
        when (soruBelirteci) {
            -1 -> throw ModelHatasi("Soru bağlama sığmadı.")
            -3 -> return UretimOlcumu(0, 0, null, SystemClock.elapsedRealtime() - t0, "", iptal = true)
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
        return UretimOlcumu(
            soruBelirteci = soruBelirteci,
            uretilenBelirtec = belirtec,
            ilkBelirtecMs = ilk,
            toplamMs = tSon - t0,
            metin = metin.toString(),
            iptal = iptalEdildi,
            uretimMs = if (ilk != null) tSon - (t0 + ilk) else 0,
            soruIslemeMs = tSoru - t0,
            sinirdaKesildi = bitis == 2 && !iptalEdildi,
        )
    }

    /** Boş turları atar, ardışık aynı roldekileri birleştirir; baştaki model turları atılır (şablon kullanıcıyla başlar). */
    internal fun sirala(turlar: List<Tur>): List<Tur> {
        val l = ArrayList<Tur>()
        for (t in turlar) {
            if (t.metin.isBlank()) continue
            if (l.isEmpty() && !t.kullanici) continue
            val son = l.lastOrNull()
            if (son != null && son.kullanici == t.kullanici) l[l.size - 1] = Tur(t.kullanici, son.metin + "\n\n" + t.metin)
            else l += t
        }
        return l
    }

    @Volatile private var iptalIstendi = false

    /** Başka iş parçacığından: soru işlenirken ya da üretim sürerken durdurur. */
    fun iptal() {
        if (!baslatildi) return
        iptalIstendi = true
        LiteRtMotoru.iptal()
        YerelMotor.iptal()
    }

    /** Yalnız [dosya] yüklüyse boşaltır (denetim ve boşaltma aynı kilit içinde). */
    fun bosaltEger(dosya: File) = synchronized(kilit) {
        if (!baslatildi || yukluDosya?.absolutePath != dosya.absolutePath) return@synchronized
        LiteRtMotoru.bosalt()
        liteRt = false
        YerelMotor.bosalt()
        yukluModel = null
        yukluDosya = null
    }

    fun bosalt() = synchronized(kilit) {
        if (!baslatildi) return@synchronized
        LiteRtMotoru.bosalt()
        liteRt = false
        YerelMotor.bosalt()
        yukluModel = null
        yukluDosya = null
    }
}

/** [bellekHatasi]: model bellekte hazırlanamadı; planlayıcı bir kez daha düşük profille dener. */
class ModelHatasi(mesaj: String, val bellekHatasi: Boolean = false) : Exception(mesaj)
