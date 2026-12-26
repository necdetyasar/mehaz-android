package tr.mehaz.app.ag

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.util.Log
import tr.mehaz.app.core.ag.AgKoprusu
import java.io.File
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Yardımcı uygulamaya bağlanır (K99). Me'haz'ın ağ izni yoktur; kitap indirme ve tercüme isteği buradan geçer.
 * İşlevler bekletir: ana iş parçacığında çağrılmaz.
 */
object Yardimci {
    enum class Durum { YOK, YABANCI, HAZIR }

    /** [durum]: HTTP durumu ya da [AgKoprusu] kodu. */
    class Cevap(val durum: Int, val metin: String) {
        val tamam: Boolean get() = durum in 200..299
    }

    /** Bağlantı düzelince ya da yardımcı kurulunca aynı iş yeniden denenebilir. */
    open class AgSorunu(mesaj: String, neden: Throwable? = null) : IOException(mesaj, neden)

    class YardimciYok(mesaj: String) : AgSorunu(mesaj)

    fun durum(c: Context): Durum {
        val pm = c.packageManager
        val kurulu = runCatching { pm.getPackageInfo(AgKoprusu.PAKET, 0) }.isSuccess
        return when {
            !kurulu -> Durum.YOK
            pm.checkSignatures(c.packageName, AgKoprusu.PAKET) != PackageManager.SIGNATURE_MATCH -> Durum.YABANCI
            else -> Durum.HAZIR
        }
    }

    // ---------------------------------------------------------------- bağlantı

    private val baglanti = Executors.newSingleThreadExecutor()
    private var bag: ServiceConnection? = null
    @Volatile private var ikili: IBinder? = null

