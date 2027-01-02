package tr.mehaz.app.kutuphane

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaDizini
import tr.mehaz.app.core.database.sistem.Depolama
import tr.mehaz.app.core.database.sistem.KayitOlayi
import tr.mehaz.app.core.database.sistem.SistemKaydi
import tr.mehaz.app.core.database.sistem.Tanilama
import tr.mehaz.app.core.database.sistem.Temizlik
import java.io.File
import java.util.concurrent.Executors

/**
 * Sistem ekranı ve Depolama kartı (Görev 4.3): cihaz bilgisi, kural tabanlı sorunlar, veritabanı ve dizin
 * denetimi, temizlik, sistem kaydı. Her değer ölçülür; ölçülemeyen gösterilmez. Hiçbir işlem onaysız çalışmaz.
 */
object Sistem {
    data class Cihaz(
        val model: String,
        val android: String,
        val ramToplam: Long,
        val ramBos: Long,
        val diskToplam: Long,
        val diskBos: Long,
        val pil: Int?,
        val pilIsisi: Float?,
    )

    data class DepolamaOzeti(
        val dagilim: Depolama.Dagilim?,
        /** Veritabanının henüz ana dosyaya geçmemiş yazmaları (WAL). */
        val bekleyen: Long,
        val guvenlikKopyalari: Long,
        val gecici: Long,
        val bosYer: Long,
        /** Model dosyaları (Nuqta, telefondaki çeviri modeli) ve saklanan orijinal kitap dosyaları (3.3.1, K86). */
        val modeller: Long,
        val orijinaller: Long,
        val orijinalSayisi: Int,
    ) {
        val kitaplar: Long get() = dagilim?.let { it.kitaplar + it.aramaDizini } ?: 0L
        val diger: Long get() = (dagilim?.let { it.kisisel + it.bos + it.diger } ?: 0L) + bekleyen + guvenlikKopyalari + gecici
        val toplam: Long get() = modeller + kitaplar + orijinaller + diger
    }

    data class Ozet(
        val cihaz: Cihaz,
        val sorunlar: List<Tanilama.Sorun>,
        val kayitlar: List<KayitOlayi>,
        val kategoriler: List<Temizlik.Kategori>,
        val isSuruyor: Boolean,
        val depolama: DepolamaOzeti,
        val semaSurumu: Int,
        val motor: String,
    )

    sealed interface Islem {
        data object Bos : Islem
        data class Suruyor(val yazi: String) : Islem
        data class Bitti(val yazi: String, val basarili: Boolean) : Islem
    }

    var ozet: Ozet? by mutableStateOf(null)
        private set
    var islem: Islem by mutableStateOf(Islem.Bos)
        private set

