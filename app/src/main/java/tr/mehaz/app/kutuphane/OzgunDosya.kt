package tr.mehaz.app.kutuphane

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.yedek.Yedek
import tr.mehaz.app.core.database.yedek.YedekManifesti
import java.io.File

/**
 * Eklenen kitapların orijinal dosyaları (K75; 3.0.3, K80 ile bütün türler). Uygulamanın özel klasöründe, dosya özetiyle
 * adlandırılır: `<özet>.<uzantı>`, fotoğraflar `<özet>.foto/` klasöründe sırayla; `<özet>.json` dosyanın adı ve kitabı
 * silindiyse kitabın adıdır. Veritabanına girmez; tam yedeğe girer (4.3.0, K106). Kitap silinince kendiliğinden silinmez: kullanıcı silme
 * penceresinde ya da Ayarlar › Depolama › Orijinaller'den siler. Silinen dosya, aynısı yeniden seçilince bağlanır.
 */
object OzgunDosya {
    private const val ETIKET = "MehazOzgunDosya"
    private const val FOTO = "foto"
    private val OZET = Regex("[0-9a-f]{64}")
    private val UZANTI = Regex("[a-z0-9]{1,10}")

    enum class Sonuc { SAKLANDI, ZATEN, OLMADI }

    /** Saklanan bir orijinal. [fotograf] ise [dosyalar] sayfa sırasıyla fotoğraflardır, değilse tek dosyadır. */
    class Oge(val sha: String, val dosyalar: List<File>, val fotograf: Boolean, val ad: String?, val silinenBaslik: String?, val silinenDal: String?, val samile: Int? = null) {
        val boyut: Long get() = dosyalar.sumOf { it.length() }
        val uzanti: String get() = if (fotograf) "fotoğraf" else dosyalar.first().extension
        val pdf: Boolean get() = !fotograf && uzanti == "pdf"
        /** Sayfa sayfa gösterilebilir (okuyucudaki "Özgün sayfa"). */
        val sayfali: Boolean get() = fotograf || pdf
    }

    private fun klasor(app: Context) = File(app.filesDir, "ozgun")

    private fun bilgiOku(app: Context, sha: String): Map<*, *> =
        runCatching { MiniJson.oku(File(klasor(app), "$sha.json").readText()) as? Map<*, *> }.getOrNull() ?: emptyMap<String, Any?>()

    private fun oge(app: Context, f: File): Oge? {
        val sha = f.name.substringBefore('.')
        if (!OZET.matches(sha)) return null
        val foto = f.isDirectory && f.name == "$sha.$FOTO"
        if (!foto && (!f.isFile || f.extension == "json" || f.extension == "tmp")) return null
        val dosyalar = if (foto) f.listFiles().orEmpty().filter { it.isFile }.sortedBy { it.name } else listOf(f)
        if (dosyalar.isEmpty()) return null
        val b = bilgiOku(app, sha)
        return Oge(sha, dosyalar, foto, b["ad"] as? String, b["baslik"] as? String, b["dal"] as? String, (b["samile"] as? Number)?.toInt())
    }

    fun hepsi(app: Context): List<Oge> = klasor(app).listFiles().orEmpty().mapNotNull { oge(app, it) }.distinctBy { it.sha }

    fun bul(app: Context, sha: String?): Oge? {
        if (sha == null || !OZET.matches(sha)) return null
        return klasor(app).listFiles { f -> f.name.startsWith("$sha.") }.orEmpty().firstNotNullOfOrNull { oge(app, it) }
    }

    /**
     * [kaynaklar] (uygulamanın kendi geçici kopyaları) saklama klasörüne TAŞINIR: ikinci kez yer kaplamaz. Zaten
     * saklıysa dokunmaz. Taşınamaz ve kopyaya yer yetmezse [Sonuc.OLMADI].
     */
    fun sakla(app: Context, sha: String, kaynaklar: List<File>, tur: DosyaTuru, ad: String?): Sonuc {
        if (!OZET.matches(sha) || kaynaklar.isEmpty()) return Sonuc.OLMADI
        val d = klasor(app).apply { mkdirs() }
        // Aynı özet aynı dosyadır; yalnız yarım kalmış (boyu ya da sayısı tutmayan) kopya yenilenir.
        bul(app, sha)?.let { o ->
            if (o.dosyalar.size == kaynaklar.size && o.boyut == kaynaklar.sumOf { it.length() }) return Sonuc.ZATEN
            sil(app, sha)
        }
        val gecici = File(d, "$sha.tmp")
        gecici.deleteRecursively()
        return try {
            val hedef = if (tur == DosyaTuru.GORSEL) {
                gecici.mkdirs()
                kaynaklar.forEachIndexed { i, f -> tasi(f, File(gecici, "%04d".format(java.util.Locale.ROOT, i + 1))) }
                File(d, "$sha.$FOTO")
            } else {
                tasi(kaynaklar.first(), gecici)
                File(d, "$sha." + if (tur == DosyaTuru.PDF) "pdf" else uzanti(ad, tur))
            }
            File(d, "$sha.json").writeText(MiniJson.yaz(linkedMapOf<String, Any?>("ad" to ad)))
            if (!gecici.renameTo(hedef)) throw java.io.IOException("yerine konamadı")
            Sonuc.SAKLANDI
        } catch (e: Exception) {
            Log.w(ETIKET, "Orijinal dosya saklanamadı", e)
            gecici.deleteRecursively()
            File(d, "$sha.json").delete()
            Sonuc.OLMADI
        }
    }

