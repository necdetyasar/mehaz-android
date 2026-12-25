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
import tr.mehaz.app.ezber.EzberDefteri
import tr.mehaz.app.hatirlatma.BildirimSesi
import tr.mehaz.app.hatirlatma.Hatirlatma
import tr.mehaz.app.hatirlatma.HatirlatmaAyari
import tr.mehaz.app.hatirlatma.HatirlatmaPlani
import tr.mehaz.app.hatirlatma.MimHatirlatma
import tr.mehaz.app.hatirlatma.SozHatirlatma
import tr.mehaz.app.mim.AnlamDizinleyici
import tr.mehaz.app.mim.PilTasarrufu
import tr.mehaz.app.mim.SesKurulumu
import tr.mehaz.app.ses.OkumaHizi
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
        return "Mehaz-yedek-${gun(zaman)}-${kapsam.ad}.zip"
    }

    /** Kütüphane veritabanının diskteki boyutu (WAL dahil); tam yedeğin yaklaşık boyutu için. */
    fun veritabaniBoyutu(context: Context): Long {
        val db = context.applicationContext.getDatabasePath(KutuphaneSemasi.DOSYA_ADI)
        return db.length() + File(db.path + "-wal").length()
    }

    internal fun gun(zaman: Long): String = java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.ROOT).format(java.util.Date(zaman))

    /** [sessiz]: haftalık yedek; sonucu ekrana değil çağırana gider (işin iş parçacığında). */
    fun baslat(context: Context, kapsam: YedekKapsami, uri: Uri, hafiza: Boolean = false, sessiz: ((Boolean) -> Unit)? = null) {
        if (calisiyor) return
        if (GeriYuklemeIsi.calisiyor) {
            durum = YedekDurumu.Hata("Geri yükleme sürüyor.")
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
                    throw YedekHatasi("Yer yetmiyor: ${mb(gereken)} MB gerekir, ${mb(app.cacheDir.usableSpace)} MB var.")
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
                    hafiza = hafiza,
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
                if (okunan != ozet) throw YedekHatasi("Yedek doğrulanamadı; başka klasör dene.")
                basarili = true
                Sistem.olay(app, "YEDEK_ALINDI", mapOf("kb" to zip.length() / 1024, "tam" to if (kapsam == YedekKapsami.TAM) 1L else 0L))
                ana.post { YedekHatirlatma.alindi(app, kapsam) }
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
                yaz(YedekDurumu.Hata("Yedek yazılamadı; verin değişmedi."))
            } catch (e: Exception) {
                Log.e(ETIKET, "Yedek hatası", e)
                Sistem.olay(app, "YEDEK_HATASI")
                yaz(YedekDurumu.Hata("Yedek alınamadı; verin değişmedi."))
            } finally {
                cikti.deleteRecursively()
                calisma.deleteRecursively()
                // Başarısız yedek seçilen yerde yarım dosya olarak kalmasın.
                if (!basarili) {
                    runCatching { DocumentsContract.deleteDocument(app.contentResolver, uri) }
                        .onFailure { Log.w(ETIKET, "Yarım yedek dosyası silinemedi", it) }
                }
                if (sessiz != null) {
                    yaz(YedekDurumu.Bos)
                    sessiz(basarili)
                }
            }
        }
    }

    private fun mb(b: Long) = (b + 1024 * 1024 - 1) / (1024 * 1024)

    private const val ETIKET = "MehazYedek"
}

/**
 * Veritabanı dışındaki uygulama ayarları (görünüm; 3.4.0, K90: hoca günleri ve hatırlatmalar; 3.4.1, K91: Mim'in sesi; 3.5.0, K92: bildirim sesi, pil ve okuma hızı seçimleri), yedekte `veri/ayarlar.json`. Okuyucu
 * ayarları veritabanındadır (`pref`), ayrıca yazılmaz.
 */
object AyarYedegi {
    /** Geri yüklemede artar; ana ekran görünüm ayarlarını yeniden okur. */
    var surum by mutableStateOf(0)
        private set

