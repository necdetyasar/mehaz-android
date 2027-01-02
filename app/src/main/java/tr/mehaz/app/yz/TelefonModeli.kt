package tr.mehaz.app.yz

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.ag.Ag
import tr.mehaz.app.boyutYaz
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.arama.Kelimeler
import tr.mehaz.app.core.database.kitap.IptalEdildi
import tr.mehaz.app.kutuphane.IceAktarmaHizmeti
import tr.mehaz.app.nuqta.Ceviri
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** Telefondaki ya da inmekte olan model. [ozet]: dosyanın SHA-256'sı; telefondaki adı da budur. [depo]: Hugging Face deposu, elle eklenende boş. */
data class TelefonDosyasi(val ad: String, val depo: String, val dosya: String, val bayt: Long, val ozet: String, val tamam: Boolean = false) {
    fun yaz(): Map<String, Any?> = mapOf("ad" to ad, "depo" to depo, "dosya" to dosya, "bayt" to bayt, "ozet" to ozet, "tamam" to tamam)

    companion object {
        fun oku(m: Map<*, *>) = TelefonDosyasi(m["ad"] as String, m["depo"] as String, m["dosya"] as String, (m["bayt"] as Number).toLong(), m["ozet"] as String, m["tamam"] == true)
    }
}

/**
 * Telefon modelinin tarifi (`assets/model/telefon.json`); koda model adı yazılmaz. [oneri]: denenmiş model; parçalarının özeti
 * bilindiğinden bozuk inen dosyasının yalnız bozuk yeri yenilenir. [deneme]: yeni modele çevirtilen cümle.
 */
class TelefonTarifi(val oneri: TelefonDosyasi, private val parcaBoyu: Int, private val parcalar: List<String>, private val istem: String, private val diller: Map<String, String>, val deneme: String) {
    /** [dil]: "tr" ya da "ar". */
    fun istem(metin: String, dil: String): String = istem.replace("{dil}", diller.getValue(dil)).replace("{metin}", metin)

    /** [f]'nin önerilen modele uymayan parçaları: başladığı bayt ve boyu. */
    fun bozukParcalar(f: File, ilerleme: (Long) -> Unit): List<Pair<Long, Int>> = f.inputStream().use { g ->
        parcalar.mapIndexedNotNull { i, ozet ->
            val bas = i.toLong() * parcaBoyu
            val boy = minOf(parcaBoyu.toLong(), oneri.bayt - bas).toInt()
            val veri = g.readNBytes(boy)
            ilerleme(bas + veri.size)
            if (onalti(MessageDigest.getInstance("SHA-256").digest(veri)).startsWith(ozet)) null else bas to boy
        }
    }

    companion object {
        fun onalti(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

        @Suppress("UNCHECKED_CAST")
        fun oku(json: String): TelefonTarifi {
            val m = MiniJson.oku(json) as Map<*, *>
            val o = m["oneri"] as Map<*, *>
            return TelefonTarifi(TelefonDosyasi.oku(o), (o["parcaBoyu"] as Number).toInt(), (o["parcalar"] as String).chunked(16), m["istem"] as String, m["diller"] as Map<String, String>, m["deneme"] as String)
        }
    }
}

/**
 * Telefondaki çeviri modelleri (4.1.2, K103; 4.3.0, K106): yapay zekâ sağlayıcılarına ulaşılamayınca Tercüme toplu manayı, Sor
 * sorunun Arapçasını seçili modelden alır. İnternetsiz çalışır. Model Hugging Face'ten iner ya da dosyadan eklenir; indirme
 * duraklatılabilir, başı inince telefonda açılıp açılmadığına bakılır, bitince SHA-256 özeti denetlenir ve bir cümle çevirtilir.
 */
object TelefonModeli {
    /** [kesildi]: olmadı değil, yerine yeni istek geldi. */
    class Olmadi(mesaj: String, val kesildi: Boolean = false) : Exception(mesaj)