    /** Menüdeki Sistem satırı için gerçek sorun sayısı (ölçülmediyse 0). */
    val sorunSayisi: Int get() = ozet?.sorunlar?.size ?: 0

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())
    @Volatile private var kayitNesnesi: SistemKaydi? = null

    fun kayit(context: Context): SistemKaydi =
        kayitNesnesi ?: synchronized(this) {
            kayitNesnesi ?: SistemKaydi(File(context.applicationContext.filesDir, "kayit")).also { kayitNesnesi = it }
        }

    /** Olay yazar (arka planda). Yalnız kod defterindeki kodlar ve sayılar; metin yazılmaz. */
    fun olay(context: Context, kod: String, sayilar: Map<String, Long> = emptyMap(), hata: Throwable? = null) {
        val app = context.applicationContext
        // Hatadan yalnız türü ve uygulama kodundaki yeri alınır; iletisi (dosya adı taşıyabilir) alınmaz.
        val iz = hata?.let { SistemKaydi.cokmeIzi(it) }?.takeIf { it.isNotBlank() }
        isci.execute { runCatching { kayit(app).yaz(kod, sayilar, iz) }.onFailure { Log.w(ETIKET, "Kayıt yazılamadı", it) } }
    }

    /**
     * Açılışta: Android'in tuttuğu son kapanma sebeplerinden (donma, yerel kod çökmesi, bellek yetmemesi) henüz
     * kaydedilmeyenler, kendi zamanlarıyla yazılır (3.0.3). Kotlin çökmesini [cokmeyiKaydet] zaten yazar.
     */
    fun kapanmalariKaydet(context: Context) {
        val app = context.applicationContext
        isci.execute {
            runCatching {
                val p = app.getSharedPreferences("sistem", Context.MODE_PRIVATE)
                val son = p.getLong("son_kapanma", 0L)
                val l = app.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(app.packageName, 0, 20)
                for (k in l.filter { it.timestamp > son }.sortedBy { it.timestamp }) {
                    val onde = k.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
                    if (PilKisiti.kesilmeMi(k.reason, k.importance, k.status)) PilKisiti.kesildi(app)
                    val kod = when (k.reason) {
                        ApplicationExitInfo.REASON_ANR -> "UYGULAMA_DONDU"
                        ApplicationExitInfo.REASON_CRASH_NATIVE -> "YEREL_KOD_COKMESI"
                        // Arkada boş dururken bellekten atılması olağandır; yalnız açıkken ya da iş sürerken yazılır.
                        ApplicationExitInfo.REASON_LOW_MEMORY -> if (onde) "BELLEK_BITTI" else null
                        ApplicationExitInfo.REASON_SIGNALED -> if (onde && k.status == 9) "BELLEK_BITTI" else null
                        else -> null
                    } ?: continue
                    kayit(app).yaz(
                        kod,
                        mapOf(
                            "bellek_mb" to maxOf(k.rss, k.pss) / 1024,
                            "onde" to if (k.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) 1L else 0L,
                            "sinyal" to k.status.toLong(),
                        ),
                        zaman = k.timestamp,
                    )
                }
                eskiKopyalariSil(app)
                l.maxOfOrNull { it.timestamp }?.let { p.edit().putLong("son_kapanma", maxOf(it, son)).apply() }
            }.onFailure { Log.w(ETIKET, "Kapanma sebepleri okunamadı", it) }
        }
    }

    /** Bütün kayıtları siler (Hatalar ve kayıtlar › Kayıtları temizle). */
    fun kayitlariTemizle(context: Context) {
        val app = context.applicationContext
        isci.execute {
            runCatching { kayit(app).temizle() }
            ana.post { yenile(app) }
        }
    }

    /** Çökme anında, aynı iş parçacığında (uygulama kapanmadan) yazılır. */
    fun cokmeyiKaydet(context: Context, t: Throwable) {
        runCatching { kayit(context).yaz("YEREL_COKME", iz = SistemKaydi.cokmeIzi(t)) }
    }

    // Deneme gösterimi açıkken de: açılmış yedek geçici klasördedir.
    private fun mesgul(): Boolean = IceAktarma.mesgul || YedekIsi.calisiyor ||
        GeriYuklemeIsi.calisiyor || GeriYuklemeIsi.durum is GeriYuklemeDurumu.Onizleme ||
        KitapSilmeIsi.durum is KitapSilmeIsi.Durum.Siliniyor

    private fun geciciKlasorler(app: Context) = listOf("ice-aktarma", "yedek-calisma", "yedek-cikti", "geri-yukleme").map { File(app.cacheDir, it) }

    private fun temizlik(app: Context) = Temizlik(app.filesDir.parentFile ?: app.filesDir)

    /** İş parçacığında çağrılır. */
    fun eskiKopyalariSil(app: Context) {
        runCatching { temizlik(app).eskiKopyalariSil(File(app.filesDir, "yedek")) }.onFailure { Log.w(ETIKET, "Eski güvenlik kopyaları silinemedi", it) }
    }

    private fun vtDosyasi(app: Context) = app.getDatabasePath(KutuphaneSemasi.DOSYA_ADI)

    private fun bosYer(app: Context) = minOf(app.filesDir.usableSpace, vtDosyasi(app).parentFile?.usableSpace ?: Long.MAX_VALUE)

    /** Bütün ölçümleri yeniler (ekran açılınca ve her işlemden sonra). */
    fun yenile(context: Context) {
        val app = context.applicationContext
        // Ana iş parçacığındaki durumlar burada okunur.
        val dizin = AramaDizinleyici.durum
        val isSuruyor = mesgul()
        isci.execute {
            val o = runCatching { olc(app, dizin, isSuruyor) }.onFailure { Log.e(ETIKET, "Sistem ölçülemedi", it) }.getOrNull()
            ana.post { if (o != null) ozet = o }
        }
    }

    private fun olc(app: Context, dizin: DizinDurumu, isSuruyor: Boolean): Ozet {
        val simdi = System.currentTimeMillis()
        val kayitlar = kayit(app).oku()
        val (cokme, vtSaglam, dizinSaglam) = Tanilama.kayittan(kayitlar, simdi)
        val bos = bosYer(app)
        val sorunlar = Tanilama.tani(
            Tanilama.Olgular(
                bosYer = bos,
                vtSaglam = vtSaglam,
                dizinSaglam = dizinSaglam,
                dizinHatasi = dizin is DizinDurumu.Hata,
                dizinYerYok = dizin is DizinDurumu.YerYok,
                sonCokmeler = cokme,
            ),
            ::mb,
        )
        val t = temizlik(app)
        val kategoriler = t.tara(
            if (isSuruyor) emptyList() else geciciKlasorler(app),
            File(app.filesDir, "yedek"),
            File(app.filesDir, "okuyucu"),
        )
        val dosya = vtDosyasi(app)
        // Ayrı, salt okunur bağlantı: okuyucunun yazmalarını bekletmez.
        val (dagilim, sema) = if (dosya.exists()) {
            runCatching { Veritabani.ac(dosya, salt = true).use { Depolama.dagilim(it) to it.semaSurumu } }
                .onFailure { Log.w(ETIKET, "Dağılım ölçülemedi", it) }
                .getOrDefault(null to 0)
        } else {
            null to 0
        }
        val kopyalar = File(app.filesDir, "yedek").listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }
        val gecici = geciciKlasorler(app).sumOf(::boy)
        val ozgun = runCatching { OzgunDosya.hepsi(app) }.getOrDefault(emptyList())
        return Ozet(
            cihaz = cihaz(app),
            sorunlar = sorunlar,
            kayitlar = kayitlar,
            kategoriler = kategoriler,
            isSuruyor = isSuruyor,
            depolama = DepolamaOzeti(dagilim, File(dosya.path + "-wal").length(), kopyalar, gecici, bos, boy(NuqtaMotoru.klasor(app)) + boy(tr.mehaz.app.yz.TelefonModeli.klasor(app)), ozgun.sumOf { it.boyut }, ozgun.size),
            semaSurumu = sema,
            motor = runCatching { "SQLite ${Veritabani.motorSurumu}" }.getOrDefault("SQLite"),
        )
    }

    private fun boy(d: File): Long = d.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun cihaz(app: Context): Cihaz {
        val am = app.getSystemService(ActivityManager::class.java)
        val bellek = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val disk = StatFs(app.filesDir.path)
        val pil = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val seviye = pil?.let {
            val l = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val o = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (l >= 0 && o > 0) l * 100 / o else null
        }
        val isi = pil?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }?.let { it / 10f }
        return Cihaz(
            model = listOf(Build.MANUFACTURER.replaceFirstChar { it.uppercase() }, Build.MODEL).distinct().joinToString(" "),
            android = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            ramToplam = bellek.totalMem,
            ramBos = bellek.availMem,
            diskToplam = disk.totalBytes,
            diskBos = disk.availableBytes,
            pil = seviye,
            pilIsisi = isi,
        )
    }

    /** Veritabanı ve arama dizini denetimi (onarım yapmaz; sonucu kayda yazar). */
    fun denetle(context: Context) {
        if (islem is Islem.Suruyor) return
        val app = context.applicationContext
        if (mesgul()) {
            islem = Islem.Bitti("Başka bir iş sürüyor; bitince yeniden deneyin.", false)
            return
        }
        islem = Islem.Suruyor("Veritabanı denetleniyor")
        KutuphaneDeposu.yazici.execute {
            val sonuc = try {
                KutuphaneDeposu.bekleyenleriYaz(app)
                val vt = KutuphaneDeposu.vt(app)
                val vtSonuc = vt.sorgu("PRAGMA quick_check") { it.metin(0) }
                val vtTamam = vtSonuc == listOf("ok")
                val dizinTamam = AramaDizini(vt).butunlukDenetle(onar = false)
                val k = kayit(app)
                if (!vtTamam) k.yaz("VT_BUTUNLUK_HATASI")
                if (!dizinTamam) k.yaz("DIZIN_BOZUK")
                if (vtTamam && dizinTamam) k.yaz("VT_DENETLENDI")
                when {
                    vtTamam && dizinTamam -> Islem.Bitti("Veritabanı ve arama dizini sağlam", true)
                    !vtTamam -> Islem.Bitti("Veritabanı denetimi geçmedi. Hemen yedek alın.", false)
                    else -> Islem.Bitti("Arama dizini bozuk; yeniden kurulabilir", false)
                }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Denetim yapılamadı", t)
                Islem.Bitti("Denetim yapılamadı.", false)
            }
            ana.post {
                islem = sonuc
                yenile(app)
            }
        }
    }

    /** Arama dizinini siler ve baştan kurdurur; kitaplara ve notlara dokunmaz. Kullanıcı onayından sonra çağrılır. */
    fun dizinYenidenKur(context: Context) {
        if (islem is Islem.Suruyor) return
        val app = context.applicationContext
        if (mesgul()) {
            islem = Islem.Bitti("Başka bir iş sürüyor; bitince yeniden deneyin.", false)
            return
        }
        islem = Islem.Suruyor("Arama dizini siliniyor")
        KutuphaneDeposu.yazici.execute {
            val sonuc = try {
                val vt = KutuphaneDeposu.vt(app)
                AramaDizini(vt).yenidenKur()
                // Son koşul: dizin boş ve sağlam.
                val bos = vt.tek("SELECT count(*) FROM search_index") { it.int(0) } == 0
                kayit(app).yaz("DIZIN_YENIDEN_KURULDU")
                if (bos) Islem.Bitti("Arama dizini baştan hazırlanıyor", true) else Islem.Bitti("Dizin silinemedi.", false)
            } catch (t: Throwable) {
                Log.e(ETIKET, "Dizin yeniden kurulamadı", t)
                Islem.Bitti("Dizin yeniden kurulamadı; hiçbir şey değişmedi.", false)
            }
            ana.post {
                islem = sonuc
                // Kullanıcı istedi: yalnız kelime dizini, yalnız başarıda (anlam dizinine ve kapıya dokunmaz).
                if ((sonuc as? Islem.Bitti)?.basarili == true) AramaDizinleyici.baslat(app)
                yenile(app)
            }
        }
    }

    /** Seçilen kategorileri temizler. Dosyalar silmeden hemen önce yeniden denetlenir; iş başlarsa durur. */
    fun temizle(context: Context, kimlikler: Set<String>) {
        if (islem is Islem.Suruyor) return
        val app = context.applicationContext
        val kategoriler = ozet?.kategoriler?.filter { it.kimlik in kimlikler }.orEmpty()
        if (kategoriler.isEmpty()) return
        if (mesgul()) {
            islem = Islem.Bitti("Başka bir iş sürüyor; bitince yeniden deneyin.", false)
            return
        }
        islem = Islem.Suruyor("Temizleniyor")
        isci.execute {
            val sonuc = try {
                val s = temizlik(app).temizle(kategoriler) { mesgul() }
                kayit(app).yaz("TEMIZLIK_YAPILDI", mapOf("dosya" to s.silinen.toLong(), "kb" to s.kazanilan / 1024))
                Islem.Bitti(
                    "${mb(s.kazanilan)} yer açıldı" + if (s.atlanan > 0) " (${s.atlanan} dosya kullanımda olduğu için atlandı)" else "",
                    true,
                )
            } catch (t: Throwable) {
                Log.e(ETIKET, "Temizlik yapılamadı", t)
                Islem.Bitti("Temizlik yapılamadı.", false)
            }
            ana.post {
                islem = sonuc
                yenile(app)
            }
        }
    }

    fun islemiKapat() {
        if (islem is Islem.Bitti) islem = Islem.Bos
    }

    /** Kaydı düz metin olarak kullanıcının seçtiği dosyaya yazar. Kayıtta kişisel metin yoktur. */
    fun disaAktar(context: Context, uri: Uri) {
        val app = context.applicationContext
        isci.execute {
            val sonuc = try {
                val bicim = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT)
                val metin = kayit(app).metin { bicim.format(java.util.Date(it)) }
                app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(metin.toByteArray(Charsets.UTF_8)) }
                    ?: error("Dosya açılamadı")
                Islem.Bitti("Kayıt dışa aktarıldı", true)
            } catch (t: Throwable) {
                Log.e(ETIKET, "Kayıt dışa aktarılamadı", t)
                Islem.Bitti("Kayıt dışa aktarılamadı.", false)
            }
            ana.post { islem = sonuc }
        }
    }

    private val TR = java.util.Locale.forLanguageTag("tr")

    fun mb(b: Long): String = when {
        b >= 1L shl 30 -> java.text.DecimalFormat("#,##0.0", java.text.DecimalFormatSymbols(TR)).format(b / 1073741824.0) + " GB"
        b >= 1L shl 20 -> java.text.DecimalFormat("#,##0.0", java.text.DecimalFormatSymbols(TR)).format(b / 1048576.0) + " MB"
        else -> "${java.text.NumberFormat.getIntegerInstance(TR).format((b + 1023) / 1024)} KB"
    }

    private const val ETIKET = "MehazSistem"
}
