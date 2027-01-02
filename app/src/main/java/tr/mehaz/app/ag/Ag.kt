package tr.mehaz.app.ag

import tr.mehaz.app.core.database.kitap.IptalEdildi
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI

/**
 * Uygulamanın internete çıkan tek yeri (K100, K106). Dört iş yapar: [Is.DOSYA] Hugging Face'teki bir depodan kitap ya da model
 * indirir, [Is.BILGI] aynı sitenin listesini okur, [Is.MODELLER] ve [Is.SOHBET] kullanıcının girdiği yapay zekâ adresine gider.
 * Başka adres [izinli]'den geçmez; Hugging Face'e hiçbir şey yazılmaz. Başka dosyada ağ kodu yazılmaz (`AgTest` denetler).
 * İşlevler bekletir: ana iş parçacığında çağrılmaz.
 */
object Ag {
    enum class Is { DOSYA, BILGI, MODELLER, SOHBET }

    /** HTTP durumu yerine dönen sonuçlar. */
    const val AG_YOK = -1
    const val ZAMAN_ASIMI = -2
    const val IZINSIZ = -3
    /** İnternet var gibi ama sunucuya ulaşılamadı ya da bağlantı koptu. */
    const val KOPTU = -4

    const val HF = "huggingface.co"
    private val DOSYA_YOLU = Regex("^/(datasets/)?[\\w.-]+/[\\w.-]+/resolve/[\\w.-]+/.+")
    private val BILGI_YOLU = Regex("^/api/(whoami-v2|datasets|models)(/.*)?$")

    private const val EN_BUYUK_GOVDE = 800_000
    private const val EN_BUYUK_CEVAP = 4 * 1024 * 1024
    private const val BAGLANMA_MS = 10_000
    private const val INDIRME_MS = 60_000
    private const val BILGI_MS = 30_000
    private val SONRAKI = Regex("<([^>]+)>;\\s*rel=\"next\"")
    private const val YER_PAYI = 50L * 1024 * 1024

    /** Kopan istek bu aralarla yeniden gönderilir (ms). */
    private val ARALAR = longArrayOf(400, 1500)

    /** [durum]: HTTP durumu ya da [AG_YOK], [KOPTU], [ZAMAN_ASIMI], [IZINSIZ]. [sonraki]: listenin devamının adresi. */
    class Cevap(val durum: Int, val metin: String, val sonraki: String? = null)

    /** Bağlantı düzelince aynı iş yeniden denenebilir. [bekle]: sunucunun istediği süre (sn). */
    class AgSorunu(mesaj: String, neden: Throwable? = null, val bekle: Int = 0) : IOException(mesaj, neden)

    /** Sunucu dosyayı vermedi (yok, izin yok). */
    class Verilmedi(val durum: Int) : IOException("İndirilemedi ($durum).")

    /** [Is.DOSYA] şu anki ağda yapılabilir mi ([YalnizWifi]); uygulama açılırken kurulur. */
    @Volatile var dosyaIzni: () -> Boolean = { true }
    private fun agaBak() { if (!dosyaIzni()) throw AgSorunu("Wi-Fi yok.") }

    fun izinli(i: Is, adres: String): Boolean {
        val u = runCatching { URI(adres) }.getOrNull() ?: return false
        if (u.scheme != "https" || u.host.isNullOrEmpty() || u.userInfo != null) return false
        return when (i) {
            Is.DOSYA -> u.host == HF && u.port == -1 && DOSYA_YOLU.matches(u.path.orEmpty()) && u.normalize() == u
            Is.BILGI -> u.host == HF && u.port == -1 && BILGI_YOLU.matches(u.path.orEmpty()) && u.normalize() == u
            Is.MODELLER -> u.path.orEmpty().endsWith("/models")
            Is.SOHBET -> u.path.orEmpty().let { it.endsWith("/chat/completions") || it.endsWith("/messages") }
        }
    }