    enum class Asama { INIYOR, DENETLENIYOR, DENENIYOR }
    /** Süren iş; sayfadan çıkılsa da sürer. [yapilan]: bayt. */
    data class Suren(val model: TelefonDosyasi, val asama: Asama, val yapilan: Long)

    var suren by mutableStateOf<Suren?>(null)
        private set
    /** Son işin olmama sebebi ve modelin özeti (dosyadan eklemede boş). */
    var hata by mutableStateOf<Pair<String, String>?>(null)
        private set
    /** Liste ya da seçim değişince artar. */
    var surum by mutableIntStateOf(0)
        private set

    private const val ETIKET = "TelefonModeli"
    private const val BAGLAM = 2048
    private const val EN_COK_BELIRTEC = 900
    private const val BOSTA_SN = 180L
    private const val BELLEK_PAYI = 1_500_000_000L
    private const val YER_PAYI = 300_000_000L
    /** Dosyanın bu kadarı inince telefonda açılıp açılmadığına bakılır; sözlüğü büyük modelin başı daha uzundur. */
    private val BAKISLAR = longArrayOf(8L shl 20, 32L shl 20, 128L shl 20)
    /** Kopan indirme bu aralarla yeniden denenir (sn). */
    private val BEKLEMELER = intArrayOf(3, 10, 30, 60, 120)

    private fun ayar(c: Context) = c.getSharedPreferences("telefon-modeli", Context.MODE_PRIVATE)
    fun klasor(c: Context) = File(c.filesDir, "telefon-modeli")
    private fun dosya(c: Context, m: TelefonDosyasi) = File(klasor(c), "${m.ozet}.gguf")
    private fun yarim(c: Context, m: TelefonDosyasi) = File(klasor(c), "${m.ozet}.tmp")

    @Volatile private var tarif: TelefonTarifi? = null
    fun tarif(c: Context): TelefonTarifi =
        tarif ?: c.assets.open("model/telefon.json").use { TelefonTarifi.oku(it.readBytes().decodeToString()) }.also { tarif = it }

    // ------------------------------------------------------------ liste ve seçim

    @Synchronized fun liste(c: Context): List<TelefonDosyasi> {
        val j = ayar(c).getString("modeller", null) ?: return eskisi(c)
        return runCatching { (MiniJson.oku(j) as List<*>).map { TelefonDosyasi.oku(it as Map<*, *>) } }.getOrDefault(emptyList())
    }

    /** 4.2.1 ve öncesinde elle eklenmiş tek model. */
    private fun eskisi(c: Context): List<TelefonDosyasi> {
        val o = tarif(c).oneri
        val f = File(klasor(c), o.dosya)
        val l = if (f.length() == o.bayt && f.renameTo(dosya(c, o))) listOf(o.copy(tamam = true)) else emptyList()
        val secili = o.ozet.takeIf { l.isNotEmpty() && ayar(c).getBoolean("aktif", true) }
        ayar(c).edit().clear().putString("modeller", MiniJson.yaz(l.map { it.yaz() })).putString("secili", secili).commit()
        return l
    }

    @Synchronized private fun yaz(c: Context, m: TelefonDosyasi, kalsin: Boolean = true) {
        val l = liste(c)
        val yeni = if (!kalsin) l.filter { it.ozet != m.ozet } else if (l.any { it.ozet == m.ozet }) l.map { if (it.ozet == m.ozet) m else it } else l + m
        ayar(c).edit().putString("modeller", MiniJson.yaz(yeni.map { it.yaz() })).commit()
        surum++
    }

    /** Kullanılan model; yoksa null. */
    fun secili(c: Context): TelefonDosyasi? = ayar(c).getString("secili", null)?.let { o -> liste(c).firstOrNull { it.ozet == o && it.tamam } }?.takeIf { dosya(c, it).length() == it.bayt }
    fun hazir(c: Context): Boolean = secili(c) != null

