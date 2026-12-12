package tr.mehaz.app.kutuphane

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.BuildConfig
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.kitap.IptalEdildi
import tr.mehaz.app.core.database.yedek.Yedek
import tr.mehaz.app.core.database.yedek.YedekHatasi
import tr.mehaz.app.core.database.yedek.YedekKapsami
import tr.mehaz.app.core.database.yedek.YedekManifesti
import java.io.File
import java.util.concurrent.Executors

/** Yedek al bölümünün durumu (Görev 4.2a). */
sealed interface YedekDurumu {
    data object Bos : YedekDurumu
    data class Calisiyor(val asama: String, val islenen: Long, val toplam: Long) : YedekDurumu
    data class Bitti(val manifest: YedekManifesti, val boyut: Long) : YedekDurumu
    data class Hata(val mesaj: String) : YedekDurumu
    data object Iptal : YedekDurumu
}

/**
 * Yedek alma işi (VERI.md "Yedek"). Okuyucunun bekleyen kaydı önce yazılır; yedek uygulamanın geçici
 * klasöründe hazırlanıp doğrulanır, sonra kullanıcının seçtiği dosyaya kopyalanır ve oradan yeniden okunup
 * özeti karşılaştırılır. Herhangi bir adımda hata/iptal olursa seçilen dosya silinir; yarım yedek kalmaz.
 * Ağ kullanılmaz.
 */
object YedekIsi {
    var durum: YedekDurumu by mutableStateOf(YedekDurumu.Bos)
        private set

    val calisiyor: Boolean get() = durum is YedekDurumu.Calisiyor

