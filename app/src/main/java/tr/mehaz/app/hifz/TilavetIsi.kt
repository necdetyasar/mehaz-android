package tr.mehaz.app.hifz

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.domain.hifz.TilavetDosyasi
import tr.mehaz.app.domain.hifz.TilavetPlani
import tr.mehaz.app.domain.hifz.Tilavetler
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

sealed interface TilavetDurumu {
    data object Bos : TilavetDurumu
    data class Calisiyor(val islenen: Int, val toplam: Int) : TilavetDurumu
    data class Bitti(val yazi: String) : TilavetDurumu
    data class Hata(val mesaj: String) : TilavetDurumu
}

/**
 * Hıfz › Tilavet (Görev 5.2): kullanıcının seçtiği ayet ses dosyalarını uygulama alanına kopyalar ve `hifz.db`'ye
 * kaydeder; kârî listesi, seçili kârî ve oynatma ayarları. Ses dosyaları depoya ve yedeğe girmez, telefonda kalır.
 */
object TilavetIsi {
    var durum: TilavetDurumu by mutableStateOf(TilavetDurumu.Bos)
        private set

    var kariler: List<Tilavetler.Kari> by mutableStateOf(emptyList())
        private set

    /** Seçili kârî (oynatıcı onun seslerini çalar); yoksa ilk kârî. */
    var kari: String? by mutableStateOf(null)
        private set

    var ayar: TilavetPlani.Ayar by mutableStateOf(TilavetPlani.Ayar())
        private set