    /** Elle seçilince eski bellek sorunu unutulur, yeniden denenir. Null: hiçbiri kullanılmaz. */
    fun sec(c: Context, m: TelefonDosyasi?) {
        liste(c)
        ayar(c).edit().remove("deneme").remove("az-bellek").putString("secili", m?.ozet).apply()
        hata = null
        birak()
        surum++
    }

    fun inen(c: Context, m: TelefonDosyasi): Long = suren?.takeIf { it.model.ozet == m.ozet && it.asama == Asama.INIYOR }?.yapilan ?: yarim(c, m).length()

    /** "2,1 / 5,1 GB", "Denetleniyor · %40". */
    fun yazi(s: Suren): String = when (s.asama) {
        Asama.INIYOR -> "${boyutYaz(s.yapilan)} / ${boyutYaz(s.model.bayt)}"
        Asama.DENETLENIYOR -> "Denetleniyor · %${(s.yapilan * 100 / s.model.bayt.coerceAtLeast(1)).coerceIn(0, 100)}"
        Asama.DENENIYOR -> "Deneniyor"
    }

    fun sil(c: Context, m: TelefonDosyasi) {
        val app = c.applicationContext
        if (suren?.model?.ozet == m.ozet) iptal = true
        if (ayar(app).getString("secili", null) == m.ozet) sec(app, null)
        isci.execute {
            kilit.withLock { if (acikOzet == m.ozet) kapat(); dosya(app, m).delete() }
            yarimiSil(app, m)
            yaz(app, m, kalsin = false)
            if (hata?.first == m.ozet) hata = null
        }
    }

    private fun yarimiSil(c: Context, m: TelefonDosyasi) { val f = yarim(c, m); f.delete(); File(f.path + ".iz").delete() }

    // ------------------------------------------------------------ indirme ve ekleme

    private val isci = Executors.newSingleThreadExecutor { Thread(it, "model-indir").apply { isDaemon = true } }
    @Volatile private var iptal = false

    fun duraklat() { iptal = true }

    /** İndirir ya da yarım kalanı sürdürür. Aynı anda tek iş yapılır. */
    fun indir(c: Context, m: TelefonDosyasi) = isle(c, m) { app ->
        yaz(app, m)
        indirVeKur(app, m)
    }

