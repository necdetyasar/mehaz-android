package tr.mehaz.app.yz

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.arama.Kelimeler
import tr.mehaz.app.nuqta.Ceviri
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** Telefondaki modelin tarifi (`assets/model/telefon.json`); koda model adı yazılmaz. */
class TelefonTarifi(val ad: String, val boy: String, val adres: String, val dosya: String, val bayt: Long, val ozet: String, private val istem: String, private val diller: Map<String, String>) {
    /** [dil]: "tr" ya da "ar". */
    fun istem(metin: String, dil: String): String = istem.replace("{dil}", diller.getValue(dil)).replace("{metin}", metin)

    companion object {
        fun oku(json: String): TelefonTarifi {
            val m = MiniJson.oku(json) as Map<*, *>
            fun s(k: String) = m[k] as String
            @Suppress("UNCHECKED_CAST")
            return TelefonTarifi(s("ad"), s("boy"), s("adres"), s("dosya"), (m["bayt"] as Double).toLong(), s("ozet"), s("istem"), m["diller"] as Map<String, String>)
        }
    }
}

/**
 * Telefondaki çeviri modeli (4.1.2, K103): yapay zekâ sağlayıcılarına ulaşılamayınca Tercüme toplu manayı, Sor sorunun
 * Arapçasını bundan alır. İnternetsiz çalışır. Dosyayı kullanıcı ekler (APK'da yok); boyu ve SHA-256 özeti tarifle tutmalıdır.
 */
object TelefonModeli {
    class Olmadi(mesaj: String) : Exception(mesaj)

    /** Eklenen dosyanın yüzdesi; sayfadan çıkılsa da sürer. */
    var ekleniyor by mutableStateOf<Int?>(null)
        private set
    var hata by mutableStateOf<String?>(null)
        private set
    /** Kurulum değişince artar. */
    var surum by mutableIntStateOf(0)
        private set

    private const val ETIKET = "TelefonModeli"
    private const val BAGLAM = 2048
    private const val EN_COK_BELIRTEC = 900
    private const val BOSTA_SN = 180L
    private const val BELLEK_PAYI = 1_500_000_000L

    private fun ayar(c: Context) = c.getSharedPreferences("telefon-modeli", Context.MODE_PRIVATE)
    fun klasor(c: Context) = File(c.filesDir, "telefon-modeli")

    @Volatile private var tarif: TelefonTarifi? = null
    fun tarif(c: Context): TelefonTarifi =
        tarif ?: c.assets.open("model/telefon.json").use { TelefonTarifi.oku(it.readBytes().decodeToString()) }.also { tarif = it }

    private fun dosya(c: Context) = File(klasor(c), tarif(c).dosya)
    fun kurulu(c: Context): Boolean = dosya(c).length() == tarif(c).bayt
    fun aktif(c: Context): Boolean = ayar(c).getBoolean("aktif", true)
    fun hazir(c: Context): Boolean = aktif(c) && kurulu(c)

    /** Elle açılınca eski bellek sorunu unutulur, yeniden denenir. */
    fun aktif(c: Context, a: Boolean) {
        ayar(c).edit().clear().putBoolean("aktif", a).apply()
        hata = null
        if (!a) birak()
        surum++
    }

    // ------------------------------------------------------------ dosya

    private val kopyaci = Executors.newSingleThreadExecutor { Thread(it, "model-ekle").apply { isDaemon = true } }

    fun ekle(c: Context, uri: Uri) {
        if (ekleniyor != null) return
        val app = c.applicationContext
        ekleniyor = 0
        hata = null
        kopyaci.execute {
            val h = try {
                kopyala(app, uri)
                null
            } catch (e: Olmadi) {
                e.message
            } catch (e: Exception) {
                Log.e(ETIKET, "dosya eklenemedi", e)
                "Dosya eklenemedi."
            }
            if (h == null) aktif(app, true)
            hata = h
            ekleniyor = null
            surum++
        }
    }