    @Synchronized
    private fun baglan(c: Context): IBinder {
        ikili?.takeIf { it.isBinderAlive }?.let { return it }
        when (durum(c)) {
            Durum.YOK -> throw YardimciYok("Me'haz Yardımcı kurulu değil.")
            Durum.YABANCI -> throw YardimciYok("Me'haz Yardımcı başka imzalı; doğru dosyayı kur.")
            Durum.HAZIR -> Unit
        }
        dene(c, 5)?.let { return it }
        // Bazı telefonlar kapalı uygulamanın hizmetini başlatmaz; görünmez ekranı açılınca süreç başlar.
        runCatching {
            c.startActivity(Intent().setComponent(ComponentName(AgKoprusu.PAKET, AgKoprusu.UYANDIRMA)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
        }.onFailure { Log.w(ETIKET, "yardımcı uyandırılamadı", it) }
        return dene(c, 8) ?: throw YardimciYok("Me'haz Yardımcı açılamadı; telefon ayarlarında otomatik başlatmasına izin ver.")
    }

    private fun dene(c: Context, saniye: Long): IBinder? {
        birak(c)
        val sonuc = CompletableFuture<IBinder?>()
        val b = object : ServiceConnection {
            override fun onServiceConnected(ad: ComponentName, hizmet: IBinder) {
                ikili = hizmet
                sonuc.complete(hizmet)
            }
            override fun onServiceDisconnected(ad: ComponentName) { ikili = null }
            override fun onBindingDied(ad: ComponentName) { ikili = null; sonuc.complete(null) }
            override fun onNullBinding(ad: ComponentName) { sonuc.complete(null) }
        }
        val niyet = Intent().setComponent(ComponentName(AgKoprusu.PAKET, AgKoprusu.HIZMET))
        val oldu = runCatching { c.bindService(niyet, Context.BIND_AUTO_CREATE, baglanti, b) }.getOrDefault(false)
        bag = b
        val i = if (oldu) runCatching { sonuc.get(saniye, TimeUnit.SECONDS) }.getOrNull() else null
        if (i == null) birak(c)
        return i
    }

    private fun birak(c: Context) {
        bag?.let { runCatching { c.unbindService(it) } }
        bag = null
        ikili = null
    }

    // ---------------------------------------------------------------- istek

    private class Acik(val durum: Int, val boy: Long, val boru: ParcelFileDescriptor?)

    private fun iste(c: Context, is_: Int, adres: String, anahtar: String?, govde: ByteArray?, sure: Int): Acik {
        val app = c.applicationContext
        val hizmet = baglan(app)
        val veri = Parcel.obtain()
        val cevap = Parcel.obtain()
        try {
            veri.writeInterfaceToken(AgKoprusu.TANIM)
            veri.writeInt(is_)
            veri.writeString(adres)
            veri.writeString(anahtar)
            veri.writeByteArray(govde)
            veri.writeInt(sure)
            if (!hizmet.transact(AgKoprusu.ISTEK, veri, cevap, 0)) throw YardimciYok("Me'haz Yardımcı eski; yenisini kur.")
            cevap.readException()
            return Acik(cevap.readInt(), cevap.readLong(), cevap.readTypedObject(ParcelFileDescriptor.CREATOR))
        } catch (e: android.os.RemoteException) {
            throw AgSorunu("Me'haz Yardımcı kapandı.", e)
        } finally {
            veri.recycle()
            cevap.recycle()
        }
    }

    /** Yapay zekâ adresine istek; [govde] null ise model listesi istenir. */
    fun gonder(c: Context, adres: String, anahtar: String, govde: String?, sure: Int): Cevap {
        val g = govde?.toByteArray(Charsets.UTF_8)
        require((g?.size ?: 0) <= AgKoprusu.EN_BUYUK_GOVDE) { "sayfa çok uzun" }
        val a = iste(c, if (g == null) AgKoprusu.MODELLER else AgKoprusu.TERCUME, adres, anahtar, g, sure)
        val boru = a.boru ?: return Cevap(a.durum, "")
        return try {
            boru.use { p ->
                val b = java.io.FileInputStream(p.fileDescriptor).readBytes()
                p.checkError()
                Cevap(a.durum, String(b, Charsets.UTF_8))
            }
        } catch (e: IOException) {
            Cevap(AgKoprusu.AG_YOK, "")
        }
    }

    /** Dosyayı [hedef]e indirir. Yarım inen dosya silinir. [ilerleme]: inen, toplam (bilinmiyorsa null). */
    fun indir(c: Context, adres: String, hedef: File, iptalMi: () -> Boolean, ilerleme: (Long, Long?) -> Unit) {
        val a = iste(c, AgKoprusu.KITAP, adres, null, null, 60_000)
        when {
            a.durum == AgKoprusu.AG_YOK -> throw AgSorunu("İnternet yok.")
            a.durum == AgKoprusu.ZAMAN_ASIMI -> throw AgSorunu("Sunucu cevap vermedi.")
            a.durum == 429 || a.durum >= 500 -> { a.boru?.close(); throw AgSorunu("Sunucu yoğun.") }
            a.durum !in 200..299 || a.boru == null -> { a.boru?.close(); throw IOException("İndirilemedi (${a.durum}).") }
        }
        val toplam = a.boy.takeIf { it > 0 }
        if (toplam != null && toplam + YER_PAYI > (hedef.parentFile?.usableSpace ?: 0)) {
            a.boru!!.close()
            throw IOException("Yer yetmiyor.")
        }
        var tamam = false
        try {
            a.boru!!.use { p ->
                val girdi = java.io.FileInputStream(p.fileDescriptor)
                var inen = 0L
                var son = 0L
                hedef.outputStream().use { o ->
                    val tampon = ByteArray(1 shl 16)
                    while (true) {
                        if (iptalMi()) throw tr.mehaz.app.core.database.kitap.IptalEdildi()
                        val n = girdi.read(tampon)
                        if (n < 0) break
                        o.write(tampon, 0, n)
                        inen += n
                        if (inen - son >= 1 shl 18) { son = inen; ilerleme(inen, toplam) }
                    }
                }
                try { p.checkError() } catch (e: IOException) { throw AgSorunu("Bağlantı koptu.", e) }
                if (toplam != null && inen != toplam) throw AgSorunu("Bağlantı koptu.")
            }
            tamam = true
        } finally {
            if (!tamam) hedef.delete()
        }
    }

    private const val YER_PAYI = 50L * 1024 * 1024
    private const val ETIKET = "MehazYardimciBag"
}