    /** Kullanıcının dosyasını ekler. Önerilen modelin bozuk ya da yarım inmiş dosyası da alınır; eksiği ve bozuğu indirilir. */
    fun ekle(c: Context, uri: Uri) {
        val app = c.applicationContext
        val (ad, boy) = app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0).orEmpty() to it.getLong(1) else null
        } ?: ("" to 0L)
        val o = tarif(app).oneri
        val onerilen = boy == o.bayt || ad.startsWith(o.dosya.substringBeforeLast('.')) && boy < o.bayt
        val m = if (onerilen) o else TelefonDosyasi(ad.substringBeforeLast('.').ifEmpty { "Model" }, "", ad, boy, "")
        isle(app, m) {
            if (liste(app).any { it.tamam && it.ozet == m.ozet }) return@isle
            val gecici = File(klasor(app), "ekle.tmp")
            try {
                yerVar(app, boy)
                val ozet = kopyala(app, uri, gecici, m)
                if (!onerilen) {
                    val yeni = m.copy(bayt = gecici.length(), ozet = ozet)
                    if (liste(app).any { it.tamam && it.ozet == ozet }) return@isle
                    if (!gecici.renameTo(yarim(app, yeni))) throw IOException("dosya yerine konamadı")
                    kur(app, yeni)
                } else {
                    yarimiSil(app, m)
                    if (!gecici.renameTo(yarim(app, m))) throw IOException("dosya yerine konamadı")
                    // Yarım dosya kaldığı yerden sürsün diye sunucudaki kimliği yazılır.
                    File(yarim(app, m).path + ".iz").writeText(m.ozet)
                    yaz(app, m)
                    if (yarim(app, m).length() == m.bayt) kur(app, m) else indirVeKur(app, m)
                }
            } finally {
                gecici.delete()
            }
        }
    }

    private fun isle(c: Context, m: TelefonDosyasi, is_: (Context) -> Unit) {
        if (suren != null) return
        val app = c.applicationContext
        iptal = false
        hata = null
        suren = Suren(m, Asama.INIYOR, 0)
        IceAktarmaHizmeti.baslat(app)
        isci.execute {
            val h = try {
                klasor(app).mkdirs()
                // Uygulama kapanınca yarıda kalanlar yer tutmasın.
                for (ad in listOf("ekle.tmp", "bakis.tmp")) File(klasor(app), ad).delete()
                is_(app)
                null
            } catch (_: IptalEdildi) {
                null
            } catch (e: Olmadi) {
                e.message
            } catch (e: Exception) {
                Log.e(ETIKET, "model eklenemedi", e)
                "Eklenemedi."
            }
            hata = h?.let { m.ozet to it }
            suren = null
            surum++
        }
    }

    private fun yerVar(app: Context, gereken: Long) { if (klasor(app).usableSpace < gereken + YER_PAYI) throw Olmadi("Yer yetmiyor.") }

    private fun indirVeKur(app: Context, m: TelefonDosyasi) {
        val f = yarim(app, m)
        var bakis = 0
        var denenen = 0
        var onceki = f.length()
        while (true) {
            yerVar(app, m.bayt - f.length())
            try {
                Ag.indir(adres(m), f, iptalMi = { iptal }) { inen, _ ->
                    suren = Suren(m, Asama.INIYOR, inen)
                    while (bakis < BAKISLAR.size && inen >= minOf(BAKISLAR[bakis], m.bayt)) {
                        if (basiAcilir(app, f, minOf(BAKISLAR[bakis], m.bayt), m.bayt)) bakis = BAKISLAR.size
                        else if (++bakis == BAKISLAR.size || inen >= m.bayt) olmadi(app, m)
                    }
                }
                break
            } catch (e: Ag.AgSorunu) {
                // İlerleyen indirme baştan sayılır; uzun inişte ara sıra kopmak olağandır.
                if (f.length() > onceki) denenen = 0
                onceki = f.length()
                if (denenen == BEKLEMELER.size) throw Olmadi(e.message!!)
                val son = System.nanoTime() + maxOf(BEKLEMELER[denenen++], e.bekle) * 1_000_000_000L
                while (System.nanoTime() < son) { if (iptal) throw IptalEdildi(); Thread.sleep(200) }
            } catch (e: Ag.Verilmedi) {
                throw Olmadi(if (e.durum == 404) "Dosya kaldırılmış." else e.message!!)
            }
        }
        kur(app, m)
    }

    fun adres(m: TelefonDosyasi) = "https://${Ag.HF}/${m.depo}/resolve/main/" + m.dosya.split('/').joinToString("/") { Uri.encode(it) }

    private fun olmadi(app: Context, m: TelefonDosyasi): Nothing {
        yarimiSil(app, m)
        yaz(app, m, kalsin = false)
        throw Olmadi("${m.ad} bu telefonda açılmaz.")
    }

    /** Dosyanın ilk [kadar] baytı, kalanı boş sayılarak açılır; ağırlıklar okunmaz, yer de tutmaz. */
    private fun basiAcilir(app: Context, f: File, kadar: Long, bayt: Long): Boolean {
        val d = File(klasor(app), "bakis.tmp")
        try {
            d.outputStream().use { o -> f.inputStream().use { o.write(it.readNBytes(kadar.toInt())) } }
            RandomAccessFile(d, "rw").use { it.setLength(bayt) }
            return Ceviri.denetle(d, app.applicationInfo.nativeLibraryDir)
        } finally {
            d.delete()
        }
    }

    /** İnen dosyayı denetler, gerekirse onarır, yerine koyar ve bir cümle çevirterek dener. */
    private fun kur(app: Context, m: TelefonDosyasi) {
        val f = yarim(app, m)
        if (ozet(f, m) != m.ozet) {
            if (m.ozet != tarif(app).oneri.ozet) { yarimiSil(app, m); throw Olmadi("Dosya bozuk indi.") }
            onar(app, m, f)
            if (ozet(f, m) != m.ozet) { yarimiSil(app, m); throw Olmadi("Dosya bozuk indi.") }
        }
        if (!Ceviri.denetle(f, app.applicationInfo.nativeLibraryDir)) olmadi(app, m)
        if (!f.renameTo(dosya(app, m))) throw IOException("dosya yerine konamadı")
        yarimiSil(app, m)
        yaz(app, m.copy(tamam = true))
        suren = Suren(m, Asama.DENENIYOR, 0)
        val olur = try { ceviriMi(cevir(app, tarif(app).deneme, "tr", m)) } catch (e: Olmadi) { Log.w(ETIKET, "deneme çevirisi", e); e.kesildi }
        if (olur) sec(app, m) else throw Olmadi("${m.ad} çeviri yapamadı.")
    }

    private fun onar(app: Context, m: TelefonDosyasi, f: File) {
        val bozuk = tarif(app).bozukParcalar(f) { suren = Suren(m, Asama.DENETLENIYOR, it); if (iptal) throw IptalEdildi() }
        Log.i(ETIKET, "bozuk parça: ${bozuk.size}")
        RandomAccessFile(f, "rw").use { r ->
            for ((i, p) in bozuk.withIndex()) {
                if (iptal) throw IptalEdildi()
                suren = Suren(m, Asama.INIYOR, m.bayt - bozuk.drop(i).sumOf { it.second.toLong() })
                val veri = try { Ag.parca(adres(m), p.first, p.second) } catch (e: IOException) { throw Olmadi(e.message!!) }
                r.seek(p.first)
                r.write(veri)
            }
        }
    }

    /** Kısa, Latin harfli bir cümle mi; istemi ya da Arapçasını tekrarlayan model çevirmiyordur. */
    internal fun ceviriMi(s: String): Boolean {
        val harf = s.count { it.isLetter() }
        return s.length in 5..150 && harf > 0 && s.count { it.isLetter() && Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN } >= harf * 0.8
    }

    private fun ozet(f: File, m: TelefonDosyasi): String = f.inputStream().use { oku(it, null) { n -> suren = Suren(m, Asama.DENETLENIYOR, n) } }

    private fun kopyala(app: Context, uri: Uri, hedef: File, m: TelefonDosyasi): String =
        (app.contentResolver.openInputStream(uri) ?: throw Olmadi("Dosya açılamadı.")).use { oku(it, hedef) { n -> suren = Suren(m, Asama.DENETLENIYOR, n) } }

    /** Akışın SHA-256 özeti; [hedef] verilirse oraya da yazılır. */
    private fun oku(g: InputStream, hedef: File?, ilerleme: (Long) -> Unit): String {
        val md = MessageDigest.getInstance("SHA-256")
        val o = hedef?.outputStream()
        try {
            val tampon = ByteArray(1 shl 20)
            var say = 0L
            while (true) {
                if (iptal) throw IptalEdildi()
                val n = g.read(tampon)
                if (n < 0) break
                md.update(tampon, 0, n)
                o?.write(tampon, 0, n)
                say += n
                if (say ushr 20 and 31L == 0L) ilerleme(say)
            }
        } finally {
            o?.close()
        }
        return TelefonTarifi.onalti(md.digest())
    }

    // ------------------------------------------------------------ çeviri

    private val kilit = ReentrantLock()
    private val sira = AtomicInteger()
    @Volatile private var acik: Ceviri? = null
    private var acikOzet: String? = null
    private val bekci = Executors.newSingleThreadScheduledExecutor { Thread(it, "model-bekci").apply { isDaemon = true } }
    private var kapanis: ScheduledFuture<*>? = null

    /**
     * [metin]'in çevirisi; [dil] "tr" ya da "ar". Bekletir; ana iş parçacığında çağrılmaz. Yeni istek süreni keser: kullanıcı
     * başka sayfaya geçmiştir.
     */
    fun cevir(c: Context, metin: String, dil: String, model: TelefonDosyasi? = secili(c)): String {
        val app = c.applicationContext
        val secilen = model ?: throw Olmadi("Telefon modeli yok.")
        val no = sira.incrementAndGet()
        if (acik != null) Ceviri.dur(true)
        return kilit.withLock {
            if (no != sira.get()) throw Olmadi("Durdu.", kesildi = true)
            kapanis?.cancel(false)
            try {
                if (acikOzet != secilen.ozet) kapat()
                val m = acik ?: ac(app, secilen)
                Ceviri.dur(false)
                if (no != sira.get()) throw Olmadi("Durdu.", kesildi = true)
                val s = m.uret(tarif(app).istem(Kelimeler.sade(metin), dil), EN_COK_BELIRTEC)
                s.ifEmpty { throw Olmadi("Çevrilemedi.") }
            } catch (e: Ceviri.CeviriHatasi) {
                throw Olmadi(e.message.orEmpty(), kesildi = no != sira.get())
            } finally {
                // Buraya gelindiyse uygulama kapanmadı.
                ayar(app).edit().remove("deneme").apply()
                kapanis = bekci.schedule({ birak() }, BOSTA_SN, TimeUnit.SECONDS)
            }
        }
    }

    /**
     * Büyük model açılırken Android uygulamayı bellek için kapatabilir. Açılış önceden not edilir: bir kez kapandıysa az bellek
     * isteyen yolla açılır, o da kapandıysa model Pasif yapılır; uygulama sürekli kapanmaz.
     */
    private fun ac(app: Context, m: TelefonDosyasi): Ceviri {
        val a = ayar(app)
        val deneme = if (kullaniciKapatti(app)) 0 else a.getInt("deneme", 0)
        if (deneme >= 2) {
            sec(app, null)
            hata = m.ozet to "Telefonun belleği yetmedi."
            throw Olmadi(hata!!.second)
        }
        val azBellek = a.getBoolean("az-bellek", false) || deneme == 1
        a.edit().putInt("deneme", deneme + 1).putBoolean("az-bellek", azBellek).commit()
        val bos = ActivityManager.MemoryInfo().also { app.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.availMem
        // Hızlı yol modelin kopyasını bellekte tutar; Android 17'den başlayarak bu kadar belleği tek uygulamaya vermez.
        val hizli = !azBellek && Build.VERSION.SDK_INT <= 36 && bos > m.bayt + BELLEK_PAYI
        val cekirdek = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
        return Ceviri.ac(dosya(app, m), BAGLAM, cekirdek, hizli, app.applicationInfo.nativeLibraryDir).also { acik = it; acikOzet = m.ozet }
    }

    /** Son kapanış kullanıcının işi ya da güncelleme miydi? O zaman suç modelin değildir. */
    private fun kullaniciKapatti(app: Context): Boolean =
        app.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 1).firstOrNull()?.reason in setOf(
            ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED, ApplicationExitInfo.REASON_PACKAGE_UPDATED,
        )

    private fun kapat() { acik?.close(); acik = null; acikOzet = null }

    /** Boştaysa belleği bırakır; çeviri sürüyorsa dokunmaz. */
    fun birak() {
        if (acik == null) return
        bekci.execute { if (kilit.tryLock()) try { kapat() } finally { kilit.unlock() } }
    }
}