    /** İnen Şamile kitabının saklanan sıkıştırılmış hâli; kitap kaldırılınca durur, internetsiz geri yüklenir (K97). */
    fun samile(app: Context, no: Int): Oge? = hepsi(app).firstOrNull { it.samile == no }

    fun samileSakla(app: Context, sha: String, kaynak: File, no: Int, ad: String): Sonuc {
        if (!OZET.matches(sha)) return Sonuc.OLMADI
        if (bul(app, sha) != null) return Sonuc.ZATEN
        val d = klasor(app).apply { mkdirs() }
        val gecici = File(d, "$sha.tmp")
        return try {
            java.util.zip.GZIPOutputStream(gecici.outputStream(), 1 shl 16).use { o -> kaynak.inputStream().use { it.copyTo(o, 1 shl 16) } }
            File(d, "$sha.json").writeText(MiniJson.yaz(linkedMapOf<String, Any?>("ad" to ad, "samile" to no)))
            if (!gecici.renameTo(File(d, "$sha.gz"))) throw java.io.IOException("yerine konamadı")
            Sonuc.SAKLANDI
        } catch (e: Exception) {
            Log.w(ETIKET, "Şamile dosyası saklanamadı", e)
            gecici.delete()
            File(d, "$sha.json").delete()
            Sonuc.OLMADI
        }
    }

    private fun tasi(kaynak: File, hedef: File) {
        if (kaynak.renameTo(hedef)) return
        if ((hedef.parentFile?.usableSpace ?: 0L) < kaynak.length() + 50L * 1024 * 1024) throw java.io.IOException("yer yetmiyor")
        kaynak.copyTo(hedef, overwrite = true)
    }

    private fun uzanti(ad: String?, tur: DosyaTuru): String {
        val u = ad?.substringAfterLast('.', "")?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (UZANTI.matches(u) && u !in setOf("json", "tmp", FOTO, "pdf")) return u
        return when (tur) {
            DosyaTuru.EPUB -> "epub"
            DosyaTuru.DOCX -> "docx"
            DosyaTuru.MD -> "md"
            else -> "txt"
        }
    }

    /** Kitap silindi, orijinali kaldı: listede "Kaldırılanlar" altında adıyla görünsün. */
    fun kitapSilindi(app: Context, sha: String, baslik: String, dal: String?) {
        val o = bul(app, sha) ?: return
        runCatching {
            File(klasor(app), "$sha.json").writeText(MiniJson.yaz(linkedMapOf<String, Any?>("ad" to o.ad, "baslik" to baslik, "dal" to dal, "samile" to o.samile)))
        }.onFailure { Log.w(ETIKET, "Orijinal dosya bilgisi yazılamadı", it) }
    }

    /** Orijinali siler; kitabın metnine, notlara ve aramaya dokunmaz. */
    fun sil(app: Context, sha: String) {
        if (!OZET.matches(sha)) return
        klasor(app).listFiles { f -> f.name.startsWith("$sha.") }.orEmpty().forEach { it.deleteRecursively() }
    }

    /** Tam yedeğe giren dosyalar. */
    fun yedekEkleri(app: Context): List<Yedek.Ek> {
        val k = klasor(app)
        return k.walkTopDown().filter { it.isFile }.map { Yedek.Ek("ozgun/" + it.relativeTo(k).invariantSeparatorsPath, it) }
            .filter { Yedek.ozgunAdi(it.yol) != null }.sortedBy { it.yol }.toList()
    }

    /** Yedekteki orijinallerden telefonda olmayanlar: yedekteki yol → konacağı yer. */
    fun yedektenGelecekler(app: Context, m: YedekManifesti): Map<String, File> {
        val k = klasor(app)
        val var_ = k.list().orEmpty().filter { !it.endsWith(".json") && !it.endsWith(".tmp") }.map { it.substringBefore('.') }.toSet()
        return m.dosyalar.mapNotNull { d -> Yedek.ozgunAdi(d.yol)?.takeIf { it.substringBefore('.') !in var_ }?.let { d.yol to File(k, it) } }.toMap()
    }

    /** Yarım kalan geri yüklemeden sonra: fotoğrafları eksik gelen kitabın klasörü kalmaz (sonra yeniden alınabilsin). */
    fun eksikFotograflariSil(gelecekler: Map<String, File>) {
        gelecekler.values.groupBy { it.parentFile!! }.forEach { (d, l) -> if (d.name.endsWith(".$FOTO") && l.any { !it.exists() }) d.deleteRecursively() }
    }

    private fun mime(uzanti: String): String = when (uzanti) {
        "pdf" -> "application/pdf"
        "epub" -> "application/epub+zip"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        else -> "text/plain"
    }

    /** Tek dosyalı orijinali telefondaki başka uygulamada açar (yalnız bu dosyaya geçici okuma izni). Açılamazsa sebep. */
    fun baskaUygulamadaAc(context: Context, o: Oge, baslik: String): String? {
        if (o.fotograf) return "Fotoğraflar okuyucudaki \"Özgün sayfa\" düğmesiyle açılır."
        val f = o.dosyalar.first()
        val ad = (o.ad ?: "$baslik.${f.extension}").replace(Regex("[/\\\\\\p{Cntrl}]"), " ")
        return try {
            val uri = FileProvider.getUriForFile(context, Kamera.YETKI, f, ad)
            val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime(f.extension)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(i, "Özgün dosyayı aç"))
            null
        } catch (e: android.content.ActivityNotFoundException) {
            "Bu dosyayı açabilecek bir uygulama yok."
        } catch (e: IllegalArgumentException) {
            Log.w(ETIKET, "Orijinal dosya paylaşılamadı", e)
            "Dosya açılamadı."
        }
    }
}