    /** Kayıtlar değişince artar; ekran ses listesini yeniden okur. */
    var surum: Int by mutableStateOf(0)
        private set

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())

    private fun prefs(c: Context) = c.getSharedPreferences("hifz_tilavet", Context.MODE_PRIVATE)

    /** Ayarları ve kârî listesini okur. */
    fun yenile(context: Context) {
        val app = context.applicationContext
        val p = prefs(app)
        ayar = runCatching {
            TilavetPlani.Ayar(p.getInt("tekrar", 1), p.getInt("duraklama", 0), p.getBoolean("dongu", false), p.getFloat("hiz", 1f))
        }.getOrDefault(TilavetPlani.Ayar())
        isci.execute {
            val l = runCatching { Tilavetler(KuranMetniIsi.vt(app)).kariler() }
                .onFailure { Log.e(ETIKET, "Kârî listesi okunamadı", it) }
                .getOrDefault(emptyList())
            ana.post {
                kariler = l
                val kayitli = p.getString("kari", null)
                kari = l.firstOrNull { it.ad == kayitli }?.ad ?: l.firstOrNull()?.ad
                surum++
            }
        }
    }

    fun ayarYap(context: Context, yeni: TilavetPlani.Ayar) {
        ayar = yeni
        prefs(context).edit()
            .putInt("tekrar", yeni.tekrar).putInt("duraklama", yeni.duraklamaSn)
            .putBoolean("dongu", yeni.dongu).putFloat("hiz", yeni.hiz)
            .apply()
    }

    fun kariSec(context: Context, ad: String) {
        kari = ad
        prefs(context).edit().putString("kari", ad).apply()
        surum++
    }

    /** Kârînin [aralik] içindeki dosyaları: sıra → mutlak yol (dosyası kaybolmuş olanlar düşer). Arka planda çağrılır. */
    fun dosyalar(context: Context, kari: String, aralik: IntRange): Map<Int, String> {
        val app = context.applicationContext
        return Tilavetler(KuranMetniIsi.vt(app)).dosyalar(kari, aralik)
            .mapValues { File(app.filesDir, it.value) }
            .filterValues { it.isFile }
            .mapValues { it.value.absolutePath }
    }

    /** Dosya seçiciden gelen dosyalar. */
    fun dosyalariEkle(context: Context, uriler: List<Uri>, kariAdi: String) {
        val app = context.applicationContext
        baslat(app, kariAdi) { uriler.map { it to (ad(app, it) ?: "") } }
    }

    /** Klasör seçiciden gelen klasör (iki alt klasöre kadar). */
    fun klasoruEkle(context: Context, agac: Uri, kariAdi: String) {
        val app = context.applicationContext
        baslat(app, kariAdi) { agacDosyalari(app, agac) }
    }

    private fun baslat(app: Context, kariAdi: String, kaynak: () -> List<Pair<Uri, String>>) {
        if (durum is TilavetDurumu.Calisiyor) return
        val kari = Tilavetler.adiDuzenle(kariAdi)
        durum = TilavetDurumu.Calisiyor(0, 0)
        isci.execute {
            val sonuc = try {
                ekle(app, kari, kaynak())
            } catch (t: Throwable) {
                Log.e(ETIKET, "Tilavet eklenemedi", t)
                TilavetDurumu.Hata("Eklenemedi: ${t.message ?: t.javaClass.simpleName}. Eklenmiş dosyalar yerinde kalır.")
            }
            val l = runCatching { Tilavetler(KuranMetniIsi.vt(app)).kariler() }.getOrDefault(kariler)
            ana.post {
                durum = sonuc
                kariler = l
                if (sonuc is TilavetDurumu.Bitti && l.any { it.ad == kari }) kariSec(app, kari) else surum++
            }
        }
    }

    private fun ekle(app: Context, kari: String, dosyalar: List<Pair<Uri, String>>): TilavetDurumu {
        if (dosyalar.isEmpty()) return TilavetDurumu.Hata("Seçilen yerde dosya yok.")
        if (dosyalar.size > EN_COK_DOSYA) return TilavetDurumu.Hata("Bir seferde en çok $EN_COK_DOSYA dosya eklenebilir.")
        yarimlariSil(app)
        val t = Tilavetler(KuranMetniIsi.vt(app))
        val taninmayan = ArrayList<String>()
        val sesDegil = ArrayList<String>()
        var eklenen = 0
        var yenilenen = 0
        var yerYok = false
        dosyalar.forEachIndexed { i, (uri, ad) ->
            if (i % 10 == 0) ana.post { durum = TilavetDurumu.Calisiyor(i, dosyalar.size) }
            val a = TilavetDosyasi.coz(ad)
            if (a == null) {
                taninmayan += ad.ifEmpty { "(adsız)" }
                return@forEachIndexed
            }
            val hedef = File(app.filesDir, Tilavetler.goreliYol(kari, a))
            hedef.parentFile?.mkdirs()
            if ((hedef.parentFile ?: app.filesDir).usableSpace < BOS_YER_PAYI) {
                yerYok = true
                return@forEachIndexed
            }
            val gecici = File(hedef.parentFile, hedef.name + ".yaziliyor")
            val kopya = try {
                kopyala(app, uri, gecici)
            } catch (t: Throwable) {
                Log.w(ETIKET, "Kopyalanamadı: $ad", t)
                null
            }
            if (kopya == null) {
                gecici.delete()
                sesDegil += ad
                return@forEachIndexed
            }
            if (!gecici.renameTo(hedef)) {
                gecici.delete()
                throw IllegalStateException("Dosya yazılamadı")
            }
            val e = t.ekle(kari, a, Tilavetler.goreliYol(kari, a), kopya.first, kopya.second, System.currentTimeMillis())
            e.eskiYol?.let { File(app.filesDir, it).delete() }
            if (e.yeni) eklenen++ else yenilenen++
        }
        val satirlar = ArrayList<String>()
        satirlar += "$kari: ${eklenen + yenilenen} ayet sesi eklendi" + (if (yenilenen > 0) " ($yenilenen tanesi öncekinin yerine geçti)." else ".")
        if (taninmayan.isNotEmpty()) satirlar += "Adı tanınmayan ${taninmayan.size} dosya atlandı (ör. ${taninmayan.take(3).joinToString(", ")}). Ad SSSAAA biçiminde olmalı: 002255.mp3 = 2. sure 255. ayet."
        if (sesDegil.isNotEmpty()) satirlar += "Ses dosyası olmayan veya okunamayan ${sesDegil.size} dosya atlandı (ör. ${sesDegil.take(3).joinToString(", ")})."
        if (yerYok) satirlar += "Telefonda yer kalmadığı için bazı dosyalar eklenmedi."
        return if (eklenen + yenilenen == 0) TilavetDurumu.Hata(satirlar.drop(1).joinToString("\n").ifEmpty { "Hiçbir dosya eklenmedi." })
        else TilavetDurumu.Bitti(satirlar.joinToString("\n"))
    }

    /** Biçimi denetleyerek kopyalar; (SHA-256, bayt). Ses değilse veya çok büyükse null. */
    private fun kopyala(app: Context, uri: Uri, hedef: File): Pair<String, Long>? {
        val giris = app.contentResolver.openInputStream(uri) ?: return null
        val ozet = MessageDigest.getInstance("SHA-256")
        var toplam = 0L
        giris.use { g ->
            hedef.outputStream().use { c ->
                val tampon = ByteArray(64 * 1024)
                var ilk = true
                while (true) {
                    val n = g.read(tampon)
                    if (n < 0) break
                    if (ilk) {
                        if (!TilavetDosyasi.sesMi(tampon.copyOf(n))) return null
                        ilk = false
                    }
                    toplam += n
                    if (toplam > TilavetDosyasi.EN_BUYUK_BAYT) return null
                    ozet.update(tampon, 0, n)
                    c.write(tampon, 0, n)
                }
            }
        }
        if (toplam == 0L) return null
        return ozet.digest().joinToString("") { "%02x".format(it) } to toplam
    }

    /** Kârînin bütün seslerini siler (kayıtlar ve dosyalar). */
    fun sil(context: Context, kari: String) {
        val app = context.applicationContext
        if (durum is TilavetDurumu.Calisiyor) return
        // Silinen kârî çalıyorsa önce durur (dosyası silinen ayette hata çıkmasın); başkası çalıyorsa sürer.
        if (TilavetCalar.calanKari == kari) TilavetCalar.durdur()
        isci.execute {
            val sonuc = try {
                val yollar = Tilavetler(KuranMetniIsi.vt(app)).sil(kari)
                yollar.forEach { File(app.filesDir, it).delete() }
                File(app.filesDir, "${Tilavetler.KLASOR}/${Tilavetler.klasor(kari)}").delete()
                TilavetDurumu.Bitti("$kari: ${yollar.size} ses dosyası silindi.")
            } catch (t: Throwable) {
                Log.e(ETIKET, "Silinemedi", t)
                TilavetDurumu.Hata("Silinemedi; hiçbir şey değişmedi.")
            }
            val l = runCatching { Tilavetler(KuranMetniIsi.vt(app)).kariler() }.getOrDefault(kariler)
            ana.post {
                durum = sonuc
                kariler = l
                if (this.kari == kari) this.kari = l.firstOrNull()?.ad
                surum++
            }
        }
    }

    /** Önceki eklemede uygulama kapanırsa kalan yarım (`.yaziliyor`) dosyalar. Kayıtlı dosyalara dokunulmaz. */
    private fun yarimlariSil(app: Context) {
        File(app.filesDir, Tilavetler.KLASOR).walkTopDown().maxDepth(2)
            .filter { it.isFile && it.name.endsWith(".yaziliyor") }
            .forEach { it.delete() }
    }

    fun mesajiKapat() {
        if (durum !is TilavetDurumu.Calisiyor) durum = TilavetDurumu.Bos
    }

    private fun ad(app: Context, uri: Uri): String? =
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun agacDosyalari(app: Context, agac: Uri): List<Pair<Uri, String>> {
        val sonuc = ArrayList<Pair<Uri, String>>()
        fun gez(belge: String, derinlik: Int) {
            val cocuklar = DocumentsContract.buildChildDocumentsUriUsingTree(agac, belge)
            app.contentResolver.query(
                cocuklar,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext() && sonuc.size <= EN_COK_DOSYA) {
                    val id = c.getString(0) ?: continue
                    val ad = c.getString(1) ?: ""
                    if (c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (derinlik < 2) gez(id, derinlik + 1)
                    } else {
                        sonuc += DocumentsContract.buildDocumentUriUsingTree(agac, id) to ad
                    }
                }
            }
        }
        gez(DocumentsContract.getTreeDocumentId(agac), 0)
        return sonuc
    }

    private const val EN_COK_DOSYA = 7000
    private const val BOS_YER_PAYI = 200L * 1024 * 1024
    private const val ETIKET = "TilavetIsi"
}
