package tr.mehaz.app.ag

import tr.mehaz.app.core.database.kitap.IptalEdildi
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI

/**
 * Uygulamanın internete çıkan tek yeri (K100). Üç iş yapar: [Is.KITAP] Şamile arşivinden bir dosya indirir, [Is.MODELLER] ve
 * [Is.SOHBET] kullanıcının girdiği yapay zekâ adresine gider. Başka adres [izinli]'den geçmez; başka dosyada ağ kodu
 * yazılmaz (`AgTest` denetler). İşlevler bekletir: ana iş parçacığında çağrılmaz.
 */
object Ag {
    enum class Is { KITAP, MODELLER, SOHBET }

    /** HTTP durumu yerine dönen sonuçlar. */
    const val AG_YOK = -1
    const val ZAMAN_ASIMI = -2
    const val IZINSIZ = -3
    /** İnternet var gibi ama sunucuya ulaşılamadı ya da bağlantı koptu. */
    const val KOPTU = -4

    /** İndirilebilen tek yer: Şamile veri kümesi. */
    const val KITAP_KOKU = "https://huggingface.co/datasets/AuthenticIlm/Shamela4_Full_DB/resolve/"

    private const val EN_BUYUK_GOVDE = 800_000
    private const val EN_BUYUK_CEVAP = 4 * 1024 * 1024
    private const val BAGLANMA_MS = 10_000
    private const val INDIRME_MS = 60_000
    private const val YER_PAYI = 50L * 1024 * 1024

    /** Kopan istek bu aralarla yeniden gönderilir (ms). */
    private val ARALAR = longArrayOf(400, 1500)

    /** [durum]: HTTP durumu ya da [AG_YOK], [KOPTU], [ZAMAN_ASIMI], [IZINSIZ]. */
    class Cevap(val durum: Int, val metin: String)

    /** Bağlantı düzelince aynı iş yeniden denenebilir. */
    class AgSorunu(mesaj: String, neden: Throwable? = null) : IOException(mesaj, neden)

    fun izinli(i: Is, adres: String): Boolean {
        val u = runCatching { URI(adres) }.getOrNull() ?: return false
        if (u.scheme != "https" || u.host.isNullOrEmpty() || u.userInfo != null) return false
        return when (i) {
            Is.KITAP -> adres.startsWith(KITAP_KOKU) && u.normalize() == u
            Is.MODELLER -> u.path.orEmpty().endsWith("/models")
            Is.SOHBET -> u.path.orEmpty().endsWith("/chat/completions")
        }
    }

    private fun ac(i: Is, adres: String, sure: Int): HttpURLConnection =
        (URI(adres).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = minOf(sure, BAGLANMA_MS)
            readTimeout = sure
            useCaches = false
            // Anahtar yalnız kullanıcının yazdığı adrese gider; yönlendirme izlenmez. Kitap dosyası depodan yönlendirilir.
            instanceFollowRedirects = i == Is.KITAP
            setRequestProperty("User-Agent", "kitap-okuyucu")
        }

    /** Yapay zekâ adresine istek; [govde] null ise model listesi istenir. */
    fun gonder(adres: String, anahtar: String, govde: String?, sure: Int): Cevap {
        val i = if (govde == null) Is.MODELLER else Is.SOHBET
        if (!izinli(i, adres)) return Cevap(IZINSIZ, "")
        val g = govde?.toByteArray(Charsets.UTF_8)
        require((g?.size ?: 0) <= EN_BUYUK_GOVDE) { "istek çok uzun" }
        val son = System.nanoTime() + sure * 1_000_000L
        return tekrarla(ARALAR) { bir(i, adres, anahtar, g, sure, son) }
    }

    /** Kopan bağlantıda [is_] yeniden yapılır; öteki sonuçlar (zaman aşımı dahil) olduğu gibi döner. */
    internal fun tekrarla(aralar: LongArray, is_: () -> Cevap): Cevap {
        for (ara in aralar) {
            val c = is_()
            if (c.durum != AG_YOK && c.durum != KOPTU) return c
            Thread.sleep(ara)
        }
        return is_()
    }