    private fun kopyala(app: Context, uri: Uri) {
        val t = tarif(app)
        val boy = app.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        if (boy != t.bayt) throw Olmadi(if (boy in 1 until t.bayt) "Yanlış ya da yarım inmiş dosya." else "Bu dosya ${t.ad} değil.")
        val k = klasor(app).apply { mkdirs() }
        // Yarım kalmış eski kopya yer tutmasın.
        k.listFiles()?.filter { it.name.endsWith(".tmp") }?.forEach { it.delete() }
        if (k.usableSpace < t.bayt + 300_000_000L) throw Olmadi("Yer yetmiyor.")
        val gecici = File(k, "${t.dosya}.tmp")
        try {
            val md = MessageDigest.getInstance("SHA-256")
            (app.contentResolver.openInputStream(uri) ?: throw Olmadi("Dosya açılamadı.")).use { g ->
                gecici.outputStream().use { o ->
                    val tampon = ByteArray(1 shl 20)
                    var say = 0L
                    while (true) {
                        val n = g.read(tampon)
                        if (n < 0) break
                        md.update(tampon, 0, n)
                        o.write(tampon, 0, n)
                        say += n
                        val y = (say * 100 / t.bayt).toInt()
                        if (y != ekleniyor) ekleniyor = y
                    }
                }
            }
            if (md.digest().joinToString("") { "%02x".format(it) } != t.ozet) throw Olmadi("Dosya bozuk; yeniden indir.")
            kilit.withLock {
                kapat()
                if (!gecici.renameTo(dosya(app))) throw IOException("dosya yerine konamadı")
            }
        } finally {
            gecici.delete()
        }
    }

    fun kaldir(c: Context) {
        val app = c.applicationContext
        birak()
        kopyaci.execute {
            kilit.withLock { kapat(); klasor(app).deleteRecursively() }
            surum++
        }
    }

    // ------------------------------------------------------------ çeviri

    private val kilit = ReentrantLock()
    private val sira = AtomicInteger()
    @Volatile private var acik: Ceviri? = null
    private val bekci = Executors.newSingleThreadScheduledExecutor { Thread(it, "model-bekci").apply { isDaemon = true } }
    private var kapanis: ScheduledFuture<*>? = null

    /**
     * [metin]'in çevirisi; [dil] "tr" ya da "ar". Bekletir; ana iş parçacığında çağrılmaz. Yeni istek süreni keser: kullanıcı
     * başka sayfaya geçmiştir.
     */
    fun cevir(c: Context, metin: String, dil: String): String {
        val app = c.applicationContext
        val no = sira.incrementAndGet()
        if (acik != null) Ceviri.dur(true)
        return kilit.withLock {
            if (no != sira.get()) throw Olmadi("Durdu.")
            kapanis?.cancel(false)
            try {
                val m = acik ?: ac(app)
                Ceviri.dur(false)
                if (no != sira.get()) throw Olmadi("Durdu.")
                val s = m.uret(tarif(app).istem(Kelimeler.sade(metin), dil), EN_COK_BELIRTEC)
                s.ifEmpty { throw Olmadi("Çevrilemedi.") }
            } catch (e: Ceviri.CeviriHatasi) {
                throw Olmadi(e.message.orEmpty())
            } finally {
                // Buraya gelindiyse uygulama kapanmadı.
                ayar(app).edit().remove("deneme").apply()
                kapanis = bekci.schedule({ birak() }, BOSTA_SN, TimeUnit.SECONDS)
            }
        }
    }

    /**
     * Büyük model açılırken Android uygulamayı bellek için kapatabilir. Açılış önceden not edilir: bir kez kapandıysa az bellek
     * isteyen yolla açılır, o da kapandıysa model Pasif yapılır; uygulama sürekli kapanmaz.
     */
    private fun ac(app: Context): Ceviri {
        val a = ayar(app)
        val deneme = if (kullaniciKapatti(app)) 0 else a.getInt("deneme", 0)
        if (deneme >= 2) {
            a.edit().clear().putBoolean("aktif", false).apply()
            hata = "Telefonun belleği bu modele yetmedi."
            surum++
            throw Olmadi(hata!!)
        }
        val azBellek = a.getBoolean("az-bellek", false) || deneme == 1
        a.edit().putInt("deneme", deneme + 1).putBoolean("az-bellek", azBellek).commit()
        val bos = ActivityManager.MemoryInfo().also { app.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.availMem
        val hizli = !azBellek && bos > tarif(app).bayt + BELLEK_PAYI
        val cekirdek = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
        return Ceviri.ac(dosya(app), BAGLAM, cekirdek, hizli, app.applicationInfo.nativeLibraryDir).also { acik = it }
    }

    /** Son kapanış kullanıcının işi ya da güncelleme miydi? O zaman suç modelin değildir. */
    private fun kullaniciKapatti(app: Context): Boolean =
        app.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 1).firstOrNull()?.reason in setOf(
            ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED, ApplicationExitInfo.REASON_PACKAGE_UPDATED,
        )

    private fun kapat() { acik?.close(); acik = null }

    /** Boştaysa belleği bırakır; çeviri sürüyorsa dokunmaz. */
    fun birak() {
        if (acik == null) return
        bekci.execute { if (kilit.tryLock()) try { kapat() } finally { kilit.unlock() } }
    }
}