    private fun ac(adres: String, sure: Int): HttpURLConnection =
        (URI(adres).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = minOf(sure, BAGLANMA_MS)
            readTimeout = sure
            useCaches = false
            // Anahtar yalnız girildiği adrese gider; yönlendirme kendiliğinden izlenmez ([indir] anahtarsız izler).
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "kitap-okuyucu")
        }

    /** Yapay zekâ adresine istek; [govde] null ise model listesi istenir. */
    fun gonder(adres: String, basliklar: Map<String, String>, govde: String?, sure: Int): Cevap {
        val i = if (govde == null) Is.MODELLER else Is.SOHBET
        if (!izinli(i, adres)) return Cevap(IZINSIZ, "")
        val g = govde?.toByteArray(Charsets.UTF_8)
        require((g?.size ?: 0) <= EN_BUYUK_GOVDE) { "istek çok uzun" }
        val son = System.nanoTime() + sure * 1_000_000L
        return tekrarla(ARALAR) { bir(adres, basliklar, g, sure, son) }
    }

    /** Hugging Face'in listesi: depodaki kitaplar, modeller. */
    fun bilgi(adres: String, anahtar: String = "", sure: Int = BILGI_MS): Cevap {
        if (!izinli(Is.BILGI, adres)) return Cevap(IZINSIZ, "")
        val son = System.nanoTime() + sure * 1_000_000L
        return tekrarla(ARALAR) { bir(adres, if (anahtar.isEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $anahtar"), null, sure, son) }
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

    private fun bir(adres: String, basliklar: Map<String, String>, g: ByteArray?, sure: Int, son: Long): Cevap {
        var b: HttpURLConnection? = null
        var baglandi = false
        return try {
            b = ac(adres, sure)
            // Her istek yeni bağlantı açar: telefonun sakladığı eski bağlantıyı sunucu kapatmış olabilir, o da "internet yok" sanılıyordu.
            b.setRequestProperty("Connection", "close")
            for ((ad, deger) in basliklar) b.setRequestProperty(ad, deger)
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
            Cevap(durum, String(metin, Charsets.UTF_8), b.getHeaderField("Link")?.let { SONRAKI.find(it)?.groupValues?.get(1) })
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

    private val SHA256 = Regex("[0-9a-f]{64}")
    private const val EN_COK_YONLENDIRME = 5

    /** İnen dosyanın sunucudaki kimliği; yarım dosya ancak aynı kimlikle sürdürülür. */
    private fun iz(hedef: File) = File(hedef.path + ".iz")

    /**
     * Dosyayı [hedef]e indirir. Yarım inen dosya kalır, aynı dosya yeniden istenince kaldığı yerden sürer. [anahtar] yalnız
     * Hugging Face'e gider, dosyanın durduğu sunucuya gitmez. [ilerleme]: inen, toplam (bilinmiyorsa null).
     * Sunucu dosyanın SHA-256 özetini verdiyse o döner.
     */
    fun indir(adres: String, hedef: File, anahtar: String = "", iptalMi: () -> Boolean, ilerleme: (Long, Long?) -> Unit): String? {
        if (!izinli(Is.DOSYA, adres)) throw IOException("İndirilemedi.")
        agaBak()
        var bas = if (iz(hedef).isFile) hedef.length() else 0L
        while (true) {
            var b = istek(adres, anahtar, bas)
            try {
                var kimlik = b.getHeaderField("X-Linked-ETag")
                val boy = b.getHeaderField("X-Linked-Size")?.toLongOrNull()
                var kalan = EN_COK_YONLENDIRME
                while (b.responseCode in 300..399) {
                    val yeni = b.getHeaderField("Location")?.let { runCatching { b.url.toURI().resolve(it) }.getOrNull() }
                    if (yeni == null || yeni.scheme != "https" || kalan-- == 0) throw IOException("İndirilemedi.")
                    b.disconnect()
                    b = istek(yeni.toString(), anahtar.takeIf { yeni.host == HF }.orEmpty(), bas)
                    kimlik = kimlik ?: b.getHeaderField("X-Linked-ETag")
                }
                val durum = b.responseCode
                if (durum == 429 || durum >= 500) throw AgSorunu("Sunucu yoğun.", bekle = bekleme(b.getHeaderField("Retry-After"), b.getHeaderField("RateLimit")))
                if (durum !in 200..299 && durum != 416) throw Verilmedi(durum)
                // İstenen yerden sonrası yoksa (416) dosya ya tamamdır ya da sunucuda değişmiştir; bu cevapta dosyanın kimliği yazmaz.
                val bitmis = durum == 416 && (boy ?: b.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull()) == bas
                kimlik = (kimlik ?: b.getHeaderField("ETag").takeIf { durum != 416 })?.removePrefix("W/")?.trim('"')
                if (bitmis && kimlik == null) kimlik = iz(hedef).readText()
                // Yarım dosya başka bir dosyanınsa ya da sunucuda değiştiyse baştan iner.
                if (durum == 416 && !bitmis || bas > 0 && iz(hedef).readText() != kimlik) {
                    if (bas == 0L) throw Verilmedi(durum)
                    hedef.delete()
                    iz(hedef).delete()
                    bas = 0
                    continue
                }
                if (durum != 416) {
                    if (durum != 206) bas = 0
                    val toplam = b.contentLengthLong.takeIf { it >= 0 }?.plus(bas)
                    if (toplam != null && toplam - bas + YER_PAYI > (hedef.absoluteFile.parentFile?.usableSpace ?: 0)) throw IOException("Yer yetmiyor.")
                    if (kimlik != null) iz(hedef).writeText(kimlik) else iz(hedef).delete()
                    var bakilan = bas
                    kaydet(b.inputStream, toplam, hedef, bas, iptalMi) { inen, t ->
                        // İnerken Wi-Fi'den çıkıldıysa ya da ayar açıldıysa durur.
                        if (inen - bakilan >= 1 shl 22) { bakilan = inen; agaBak() }
                        ilerleme(inen, t)
                    }
                }
                iz(hedef).delete()
                return kimlik?.takeIf(SHA256::matches)
            } finally {
                b.disconnect()
            }
        }
    }

    /** Herkese açık dosyanın [bas]'tan başlayan [boy] baytı; bozuk inen modelin yalnız o parçası yenilenir. */
    fun parca(adres: String, bas: Long, boy: Int): ByteArray {
        if (!izinli(Is.DOSYA, adres)) throw IOException("İndirilemedi.")
        agaBak()
        var b = istek(adres, "", bas, bas + boy - 1)
        try {
            var kalan = EN_COK_YONLENDIRME
            while (b.responseCode in 300..399) {
                val yeni = b.getHeaderField("Location")?.let { runCatching { b.url.toURI().resolve(it) }.getOrNull() }
                if (yeni == null || yeni.scheme != "https" || kalan-- == 0) throw IOException("İndirilemedi.")
                b.disconnect()
                b = istek(yeni.toString(), "", bas, bas + boy - 1)
            }
            if (b.responseCode == 429 || b.responseCode >= 500) throw AgSorunu("Sunucu yoğun.", bekle = bekleme(b.getHeaderField("Retry-After"), b.getHeaderField("RateLimit")))
            if (b.responseCode != 206) throw Verilmedi(b.responseCode)
            val veri = try { b.inputStream.use { it.readNBytes(boy) } } catch (e: IOException) { throw AgSorunu("Bağlantı koptu.", e) }
            if (veri.size != boy) throw AgSorunu("Bağlantı koptu.")
            return veri
        } finally {
            b.disconnect()
        }
    }

    /** [son]: istenen son bayt; negatifse dosyanın sonuna kadar. */
    private fun istek(adres: String, anahtar: String, bas: Long, son: Long = -1): HttpURLConnection {
        val b = ac(adres, INDIRME_MS)
        b.setRequestProperty("Accept-Encoding", "identity")
        if (anahtar.isNotEmpty()) b.setRequestProperty("Authorization", "Bearer $anahtar")
        if (bas > 0 || son >= 0) b.setRequestProperty("Range", "bytes=$bas-" + if (son >= 0) "$son" else "")
        try {
            b.responseCode
        } catch (e: IOException) {
            b.disconnect()
            throw AgSorunu(if (e is SocketTimeoutException) "Sunucu cevap vermedi." else if (e is java.net.UnknownHostException) "İnternet yok." else "Bağlantı kurulamadı.", e)
        }
        return b
    }

    /** Sunucunun istediği bekleme (sn): `Retry-After` ya da `RateLimit: "api";r=0;t=91`. */
    internal fun bekleme(sonra: String?, sinir: String?): Int =
        (sonra?.trim()?.toIntOrNull() ?: sinir?.let { Regex(";\\s*t=(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 0).coerceIn(0, 300)

    /** [bas]: dosyada zaten duran bayt. Bağlantı hatası [AgSorunu]'dur; dosyaya yazma hatası (yer bitti) değildir, yeniden denenmez. */
    internal fun kaydet(girdi: InputStream, toplam: Long?, hedef: File, bas: Long, iptalMi: () -> Boolean, ilerleme: (Long, Long?) -> Unit) {
        var inen = bas
        var son = bas
        java.io.FileOutputStream(hedef, bas > 0).use { o ->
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
    }
}