    private fun bir(i: Is, adres: String, anahtar: String, g: ByteArray?, sure: Int, son: Long): Cevap {
        var b: HttpURLConnection? = null
        var baglandi = false
        return try {
            b = ac(i, adres, sure)
            // Her istek yeni bağlantı açar: telefonun sakladığı eski bağlantıyı sunucu kapatmış olabilir, o da "internet yok" sanılıyordu.
            b.setRequestProperty("Connection", "close")
            if (anahtar.isNotEmpty()) b.setRequestProperty("Authorization", "Bearer $anahtar")
            if (g != null) {
                b.requestMethod = "POST"
                b.doOutput = true
                b.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                b.setFixedLengthStreamingMode(g.size)
            }
            b.connect()
            baglandi = true
            if (g != null) {
                b.outputStream.use { it.write(g) }
            }
            val durum = b.responseCode
            val girdi = if (durum in 200..299) b.inputStream else b.errorStream
            val metin = girdi?.use { oku(it, son) } ?: ByteArray(0)
            Cevap(durum, String(metin, Charsets.UTF_8))
        } catch (e: SocketTimeoutException) {
            Cevap(if (baglandi) ZAMAN_ASIMI else KOPTU, "")
        } catch (e: java.net.UnknownHostException) {
            Cevap(AG_YOK, "")
        } catch (e: IOException) {
            Cevap(KOPTU, "")
        } finally {
            b?.disconnect()
        }
    }

    /** Sunucu beklerken boşluk gönderip bağlantıyı açık tutabilir; okuma süresi bu yüzden [son] (nanoTime) anında kesilir. */
    internal fun oku(girdi: InputStream, son: Long): ByteArray {
        val o = java.io.ByteArrayOutputStream()
        val tampon = ByteArray(1 shl 14)
        while (true) {
            val n = girdi.read(tampon)
            if (n < 0) return o.toByteArray()
            o.write(tampon, 0, n)
            if (o.size() > EN_BUYUK_CEVAP) throw IOException("cevap çok büyük")
            if (System.nanoTime() > son) throw SocketTimeoutException()
        }
    }

    /** Dosyayı [hedef]e indirir. Yarım inen dosya silinir. [ilerleme]: inen, toplam (bilinmiyorsa null). */
    fun indir(adres: String, hedef: File, iptalMi: () -> Boolean, ilerleme: (Long, Long?) -> Unit) {
        if (!izinli(Is.KITAP, adres)) throw IOException("İndirilemedi.")
        val b = ac(Is.KITAP, adres, INDIRME_MS)
        try {
            b.setRequestProperty("Accept-Encoding", "identity")
            val durum = try {
                b.responseCode
            } catch (e: SocketTimeoutException) {
                throw AgSorunu("Sunucu cevap vermedi.", e)
            } catch (e: IOException) {
                throw AgSorunu(if (e is java.net.UnknownHostException) "İnternet yok." else "Bağlantı kurulamadı.", e)
            }
            if (durum == 429 || durum >= 500) throw AgSorunu("Sunucu yoğun.")
            if (durum !in 200..299) throw IOException("İndirilemedi ($durum).")
            val toplam = b.contentLengthLong.takeIf { it > 0 }
            if (toplam != null && toplam + YER_PAYI > (hedef.absoluteFile.parentFile?.usableSpace ?: 0)) throw IOException("Yer yetmiyor.")
            kaydet(b.inputStream, toplam, hedef, iptalMi, ilerleme)
        } finally {
            b.disconnect()
        }
    }

    /** Bağlantı hatası [AgSorunu]'dur; dosyaya yazma hatası (yer bitti) değildir, yeniden denenmez. */
    internal fun kaydet(girdi: InputStream, toplam: Long?, hedef: File, iptalMi: () -> Boolean, ilerleme: (Long, Long?) -> Unit) {
        var tamam = false
        try {
            var inen = 0L
            var son = 0L
            hedef.outputStream().use { o ->
                val tampon = ByteArray(1 shl 16)
                while (true) {
                    if (iptalMi()) throw IptalEdildi()
                    val n = try { girdi.read(tampon) } catch (e: IOException) { throw AgSorunu("Bağlantı koptu.", e) }
                    if (n < 0) break
                    o.write(tampon, 0, n)
                    inen += n
                    if (inen - son >= 1 shl 18) { son = inen; ilerleme(inen, toplam) }
                }
            }
            if (toplam != null && inen != toplam) throw AgSorunu("Bağlantı koptu.")
            tamam = true
        } finally {
            if (!tamam) hedef.delete()
        }
    }
}
