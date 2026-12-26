package tr.mehaz.yardimci

import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.util.Log
import tr.mehaz.app.core.ag.AgKoprusu
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.Executors

/**
 * Me'haz'ın ağ işleri (K99). İstek: iş, adres, anahtar, gövde, süre. Cevap: HTTP durumu (ya da [AgKoprusu] kodu),
 * boy (bilinmiyorsa -1) ve cevabın aktığı boru. Hiçbir şey diske ya da günlüğe yazılmaz.
 */
class AgHizmeti : Service() {
    private val akiticilar = Executors.newCachedThreadPool()

    override fun onBind(intent: Intent?): IBinder = kopru

    override fun onDestroy() {
        akiticilar.shutdown()
        super.onDestroy()
    }

    /** Çağıran Me'haz'ın kendisi ve aynı anahtarla imzalı mı. */
    private fun mehazMi(uid: Int): Boolean {
        val pm = packageManager
        return pm.getPackagesForUid(uid)?.contentEquals(arrayOf(AgKoprusu.MEHAZ)) == true &&
            pm.checkSignatures(uid, android.os.Process.myUid()) == PackageManager.SIGNATURE_MATCH
    }

    private val kopru = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != AgKoprusu.ISTEK) return super.onTransact(code, data, reply, flags)
            data.enforceInterface(AgKoprusu.TANIM)
            if (!mehazMi(getCallingUid())) throw SecurityException("yalnız Me'haz")
            val is_ = data.readInt()
            val adres = data.readString().orEmpty()
            val anahtar = data.readString()
            val govde = data.createByteArray()
            val sure = data.readInt().coerceIn(1_000, 180_000)
            val c = if (AgKoprusu.izinli(is_, adres)) istek(is_, adres, anahtar, govde, sure) else Cevap(AgKoprusu.IZINSIZ)
            reply ?: return true
            reply.writeNoException()
            reply.writeInt(c.durum)
            reply.writeLong(c.boy)
            reply.writeTypedObject(c.boru, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE)
            return true
        }
    }

    private class Cevap(val durum: Int, val boy: Long = -1, val boru: ParcelFileDescriptor? = null)

    private fun istek(is_: Int, adres: String, anahtar: String?, govde: ByteArray?, sure: Int): Cevap {
        var b: HttpURLConnection? = null
        return try {
            b = URI(adres).toURL().openConnection() as HttpURLConnection
            b.connectTimeout = minOf(sure, 15_000)
            b.readTimeout = sure
            b.useCaches = false
            // Anahtar yalnız kullanıcının yazdığı adrese gider; yönlendirme izlenmez. Kitap dosyası depodan yönlendirilir.
            b.instanceFollowRedirects = is_ == AgKoprusu.KITAP
            b.setRequestProperty("User-Agent", "kitap-okuyucu")
            if (is_ == AgKoprusu.KITAP) {
                b.setRequestProperty("Accept-Encoding", "identity")
            } else if (!anahtar.isNullOrEmpty()) {
                b.setRequestProperty("Authorization", "Bearer $anahtar")
            }
            if (is_ == AgKoprusu.TERCUME) {
                b.requestMethod = "POST"
                b.doOutput = true
                b.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val g = govde ?: ByteArray(0)
                b.setFixedLengthStreamingMode(g.size)
                b.outputStream.use { it.write(g) }
            }
            val durum = b.responseCode
            val girdi: InputStream? = if (durum in 200..299) b.inputStream else b.errorStream
            if (girdi == null) {
                b.disconnect()
                return Cevap(durum)
            }
            val (oku, yaz) = ParcelFileDescriptor.createReliablePipe()
            val bag = b
            val sinir = if (is_ == AgKoprusu.KITAP) Long.MAX_VALUE else AgKoprusu.EN_BUYUK_CEVAP.toLong()
            akiticilar.execute { akit(girdi, yaz, sinir, bag) }
            Cevap(durum, b.contentLengthLong, oku)
        } catch (e: SocketTimeoutException) {
            b?.disconnect()
            Cevap(AgKoprusu.ZAMAN_ASIMI)
        } catch (e: IOException) {
            Log.w(ETIKET, "bağlantı kurulamadı: ${e.javaClass.simpleName}")
            b?.disconnect()
            Cevap(AgKoprusu.AG_YOK)
        }
    }

    /** Okuyan taraf boruyu kapatırsa (vazgeçildi) yazma hata verir ve indirme durur. */
    private fun akit(girdi: InputStream, yaz: ParcelFileDescriptor, sinir: Long, bag: HttpURLConnection) {
        val cikti: OutputStream = java.io.FileOutputStream(yaz.fileDescriptor)
        try {
            val tampon = ByteArray(1 shl 16)
            var toplam = 0L
            while (true) {
                val n = girdi.read(tampon)
                if (n < 0) break
                toplam += n
                if (toplam > sinir) throw IOException("cevap çok büyük")
                cikti.write(tampon, 0, n)
            }
            yaz.close()
        } catch (e: IOException) {
            runCatching { yaz.closeWithError(e.javaClass.simpleName) }
        } finally {
            bag.disconnect()
        }
    }

    private companion object {
        const val ETIKET = "MehazYardimci"
    }
}
