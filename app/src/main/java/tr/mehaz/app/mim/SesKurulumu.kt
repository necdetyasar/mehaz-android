package tr.mehaz.app.mim

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.motor.Bz2Girdisi
import tr.mehaz.app.motor.DinlemeModeli
import tr.mehaz.app.motor.EzberModeli
import tr.mehaz.app.motor.ModelHatasi
import tr.mehaz.app.motor.SesDenetimi
import tr.mehaz.app.motor.SesDosyalari
import tr.mehaz.app.motor.SesModeli
import tr.mehaz.app.motor.Tar
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Dinleme ve ses modellerinin eklenmesi (3.4.0, K90): seçilen dosyalar kopyalanır, tek arşiv (.tar.bz2) seçildiyse
 * uygulama açar. Eklenmeden önce denetlenir ve gerçekten çalıştırılır.
 */
internal object SesKurulumu {
    private const val EN_BUYUK = 3L * 1024 * 1024 * 1024
    private const val CEKIRDEK = 3

    fun kur(c: Context, rol: ModelRolu, uriler: List<Uri>, kok: File, adim: (String, Float?) -> Unit): ModelKaydi {
        kok.mkdirs()
        val secilen = uriler.map { u ->
            c.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst()) Triple(u, it.getString(0) ?: "dosya", if (it.isNull(1)) 0L else it.getLong(1)) else null
            } ?: Triple(u, "dosya", 0L)
        }
        val toplam = secilen.sumOf { it.third }
        // Arşiv açılınca büyür (en çok iki katı sayılır).
        if (kok.usableSpace < toplam * 2 + Modeller.EN_AZ_BOS_YER) throw ModelHatasi("Yer yetmiyor; ${Modeller.boyutYaz(toplam * 2 + Modeller.EN_AZ_BOS_YER)} gerekli.")
        val gecici = File(kok, "ses-ekleniyor.tmp").apply { deleteRecursively(); mkdirs() }
        try {
            val ozetler = LinkedHashMap<String, String>()
            var okunan = 0L
            var son = 0L
            var yazilan = 0L
            var arsiv: String? = null
            for ((uri, ad, _) in secilen) (c.contentResolver.openInputStream(uri) ?: throw ModelHatasi("Dosya açılamadı.")).use { ham ->
                val g = Sayan(ham.buffered(1 shl 16)) { n ->
                    okunan += n
                    if (okunan - son > (4L shl 20)) { son = okunan; adim(if (arsiv != null) "Açılıyor" else "Dosyalar kopyalanıyor", if (toplam > 0) (okunan.toFloat() / toplam).coerceAtMost(1f) else null) }
                }
                fun yaz(dosya: String, icerik: InputStream) {
                    val yer = File(gecici, dosya.substringAfterLast('/'))
                    val md = MessageDigest.getInstance("SHA-256")
                    yer.outputStream().use { o ->
                        val t = ByteArray(1 shl 16)
                        while (true) {
                            val n = icerik.read(t)
                            if (n < 0) break
                            yazilan += n
                            if (yazilan > EN_BUYUK) throw ModelHatasi("Dosya çok büyük.")
                            md.update(t, 0, n)
                            o.write(t, 0, n)
                        }
                    }
                    ozetler[yer.name] = md.digest().joinToString("") { "%02x".format(it) }
                }
                if (ad.lowercase().let { it.endsWith(".bz2") || it.endsWith(".tbz2") }) {
                    arsiv = ad
                    adim("Açılıyor", 0f)
                    try {
                        Tar.gez(Bz2Girdisi(g)) { dosya, _, icerik -> if (gerekli(dosya)) yaz(dosya, icerik) }
                    } catch (e: java.io.IOException) {
                        throw ModelHatasi("Arşiv açılamadı: dosya yarım ya da bozuk. Yeniden indir.")
                    }
                } else yaz(ad, g)
            }
            val adlar = when (rol) {
                ModelRolu.SES -> SesDenetimi.ses(ozetler.keys)
                ModelRolu.EZBER -> SesDenetimi.ezber(ozetler.keys)
                else -> SesDenetimi.dinleme(ozetler.keys)
            }
            gecici.listFiles().orEmpty().filter { it.name !in adlar }.forEach { it.delete() }
            // Kimlik içerikten gelir; dosya adı değişse de aynı modeldir.
            val id = MessageDigest.getInstance("SHA-256").digest(adlar.joinToString("") { ozetler.getValue(it) }.toByteArray()).joinToString("") { "%02x".format(it) }
            Modeller.liste.orEmpty().firstOrNull { it.id == id && it.rol == rol }?.let { throw ModelHatasi("Bu model zaten ekli.") }
            adim("Model deneniyor", null)
            val hedef = File(kok, id).apply { deleteRecursively() }
            if (!gecici.renameTo(hedef)) throw ModelHatasi("Dosya yerine konamadı.")
            try {
                val dosyalar = adlar.map { File(hedef, it) }
                val cokDilli = dene(rol, dosyalar)
                val (ad, not) = tanit(c, id, rol, arsiv)
                return ModelKaydi(
                    id, rol, ad, arsiv ?: adlar.first(), dosyalar.sumOf { it.length() }, "onnx", not, if (cokDilli) 1 else 0, ModelTarifi(), dosyalar = dosyalar.map { it.name to it.length() },
                ).also { Modeller.yaz(hedef, it) }
            } catch (t: Throwable) {
                hedef.deleteRecursively()
                throw t
            }
        } finally {
            gecici.deleteRecursively()
        }
    }

    private fun gerekli(ad: String): Boolean = ad.lowercase().let { it.endsWith(".onnx") || it.endsWith(".bin") || it == "tokens.txt" || it == "tts.json" }

    /** Dönen: model çok dilli mi (dil ayrıca söylenir). */
    private fun dene(rol: ModelRolu, f: List<File>): Boolean {
        if (rol == ModelRolu.SES) {
            var ornek = 0
            (ac(rol, f, 0) as SesModeli).use { m -> m.oku("Merhaba.", "tr", 0) { ornek += it.size; true } }
            if (ornek < 4000) throw ModelHatasi("Model ses üretmedi.")
            return false
        }
        if (rol == ModelRolu.EZBER) {
            SesDenetimi.ezberKunyesi(f[0])
            SesDenetimi.harfler(f[1], "ar")
            (ac(rol, f, 0) as EzberModeli).use { it.yaz(FloatArray(DinlemeModeli.HIZ)) }
            return false
        }
        SesDenetimi.encoder(f[0], f[1])
        val cok = SesDenetimi.harfler(f[3], if (rol == ModelRolu.ARAPCA_DINLEME) "ar" else "tr")
        (ac(rol, f, if (cok) 1 else 0) as DinlemeModeli).use { m -> m.basla().use { it.ver(FloatArray(DinlemeModeli.HIZ)); it.bitir() } }
        return cok
    }

    /** [boyut]: çok dilli dinleme modelinde 1 ([ModelKaydi.boyut]). */
    fun ac(rol: ModelRolu, f: List<File>, boyut: Int): AutoCloseable =
        if (rol == ModelRolu.SES) SesModeli.ac(SesDosyalari(f[0], f[1], f[2], f[3], f[4], f[5], f[6]), CEKIRDEK)
        else if (rol == ModelRolu.EZBER) EzberModeli.ac(f[0], f[1], CEKIRDEK)
        else DinlemeModeli.ac(f[0], f[1], f[2], f[3], if (boyut == 1) (if (rol == ModelRolu.ARAPCA_DINLEME) "ar" else "tr") else null, CEKIRDEK)

    /** Görünen ad ve gösterilmesi gereken yazı: bilinen model içeriğinden tanınır, öbürü arşivinin adını alır. */
    private fun tanit(c: Context, id: String, rol: ModelRolu, arsiv: String?): Pair<String, String> {
        bilinen(c, id)?.let { return (it["ad"] as String) to (it["yazi"] as? String ?: "") }
        val ad = arsiv?.substringBefore(".tar")?.removePrefix("sherpa-onnx-")?.replace(Regex("-(int8|\\d{4}-\\d{2}-\\d{2}|streaming|asr|tts)"), "")
        return (ad?.takeIf { it.isNotBlank() } ?: rol.ad) to ""
    }

    private class Sayan(private val g: InputStream, private val say: (Int) -> Unit) : InputStream() {
        override fun read(): Int = g.read().also { if (it >= 0) say(1) }
        override fun read(b: ByteArray, off: Int, len: Int): Int = g.read(b, off, len).also { if (it > 0) say(it) }
        override fun close() = g.close()
    }

    private fun bilinen(c: Context, id: String): Map<*, *>? {
        val m = MiniJson.oku(c.assets.open("mim/tarifler.json").use { String(it.readBytes(), Charsets.UTF_8) }) as Map<*, *>
        return (m["sesli"] as? List<*>).orEmpty().map { it as Map<*, *> }.firstOrNull { it["kimlik"] == id }
    }

    /** Modelin seçilebilen sesleri (3.4.1, K91): adlar modelin içindeki sırayladır; tek sesli ya da tanınmayan modelde boştur. */
    class Sesler(val adlar: List<String>, val ilk: Int) {
        /** Kayıtlı numara bu modelde yoksa modelin ilk sesi. */
        fun gecerli(kayitli: Int?): Int = kayitli?.takeIf { it in adlar.indices } ?: ilk
    }

    fun sesler(c: Context, id: String): Sesler = sesler(bilinen(c, id))

    internal fun sesler(tarif: Map<*, *>?): Sesler =
        Sesler((tarif?.get("sesler") as? List<*>).orEmpty().filterIsInstance<String>(), (tarif?.get("ilk") as? Number)?.toInt() ?: 0)

    private fun ayar(c: Context) = c.applicationContext.getSharedPreferences("mim", Context.MODE_PRIVATE)

    /** Kullanıcının seçtiği ses; hiç seçmediyse null. */
    fun kayitliSes(c: Context): Int? = ayar(c).getInt(SES, -1).takeIf { it >= 0 }

    fun sesSec(c: Context, no: Int) = ayar(c).edit().putInt(SES, no).apply()

    private const val SES = "ses"
}
