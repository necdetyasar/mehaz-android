package tr.mehaz.app.mim

import android.content.Context
import android.util.Log
import tr.mehaz.app.core.database.anlam.Gomucu
import tr.mehaz.app.core.database.anlam.Vektor
import tr.mehaz.app.motor.Acilis
import tr.mehaz.app.motor.AnlamModeli
import tr.mehaz.app.motor.DilModeli
import tr.mehaz.app.motor.DinlemeModeli
import tr.mehaz.app.motor.EleyiciModeli
import tr.mehaz.app.motor.EzberModeli
import tr.mehaz.app.motor.SesModeli
import tr.mehaz.app.motor.SurenModel
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Açık modeller (3.1.0, K81): model ilk işte açılır, birkaç dakika kullanılmayınca kapanır. Aynı anda her
 * yerden en çok bir, Anlam'dan iki model açık kalır (iki Anlam: karşılaştırma).
 */
object Motorlar {
    private class Acik(val model: AutoCloseable) { var kullanan = 0; var son = 0L }

    /** Dil modelinin açılması saniyeler sürer; Anlam işi onu beklemesin diye kilitler ayrıdır. */
    private val kilitler = ModelRolu.entries.associateWith { Object() }
    private val aciklar = kilitler.mapValues { LinkedHashMap<String, Acik>() }
    private val temizlikci = Executors.newSingleThreadScheduledExecutor { Thread(it, "model-kapatma").apply { isDaemon = true } }

    /** Bekleyen soru varken kitap taraması araya girmez. */
    private val oncelikli = AtomicInteger()

    /** Süren Dil işi (Mim, Mana, Sor'un çevirisi). İşlemciyi paylaşırlarsa ikisi de çok yavaşlar (3.3.3, K88). */
    private val dilIsi = AtomicInteger()

    /** [acilis]: model yeni açılıyorsa ilerlemesi; false dönerse açma bırakılır. */
    fun <T> dil(c: Context, k: ModelKaydi, acilis: Acilis? = null, blok: (DilModeli) -> T): T {
        dilIsi.incrementAndGet()
        try {
            return kullan(c, k, acilis) { blok(it as DilModeli) }
        } finally {
            dilIsi.decrementAndGet()
        }
    }

    /** Arka plan işi (tarama, OCR) parçaları arasında çağırır: Dil modeli yazarken bekler. Dönen: beklenen süre (ms). */
    fun yolVer(iptalMi: () -> Boolean = { false }): Long {
        val bas = System.nanoTime()
        while (dilIsi.get() > 0 && !iptalMi()) Thread.sleep(100)
        return (System.nanoTime() - bas) / 1_000_000
    }

    fun soruVektoru(c: Context, k: ModelKaydi, soru: String): FloatArray {
        oncelikli.incrementAndGet()
        try {
            return kullan(c, k) { m -> (m as AnlamModeli).vektorler(listOf(k.tarif.soruMetni(soru)))[0] }.let { Vektor.normalize(it) ?: FloatArray(it.size) { 1f } }
        } finally {
            oncelikli.decrementAndGet()
        }
    }

    /** Metinlerin soruya uygunluğu; kısa parçalarla çağrılır, kitap taraması bu sırada bekler. */
    fun eleme(c: Context, k: ModelKaydi, soru: String, metinler: List<String>): List<Double> {
        oncelikli.incrementAndGet()
        try {
            return kullan(c, k) { m -> (m as EleyiciModeli).puanla(soru, metinler) }
        } finally {
            oncelikli.decrementAndGet()
        }
    }

    /** Kitap taraması için: her çağrı kısa sürer, aralarda bekleyen soruya yol verir. */
    fun gomucu(c: Context, k: ModelKaydi) = object : Gomucu {
        override val ozet = k.id
        override val boyut = k.boyut
        override fun belgeler(parcalar: List<Pair<String?, String>>): List<FloatArray> {
            while (oncelikli.get() > 0) Thread.sleep(20)
            yolVer { oncelikli.get() > 0 }
            return kullan(c, k) { m -> (m as AnlamModeli).vektorler(parcalar.map { (b, t) -> k.tarif.belgeMetni(b, t) }) }
                .map { Vektor.normalize(it) ?: FloatArray(it.size) { 1f } }
        }
    }