    /** Yedekteki ayarlar şimdikilerden farklı mı (deneme gösterimi için). */
    fun farkliMi(context: Context, yedekJson: String): Boolean =
        runCatching {
            val y = MiniJson.oku(normalize(yedekJson)) as Map<*, *>
            // Eski yedekte olmayan bölüm değiştirilmez, fark da sayılmaz.
            (MiniJson.oku(json(context)) as Map<*, *>).filterKeys { it in y } != y
        }.getOrDefault(true)

    /** Yalnız tanınan alanlar ve sınırlı değerler alınır; bilinmeyen alan yok sayılır. */
    internal fun normalize(yedekJson: String): String {
        val m = MiniJson.oku(yedekJson) as? Map<*, *> ?: return "{}"
        val g = m["gorunum"] as? Map<*, *>
        val e = m["ezber"] as? Map<*, *>
        val h = m["hatirlatma"] as? Map<*, *>
        val bildirim = ((m["bildirim"] as? Map<*, *>)?.get("ses") as? String)?.takeIf { ad -> BildirimSesi.entries.any { it.ad == ad } }
        val calisma = m["calisma"] as? Map<*, *>
        val ses = ((m["mim"] as? Map<*, *>)?.get("ses") as? Number)?.toInt()?.takeIf { it in 0 until 1000 }
        // K60 (1.19.0): arama geçmişi kalktı; eski yedekteki "arama_gecmisi" alanı yok sayılır.
        return MiniJson.yaz(
            linkedMapOf<String, Any?>(
                "gorunum" to linkedMapOf<String, Any?>(
                    "tema" to (g?.get("tema") as? String)?.takeIf { it.length <= 20 },
                    "cam" to (g?.get("cam") as? Boolean ?: true),
                    // Görev 4.5; eski yedeklerde yok, varsayılan alınır.
                    "olcek" to tr.mehaz.app.YaziOlcegi.gecerli((g?.get("olcek") as? Number)?.toInt()),
                    "hareket" to tr.mehaz.app.HareketAyari.anahtardan(g?.get("hareket") as? String).anahtar,
                    // K72; eski yedeklerde yok, Varsayılan alınır.
                    "yazi_tipi" to tr.mehaz.app.YaziTipi.anahtardan(g?.get("yazi_tipi") as? String).anahtar,
                ),
            ).also { s ->
                if (e != null) s["ezber"] = linkedMapOf<String, Any?>("hoca" to sayilar(e["hoca"]).filter { it in 1..7 }.distinct().sorted())
                if (ses != null) s["mim"] = linkedMapOf<String, Any?>("ses" to ses)
                if (bildirim != null) s["bildirim"] = linkedMapOf<String, Any?>("ses" to bildirim)
                if (calisma != null) s["calisma"] = linkedMapOf<String, Any?>(
                    "pil_tasarrufu" to (calisma["pil_tasarrufu"] == true), "tarama_sarjda" to (calisma["tarama_sarjda"] == true),
                    "okuma_hizi" to OkumaHizi.of(calisma["okuma_hizi"] as? String).ad,
                )
                // Mim'e kurdurulan hatırlatmalar (3.8.0, K95).
                if (m["mim_hatirlatma"] is List<*>) s["mim_hatirlatma"] = MimHatirlatma.yaziya(MimHatirlatma.coz(m["mim_hatirlatma"]))
                if (h != null) {
                    val v = HatirlatmaAyari()
                    fun dk(ad: String, yoksa: Int) = (h[ad] as? Number)?.toInt()?.takeIf { it in 0 until 1440 } ?: yoksa
                    s["hatirlatma"] = linkedMapOf<String, Any?>(
                        "acik" to (h["acik"] as? Boolean ?: false),
                        "saatler" to sayilar(h["saatler"]).filter { it in 0 until 1440 }.distinct().sorted().take(HatirlatmaPlani.EN_COK).ifEmpty { v.saatler },
                        "sessiz_bas" to dk("sessiz_bas", v.sessizBas), "sessiz_son" to dk("sessiz_son", v.sessizSon),
                        "soz" to (h["soz"] as? Boolean ?: true),
                    )
                }
            },
        )
    }

    private fun sayilar(l: Any?): List<Int> = (l as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toInt() }