    @Volatile private var iptalIstendi = false
    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())

    private fun yaz(d: YedekDurumu) = ana.post { durum = d }

    fun iptal() {
        iptalIstendi = true
    }

    fun sonucuKapat() {
        if (!calisiyor) durum = YedekDurumu.Bos
    }

    /** Önerilen dosya adı: "Mehaz-yedek-2026-12-11-kisisel.zip". */
    fun dosyaAdi(kapsam: YedekKapsami, zaman: Long = System.currentTimeMillis()): String {
        val f = java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.ROOT)
        return "Mehaz-yedek-${f.format(java.util.Date(zaman))}-${kapsam.ad}.zip"
    }

    /** Kütüphane veritabanının diskteki boyutu (WAL dahil); tam yedeğin yaklaşık boyutu için. */
    fun veritabaniBoyutu(context: Context): Long {
        val db = context.applicationContext.getDatabasePath(KutuphaneSemasi.DOSYA_ADI)
        return db.length() + File(db.path + "-wal").length()
    }

    fun baslat(context: Context, kapsam: YedekKapsami, uri: Uri) {
        if (calisiyor) return
        if (GeriYuklemeIsi.calisiyor) {
            durum = YedekDurumu.Hata("Yedekten geri yükleme sürüyor; bitince yeniden deneyin.")
            return
        }
        val app = context.applicationContext
        iptalIstendi = false
        durum = YedekDurumu.Calisiyor("Hazırlanıyor", 0, 0)
        isci.execute {
            val calisma = File(app.cacheDir, "yedek-calisma")
            val cikti = File(app.cacheDir, "yedek-cikti")
            cikti.deleteRecursively()
            val zip = File(cikti, "yedek.zip")
            var basarili = false
            try {
                // Yer: anlık görüntü (+ kişiselde küçültülmüş kopya) ve ZIP; doğrulamada veritabanı bir kez daha açılır.
                val vtBoyutu = veritabaniBoyutu(app)
                val gereken = if (kapsam == YedekKapsami.TAM) vtBoyutu * 3 else vtBoyutu + vtBoyutu / 4 + 20L * 1024 * 1024
                if (app.cacheDir.usableSpace < gereken) {
                    throw YedekHatasi("Telefonda yeterli boş yer yok: yaklaşık ${mb(gereken)} MB gerekir, ${mb(app.cacheDir.usableSpace)} MB var.")
                }
                // Okuyucunun yazılmayı bekleyen kaydı ve son sayfalar yedeğe girsin.
                KutuphaneDeposu.yazici.submit(java.util.concurrent.Callable { KutuphaneDeposu.bekleyenleriYaz(app) }).get()
                val manifest = Yedek.al(
                    kaynak = app.getDatabasePath(KutuphaneSemasi.DOSYA_ADI),
                    kapsam = kapsam,
                    ayarlarJson = AyarYedegi.json(app),
                    uygulama = BuildConfig.VERSION_NAME,
                    calisma = calisma,
                    hedef = zip,
                    iptal = { iptalIstendi },
                ) { i -> yaz(YedekDurumu.Calisiyor(i.asama, i.islenen, i.toplam)) }
                val ozet = zip.inputStream().use { Yedek.ozetle(it, null) }
                // Seçilen yere kopyala, sonra oradan yeniden okuyup karşılaştır.
                yaz(YedekDurumu.Calisiyor("Seçilen yere kaydediliyor", 0, zip.length()))
                val cikis = app.contentResolver.openOutputStream(uri, "wt") ?: throw YedekHatasi("Seçilen dosyaya yazılamadı.")
                cikis.use { o ->
                    zip.inputStream().use { g ->
                        Yedek.ozetle(g, o, { iptalIstendi }) { n -> yaz(YedekDurumu.Calisiyor("Seçilen yere kaydediliyor", n, zip.length())) }
                    }
                }
                yaz(YedekDurumu.Calisiyor("Kaydedilen dosya denetleniyor", 0, zip.length()))
                val okunan = app.contentResolver.openInputStream(uri)?.use { g ->
                    Yedek.ozetle(g, null, { iptalIstendi }) { n -> yaz(YedekDurumu.Calisiyor("Kaydedilen dosya denetleniyor", n, zip.length())) }
                } ?: throw YedekHatasi("Kaydedilen dosya okunamadı.")
                if (okunan != ozet) throw YedekHatasi("Kaydedilen dosya doğrulanamadı (özet tutmuyor). Başka bir klasör deneyin.")
                basarili = true
                Sistem.olay(app, "YEDEK_ALINDI", mapOf("kb" to zip.length() / 1024, "tam" to if (kapsam == YedekKapsami.TAM) 1L else 0L))
                yaz(YedekDurumu.Bitti(manifest, zip.length()))
            } catch (e: IptalEdildi) {
                yaz(YedekDurumu.Iptal)
            } catch (e: YedekHatasi) {
                Log.w(ETIKET, "Yedek alınamadı: ${e.message}")
                Sistem.olay(app, "YEDEK_HATASI")
                yaz(YedekDurumu.Hata(e.message ?: "Yedek alınamadı."))
            } catch (e: java.io.IOException) {
                Log.e(ETIKET, "Yedek: dosya hatası", e)
                Sistem.olay(app, "YEDEK_HATASI")
                yaz(YedekDurumu.Hata("Yedek dosyası yazılamadı (yer kalmamış ya da klasöre yazma izni yok olabilir). Hiçbir veri değişmedi."))
            } catch (e: Exception) {
                Log.e(ETIKET, "Yedek hatası", e)
                Sistem.olay(app, "YEDEK_HATASI")
                yaz(YedekDurumu.Hata("Beklenmeyen bir sorun oldu; yedek alınamadı. Hiçbir veri değişmedi."))
            } finally {
                cikti.deleteRecursively()
                calisma.deleteRecursively()
                // Başarısız yedek seçilen yerde yarım dosya olarak kalmasın.
                if (!basarili) {
                    runCatching { DocumentsContract.deleteDocument(app.contentResolver, uri) }
                        .onFailure { Log.w(ETIKET, "Yarım yedek dosyası silinemedi", it) }
                }
            }
        }
    }

    private fun mb(b: Long) = (b + 1024 * 1024 - 1) / (1024 * 1024)

    private const val ETIKET = "MehazYedek"
}

/**
 * Veritabanı dışındaki uygulama ayarları (görünüm, arama geçmişi), yedekte `veri/ayarlar.json`. Okuyucu
 * ayarları veritabanındadır (`pref`), ayrıca yazılmaz.
 */
object AyarYedegi {
    /** Geri yüklemede artar; ana ekran görünüm ayarlarını yeniden okur. */
    var surum by mutableStateOf(0)
        private set