    private fun <T> kullan(c: Context, k: ModelKaydi, acilis: Acilis? = null, blok: (AutoCloseable) -> T): T {
        val kilit = kilitler.getValue(k.rol)
        val harita = aciklar.getValue(k.rol)
        val a = synchronized(kilit) {
            (harita[k.id] ?: run {
                val sinir = if (k.rol == ModelRolu.ANLAM) 2 else 1
                // Kullanılan model kapatılmaz; karşılaştırma işleri zaten sırayla yürür.
                harita.entries.filter { it.value.kullanan == 0 }.sortedBy { it.value.son }.take(maxOf(0, harita.size + 1 - sinir)).forEach { kapat(harita, it.key) }
                Acik(ac(c, k, acilis)).also { harita[k.id] = it }
            }).also { it.kullanan++ }
        }
        try {
            return blok(a.model)
        } finally {
            synchronized(kilit) { a.kullanan--; a.son = System.nanoTime() }
            val bos = PilTasarrufu.bosSure(PilTasarrufu.etkin(c))
            temizlikci.schedule({ bostakileriKapat(bos) }, bos + 1, TimeUnit.SECONDS)
        }
    }

    private fun ac(c: Context, k: ModelKaydi, acilis: Acilis?): AutoCloseable {
        val f = Modeller.dosya(c, k)
        val d = c.applicationInfo.nativeLibraryDir
        val cekirdek = PilTasarrufu.cekirdek(k.rol, Runtime.getRuntime().availableProcessors(), PilTasarrufu.etkin(c))
        return when (k.rol) {
            ModelRolu.DIL -> DilModeli.ac(f, d, k.tarif.baglam, cekirdek, acilis)
            ModelRolu.ANLAM -> AnlamModeli.ac(f, d, k.tarif.enCok, k.tarif.havuz.kod, cekirdek)
            ModelRolu.ELEYICI -> EleyiciModeli.ac(f, d, k.tarif.enCok, cekirdek)
            else -> SesKurulumu.ac(k.rol, Modeller.dosyalar(c, k), k.boyut)
        }
    }

    /** Dinleme ve ses (3.4.0, K90); çağıran kısa parçalarla çalışır, kapatma en çok bir parça bekler. */
    fun <T> dinleme(c: Context, k: ModelKaydi, blok: (DinlemeModeli) -> T): T = kullan(c, k) { blok(it as DinlemeModeli) }

    fun <T> ezber(c: Context, k: ModelKaydi, blok: (EzberModeli) -> T): T = kullan(c, k) { blok(it as EzberModeli) }

    fun <T> ses(c: Context, k: ModelKaydi, blok: (SesModeli) -> T): T = kullan(c, k) { blok(it as SesModeli) }

    private fun kapat(harita: LinkedHashMap<String, Acik>, id: String) {
        harita.remove(id)?.let { runCatching { it.model.close() }.onFailure { t -> Log.w("MehazMotorlar", "model kapatılamadı", t) } }
    }

    /** [saniye] süredir kullanılmayan modeller kapanır (0: kullanılmayan hepsi; bellek azalınca). */
    fun bostakileriKapat(saniye: Long = 0) {
        for ((rol, kilit) in kilitler) synchronized(kilit) {
            val harita = aciklar.getValue(rol)
            val sinir = System.nanoTime() - TimeUnit.SECONDS.toNanos(saniye)
            harita.filterValues { it.kullanan == 0 && it.son - sinir <= 0 }.keys.toList().forEach { kapat(harita, it) }
        }
    }

    /** Model kaldırılmadan önce: süren iş kesilir, model kapanana dek beklenir. */
    fun kapat(id: String) {
        for ((rol, kilit) in kilitler) while (true) {
            synchronized(kilit) {
                val harita = aciklar.getValue(rol)
                val a = harita[id]
                if (a == null || a.kullanan == 0) kapat(harita, id) else (a.model as? SurenModel)?.durdur()
                a == null || a.kullanan == 0
            }.let { if (it) break }
            Thread.sleep(50)
        }
    }
}