    /** Yedekteki ayarları yazar (ana iş parçacığı dışında çağrılabilir; ekran [surum] ile yenilenir). */
    fun uygula(context: Context, yedekJson: String) {
        val m = MiniJson.oku(normalize(yedekJson)) as Map<*, *>
        val g = m["gorunum"] as Map<*, *>
        context.getSharedPreferences("gorunum", Context.MODE_PRIVATE).edit()
            .apply { (g["tema"] as? String)?.let { putString("tema", it) } ?: remove("tema") }
            .putBoolean("cam", g["cam"] as Boolean)
            .putInt(tr.mehaz.app.ArayuzAyari.OLCEK, (g["olcek"] as Number).toInt())
            .putString(tr.mehaz.app.ArayuzAyari.HAREKET, g["hareket"] as String)
            // K72: normalize eski yedekte yoksa "varsayilan" yazar.
            .putString(tr.mehaz.app.ArayuzAyari.YAZI_TIPI, g["yazi_tipi"] as String)
            .commit()
        (m["ezber"] as? Map<*, *>)?.let { EzberDefteri.hocaYaz(context.applicationContext, sayilar(it["hoca"]).toSet()) }
        ((m["mim"] as? Map<*, *>)?.get("ses") as? Number)?.let { SesKurulumu.sesSec(context, it.toInt()) }
        ((m["bildirim"] as? Map<*, *>)?.get("ses") as? String)?.let { BildirimSesi.yaz(context, BildirimSesi.of(it)) }
        (m["calisma"] as? Map<*, *>)?.let {
            PilTasarrufu.sec(context, it["pil_tasarrufu"] as Boolean)
            AnlamDizinleyici.yalnizSarjSec(context, it["tarama_sarjda"] as Boolean)
            OkumaHizi.sec(context, OkumaHizi.of(it["okuma_hizi"] as String))
        }
        (m["mim_hatirlatma"] as? List<*>)?.let { MimHatirlatma.yaz(context, MimHatirlatma.coz(it)) }
        val h = m["hatirlatma"] as? Map<*, *>
        Handler(Looper.getMainLooper()).post {
            if (h != null) {
                val a = HatirlatmaAyari(h["acik"] as Boolean, sayilar(h["saatler"]), (h["sessiz_bas"] as Number).toInt(), (h["sessiz_son"] as Number).toInt())
                Hatirlatma.degistir(context, a)
                SozHatirlatma.degistir(context, h["soz"] as Boolean)
            }
            surum++
        }
    }

    fun json(context: Context): String {
        val g = context.getSharedPreferences("gorunum", Context.MODE_PRIVATE)
        return MiniJson.yaz(
            linkedMapOf<String, Any?>(
                "gorunum" to linkedMapOf(
                    "tema" to g.getString("tema", null),
                    "cam" to g.getBoolean("cam", true),
                    "olcek" to tr.mehaz.app.YaziOlcegi.gecerli(g.getInt(tr.mehaz.app.ArayuzAyari.OLCEK, tr.mehaz.app.YaziOlcegi.VARSAYILAN)),
                    "hareket" to tr.mehaz.app.HareketAyari.anahtardan(g.getString(tr.mehaz.app.ArayuzAyari.HAREKET, null)).anahtar,
                    "yazi_tipi" to tr.mehaz.app.YaziTipi.anahtardan(g.getString(tr.mehaz.app.ArayuzAyari.YAZI_TIPI, null)).anahtar,
                ),
                "ezber" to linkedMapOf("hoca" to EzberDefteri.hocaGunleriOku(context).sorted()),
                "bildirim" to linkedMapOf("ses" to BildirimSesi.secili(context).ad),
                "calisma" to linkedMapOf("pil_tasarrufu" to PilTasarrufu.acik(context), "tarama_sarjda" to AnlamDizinleyici.yalnizSarj(context), "okuma_hizi" to OkumaHizi.secili(context).ad),
                "hatirlatma" to Hatirlatma.oku(context).let { a ->
                    linkedMapOf("acik" to a.acik, "saatler" to a.saatler, "sessiz_bas" to a.sessizBas, "sessiz_son" to a.sessizSon, "soz" to SozHatirlatma.okuAcik(context))
                },
                "mim_hatirlatma" to MimHatirlatma.yaziya(MimHatirlatma.oku(context)),
            ).also { s -> SesKurulumu.kayitliSes(context)?.let { s["mim"] = linkedMapOf("ses" to it) } },
        )
    }
}