    /** Yedekteki ayarlar şimdikilerden farklı mı (deneme gösterimi için). */
    fun farkliMi(context: Context, yedekJson: String): Boolean =
        runCatching { MiniJson.oku(json(context)) != MiniJson.oku(normalize(yedekJson)) }.getOrDefault(true)

    /** Yalnız tanınan alanlar ve sınırlı değerler alınır; bilinmeyen alan yok sayılır. */
    private fun normalize(yedekJson: String): String {
        val m = MiniJson.oku(yedekJson) as? Map<*, *> ?: return "{}"
        val g = m["gorunum"] as? Map<*, *>
        val a = m["arama_gecmisi"] as? Map<*, *>
        return MiniJson.yaz(
            linkedMapOf<String, Any?>(
                "gorunum" to linkedMapOf<String, Any?>(
                    "tema" to (g?.get("tema") as? String)?.takeIf { it.length <= 20 },
                    "cam" to (g?.get("cam") as? Boolean ?: true),
                    // Görev 4.5; eski yedeklerde yok, varsayılan alınır.
                    "olcek" to tr.mehaz.app.YaziOlcegi.gecerli((g?.get("olcek") as? Number)?.toInt()),
                    "hareket" to tr.mehaz.app.HareketAyari.anahtardan(g?.get("hareket") as? String).anahtar,
                ),
                "arama_gecmisi" to linkedMapOf<String, Any?>(
                    "acik" to (a?.get("acik") as? Boolean ?: true),
                    "liste" to ((a?.get("liste") as? List<*>)?.filterIsInstance<String>()?.map { it.take(200) }?.take(tr.mehaz.app.AramaGecmisi.EN_COK) ?: emptyList()),
                ),
            ),
        )
    }

    /** Yedekteki ayarları yazar (ana iş parçacığı dışında çağrılabilir; ekran [surum] ile yenilenir). */
    fun uygula(context: Context, yedekJson: String) {
        val m = MiniJson.oku(normalize(yedekJson)) as Map<*, *>
        val g = m["gorunum"] as Map<*, *>
        val a = m["arama_gecmisi"] as Map<*, *>
        context.getSharedPreferences("gorunum", Context.MODE_PRIVATE).edit()
            .apply { (g["tema"] as? String)?.let { putString("tema", it) } ?: remove("tema") }
            .putBoolean("cam", g["cam"] as Boolean)
            .putInt(tr.mehaz.app.ArayuzAyari.OLCEK, (g["olcek"] as Number).toInt())
            .putString(tr.mehaz.app.ArayuzAyari.HAREKET, g["hareket"] as String)
            .commit()
        context.getSharedPreferences("arama", Context.MODE_PRIVATE).edit()
            .putBoolean("gecmis_acik", a["acik"] as Boolean)
            .putString("gecmis", org.json.JSONArray(a["liste"] as List<*>).toString())
            .commit()
        Handler(Looper.getMainLooper()).post {
            tr.mehaz.app.AramaGecmisi.yenidenYukle(context)
            surum++
        }
    }

    fun json(context: Context): String {
        val g = context.getSharedPreferences("gorunum", Context.MODE_PRIVATE)
        val a = context.getSharedPreferences("arama", Context.MODE_PRIVATE)
        val liste = runCatching {
            val j = org.json.JSONArray(a.getString("gecmis", "[]"))
            (0 until j.length()).map { j.getString(it) }
        }.getOrDefault(emptyList())
        return MiniJson.yaz(
            linkedMapOf(
                "gorunum" to linkedMapOf(
                    "tema" to g.getString("tema", null),
                    "cam" to g.getBoolean("cam", true),
                    "olcek" to tr.mehaz.app.YaziOlcegi.gecerli(g.getInt(tr.mehaz.app.ArayuzAyari.OLCEK, tr.mehaz.app.YaziOlcegi.VARSAYILAN)),
                    "hareket" to tr.mehaz.app.HareketAyari.anahtardan(g.getString(tr.mehaz.app.ArayuzAyari.HAREKET, null)).anahtar,
                ),
                "arama_gecmisi" to linkedMapOf("acik" to a.getBoolean("gecmis_acik", true), "liste" to liste),
            ),
        )
    }
}
