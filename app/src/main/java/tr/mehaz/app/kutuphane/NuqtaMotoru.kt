package tr.mehaz.app.kutuphane

import android.content.Context
import android.net.Uri
import android.util.Log
import tr.mehaz.app.core.pdf.nuqta.NuqtaBoyut
import tr.mehaz.app.nuqta.Nuqta
import java.io.File
import java.security.MessageDigest

/**
 * OCR ayarları: Ayarlar › Modeller › Okuma. 3.0.2 (K79): "Ne zaman" ayarı kalktı, Nuqta kitap eklerken çalışmaz;
 * 3.0.3 (K80): "Kontrol et" ekranında "Nuqta ile yeniden oku" ile yalnız açık sayfayı okur.
 */
object OcrAyarlari {
    enum class Boy(val ad: String, val aciklama: String, val piksel: Int) {
        HASSAS("Hassas", "En doğru", NuqtaBoyut.HASSAS),
        HIZLI("Hızlı", "İki kat hızlı", NuqtaBoyut.HIZLI),
    }

    private fun p(c: Context) = c.applicationContext.getSharedPreferences("ocr", Context.MODE_PRIVATE)

    fun boy(c: Context): Boy = runCatching { Boy.valueOf(p(c).getString("boy", null) ?: "") }.getOrDefault(Boy.HIZLI)

    /** Pasif yapılan Nuqta çalışmaz, dosyası kalır (3.3.1, K86). */
    fun aktif(c: Context): Boolean = p(c).getBoolean("aktif", true)

    fun aktif(c: Context, a: Boolean) {
        p(c).edit().putBoolean("aktif", a).apply()
        if (!a) NuqtaMotoru.durdur()
    }

    fun boy(c: Context, b: Boy) = p(c).edit().putString("boy", b.name).apply()
}

/**
 * Nuqta model dosyalarının yeri ve açılışı. Dosyalar kullanıcının indirip eklediği GGUF dosyalarıdır (APK'da yok,
 * ağ yok); eklenirken SHA-256 özeti Hugging Face'teki değerle karşılaştırılır, tutmayan dosya alınmaz.
 */
object NuqtaMotoru {
    /** Yerel motorda tek model durur: açma, okuma ve kapatma bir bütün olarak sıraya girer. */
    private val kilit = Any()

    /** Sayfayı okur; [kesildi] true olunca (ve [durdurucu] çağrılınca) bırakır. Açılamazsa null. */
    fun oku(c: Context, g: tr.mehaz.app.core.pdf.GriGoruntu, piksel: Int, kesildi: () -> Boolean, durdurucu: (Durdurulabilir?) -> Unit): Nuqta.Sonuc? =
        synchronized(kilit) {
            if (kesildi() || !OcrAyarlari.aktif(c)) return null
            ac(c)?.use { nq ->
                durdurucu(Durdurulabilir { nq.durdur() })
                calisan = nq
                try {
                    if (kesildi()) null else nq.oku(g, piksel)
                } finally {
                    calisan = null
                    durdurucu(null)
                }
            }
        }

    @Volatile private var calisan: Nuqta? = null

    fun durdur() { calisan?.durdur() }

    private const val ETIKET = "MehazNuqta"

    fun klasor(c: Context) = File(c.filesDir, "nuqta")

    private fun dosya(c: Context, d: Nuqta.Dosya) = File(klasor(c), d.ad)

    /** Kurulu model (Q4 ya da Q8) ve görüntü dosyası; ikisi de yoksa null. */
    fun kurulu(c: Context): Pair<File, File>? {
        val mmproj = dosya(c, Nuqta.Dosya.MMPROJ).takeIf { it.isFile } ?: return null
        val model = listOf(Nuqta.Dosya.Q4, Nuqta.Dosya.Q8).map { dosya(c, it) }.firstOrNull { it.isFile } ?: return null
        return model to mmproj
    }

    fun eksikler(c: Context): List<String> = buildList {
        if (listOf(Nuqta.Dosya.Q4, Nuqta.Dosya.Q8).none { dosya(c, it).isFile }) add(Nuqta.Dosya.Q4.ad)
        if (!dosya(c, Nuqta.Dosya.MMPROJ).isFile) add(Nuqta.Dosya.MMPROJ.ad)
    }

    fun boyut(c: Context): Long = klasor(c).listFiles()?.sumOf { it.length() } ?: 0L

    fun kaldir(c: Context) { klasor(c).deleteRecursively() }

    class EklemeHatasi(mesaj: String) : Exception(mesaj)

    /**
     * Seçilen dosyayı uygulamanın klasörüne kopyalar; kopyalarken özeti hesaplar. Döner: hangi dosya olduğu.
     * [ilerleme] (kopyalanan, toplam bayt).
     */
    fun ekle(c: Context, uri: Uri, ilerleme: (Long, Long) -> Unit): Nuqta.Dosya {
        val k = klasor(c).apply { mkdirs() }
        val toplam = c.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        val tahmin = Nuqta.boyutaGore(toplam)
            ?: throw EklemeHatasi("Bu dosya Nuqta dosyası değil.")
        if (k.usableSpace < toplam + 200L * 1024 * 1024) throw EklemeHatasi("Yer yetmiyor.")
        val gecici = File(k, "${tahmin.ad}.tmp")
        val md = MessageDigest.getInstance("SHA-256")
        try {
            c.contentResolver.openInputStream(uri)?.use { g ->
                gecici.outputStream().use { o ->
                    val t = ByteArray(1 shl 20)
                    var say = 0L
                    while (true) {
                        val n = g.read(t)
                        if (n < 0) break
                        md.update(t, 0, n)
                        o.write(t, 0, n)
                        say += n
                        ilerleme(say, toplam)
                    }
                }
            } ?: throw EklemeHatasi("Dosya açılamadı.")
            val ozet = md.digest().joinToString("") { "%02x".format(it) }
            if (ozet != tahmin.ozet) throw EklemeHatasi("Dosya bozuk; yeniden indir.")
            val hedef = File(k, tahmin.ad)
            hedef.delete()
            if (!gecici.renameTo(hedef)) throw EklemeHatasi("Dosya yerine konamadı.")
            // Q4 ile Q8 birlikte durmasın (ikisi de yüzlerce MB).
            if (tahmin == Nuqta.Dosya.Q4) File(k, Nuqta.Dosya.Q8.ad).delete()
            if (tahmin == Nuqta.Dosya.Q8) File(k, Nuqta.Dosya.Q4.ad).delete()
            return tahmin
        } finally {
            gecici.delete()
        }
    }

    private fun ac(c: Context): Nuqta? {
        val (model, mmproj) = kurulu(c) ?: return null
        return try {
            // Nuqta için bellek açılsın: kullanılmayan Mim modelleri kapanır.
            tr.mehaz.app.mim.Motorlar.bostakileriKapat()
            val isSayisi = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
            Nuqta.ac(model, mmproj, isSayisi, c.applicationInfo.nativeLibraryDir)
        } catch (e: Throwable) {
            Log.e(ETIKET, "Nuqta açılamadı", e)
            null
        }
    }
}
