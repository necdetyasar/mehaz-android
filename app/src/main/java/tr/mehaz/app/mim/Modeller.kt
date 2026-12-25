package tr.mehaz.app.mim

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.anlam.Vektor
import tr.mehaz.app.motor.AnlamModeli
import tr.mehaz.app.motor.DilModeli
import tr.mehaz.app.motor.EleyiciModeli
import tr.mehaz.app.motor.GrafikKaydi
import tr.mehaz.app.motor.ModelHatasi
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Kurulu modeller (3.1.0, K81). Dosyaları kullanıcı telefondan seçer; `files/modeller/<özet>/` altında model.gguf ve
 * tarif.json durur. Ağ yok. Kuruluma girmeden önce model gerçekten açılıp küçük bir işle denenir.
 */
object Modeller {
    var liste: List<ModelKaydi>? by mutableStateOf(null)
        private set

    /** Rol → seçili modelin kimliği. */
    var secili: Map<ModelRolu, String> by mutableStateOf(emptyMap())
        private set

    data class Ekleme(val rol: ModelRolu, val adim: String, val oran: Float?)

    var ekleme: Ekleme? by mutableStateOf(null)
        private set
    var eklemeHatasi: Pair<ModelRolu, String>? by mutableStateOf(null)
        private set

    /** Ekrandan çıkınca kırmızı yazı kalkar (3.7.0, K94). */
    fun hatayiKapat() { eklemeHatasi = null }

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())
    private const val ETIKET = "MehazModeller"

    private fun kok(c: Context) = File(c.filesDir, "modeller")
    private fun ayar(c: Context) = c.getSharedPreferences("mim", Context.MODE_PRIVATE)
    fun dosya(c: Context, k: ModelKaydi) = File(File(kok(c), k.id), dosyaAdi(k))

    /** LiteRT-LM dosyayı uzantısından tanır. */
    private fun dosyaAdi(k: ModelKaydi) = if (k.mimari == LITERT) "model.litertlm" else "model.gguf"

    /** Birkaç dosyalı modelin dosyaları, [ModelKaydi.dosyalar] sırasıyla. */
    fun dosyalar(c: Context, k: ModelKaydi): List<File> = k.dosyalar.map { File(File(kok(c), k.id), it.first) }

    /** Diskten okur (arka plan). Hazır listeyi döndürür. */
    @Synchronized fun oku(c: Context): List<ModelKaydi> {
        liste?.let { return it }
        kok(c).listFiles()?.filter { it.name.endsWith(".tmp") }?.forEach { it.deleteRecursively() }
        val l = kok(c).listFiles().orEmpty().filter { it.isDirectory }.mapNotNull { d ->
            runCatching { ModelKaydi.oku(File(d, "tarif.json").readText()).takeIf { k -> k.id == d.name && (if (k.dosyalar.isEmpty()) File(d, dosyaAdi(k)).length() == k.bayt else k.dosyalar.all { File(d, it.first).length() == it.second }) } }
                // Denenirken uygulama kapandıysa yarım kalan klasör yer kaplamasın.
                .getOrNull().also { if (it == null && !File(d, "tarif.json").exists()) d.deleteRecursively() }
        }.sortedBy { it.ad }
        val s = ModelRolu.entries.mapNotNull { r -> ayar(c).getString("secili_${r.anahtar}", null)?.takeIf { id -> l.any { it.id == id && it.rol == r } }?.let { r to it } }.toMap()
        yayinla(l, s)
        return l
    }

    private fun yayinla(l: List<ModelKaydi>, s: Map<ModelRolu, String>) {
        liste = l
        secili = s
    }

    fun yukle(c: Context) {
        val app = c.applicationContext
        isci.execute { runCatching { oku(app) }.onFailure { Log.e(ETIKET, "Modeller okunamadı", it) } }
    }

    fun model(c: Context, rol: ModelRolu): ModelKaydi? = oku(c).firstOrNull { it.id == secili[rol] }

    /** Aktif eder; aynı işteki öbür model pasif olur ve bellekten çıkar (3.3.1, K86). */
    fun sec(c: Context, k: ModelKaydi) {
        val app = c.applicationContext
        val eski = secili[k.rol]
        if (eski == k.id) return
        ayar(app).edit().putString("secili_${k.rol.anahtar}", k.id).apply()
        secili = secili + (k.rol to k.id)
        if (k.rol == ModelRolu.ANLAM) AnlamDizinleyici.yenidenBasla(app)
        if (eski != null) bosalt(eski)
    }

    /** Pasif: model çalışmaz, süren işi kesilir, bellekten çıkar; dosyası ve kitap taraması kalır (3.3.1, K86). */
    fun pasif(c: Context, k: ModelKaydi) {
        val app = c.applicationContext
        if (secili[k.rol] != k.id) return
        ayar(app).edit().remove("secili_${k.rol.anahtar}").apply()
        secili = secili - k.rol
        if (k.rol == ModelRolu.ANLAM) AnlamDizinleyici.yenidenBasla(app)
        bosalt(k.id)
    }

    fun aktifMi(k: ModelKaydi): Boolean = secili[k.rol] == k.id

    private fun bosalt(id: String) = isci.execute { runCatching { Motorlar.kapat(id) }.onFailure { Log.e(ETIKET, "Model kapatılamadı", it) } }

    /** Modeli, dizinini ve dosyasını siler. Kitaplara dokunmaz. */
    fun kaldir(c: Context, k: ModelKaydi) {
        val app = c.applicationContext
        ayar(app).edit().apply {
            if (secili[k.rol] == k.id) remove("secili_${k.rol.anahtar}")
        }.apply()
        yayinla(liste.orEmpty().filter { it.id != k.id }, secili.filterValues { it != k.id })
        AnlamDizinleyici.yenidenBasla(app)
        if (k.rol == ModelRolu.ANLAM) HatirlamaServisi.modelDegisti(app, k.id)
        isci.execute {
            runCatching {
                Motorlar.kapat(k.id)
                File(kok(app), k.id).deleteRecursively()
            }.onFailure { Log.e(ETIKET, "Model kaldırılamadı", it) }
        }
    }

    /** Kullanıcının kendi tarif dosyası; Anlam modelinde dizin yeni ayarla baştan kurulur. */
    fun tarifUygula(c: Context, k: ModelKaydi, uri: Uri) {
        val app = c.applicationContext
        eklemeHatasi = null
        isci.execute {
            try {
                val metin = app.contentResolver.openInputStream(uri)?.use { g -> String(g.readNBytes(64 * 1024), Charsets.UTF_8) } ?: throw ModelHatasi("Dosya açılamadı.")
                val m = runCatching { MiniJson.oku(metin) as Map<*, *> }.getOrNull() ?: throw ModelHatasi("Bu bir tarif dosyası değil.")
                val yeni = k.copy(tarif = ModelTarifi.oku((m["tarif"] as? Map<*, *>) ?: m))
                yaz(app, yeni)
                ana.post {
                    yayinla(liste.orEmpty().map { if (it.id == k.id) yeni else it }, secili)
                    isci.execute {
                        Motorlar.kapat(k.id)
                        if (k.rol == ModelRolu.ANLAM) AnlamDizinleyici.sifirla(app, k.id)
                    }
                }
            } catch (t: Throwable) {
                ana.post { eklemeHatasi = k.rol to (t.message ?: "Tarif okunamadı.") }
            }
        }
    }

    private fun yaz(c: Context, k: ModelKaydi) = yaz(File(kok(c), k.id), k)

    internal fun yaz(klasor: File, k: ModelKaydi) {
        val h = File(klasor, "tarif.json")
        val g = File(h.parentFile, "tarif.tmp")
        g.writeText(k.json())
        if (!g.renameTo(h)) throw ModelHatasi("Model kaydı yazılamadı.")
    }

    /** GGUF tek dosyadır; dinleme ve ses modelinde birkaç dosya ya da tek arşiv (.tar.bz2) seçilir. */
    fun ekle(c: Context, rol: ModelRolu, uriler: List<Uri>) {
        if (ekleme != null) return
        val app = c.applicationContext
        eklemeHatasi = null
        ekleme = Ekleme(rol, "Dosya kopyalanıyor", 0f)
        isci.execute {
            val sonuc = runCatching { oku(app); if (rol.sesli) SesKurulumu.kur(app, rol, uriler, kok(app)) { m, o -> adim(rol, m, o) } else kur(app, rol, uriler.first()) }
            ana.post {
                ekleme = null
                sonuc.onSuccess { k ->
                    liste.orEmpty().firstOrNull { it.id == k.id && it.rol != rol }?.let { eski -> ayar(app).edit().remove("secili_${eski.rol.anahtar}").apply(); secili = secili - eski.rol }
                    yayinla((liste.orEmpty().filter { it.id != k.id } + k).sortedBy { it.ad }, secili)
                    // İlk model kendiliğinden seçilir; sonrakileri kullanıcı seçer.
                    if (secili[rol] == null) sec(app, k)
                }.onFailure {
                    Log.e(ETIKET, "Model eklenemedi", it)
                    eklemeHatasi = rol to ((it as? ModelHatasi)?.message ?: "Model eklenemedi. Telefonda yer kalmamış olabilir.")
                }
            }
        }
    }

    private fun adim(rol: ModelRolu, metin: String, oran: Float? = null) = ana.post { if (ekleme != null) ekleme = Ekleme(rol, metin, oran) }

    private fun kur(c: Context, rol: ModelRolu, uri: Uri): ModelKaydi {
        val (ad, boy) = c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) (it.getString(0) ?: "model.gguf") to (if (it.isNull(1)) -1L else it.getLong(1)) else null
        } ?: ("model.gguf" to -1L)
        val bellek = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem
        if (boy > bellek * 6 / 10) throw ModelHatasi("Bu telefon için büyük (${boyutYaz(boy)}).")
        val k = kok(c).apply { mkdirs() }
        if (k.usableSpace < maxOf(boy, 0L) + EN_AZ_BOS_YER) throw ModelHatasi("Yer yetmiyor; ${boyutYaz(boy + EN_AZ_BOS_YER)} gerekli.")
        val gecici = File(k, "ekleniyor.tmp")
        try {
            val md = MessageDigest.getInstance("SHA-256")
            var say = 0L
            var litert = false
            (c.contentResolver.openInputStream(uri) ?: throw ModelHatasi("Dosya açılamadı.")).use { g ->
                gecici.outputStream().use { o ->
                    val t = ByteArray(1 shl 20)
                    var son = 0L
                    while (true) {
                        val n = g.read(t)
                        if (n < 0) break
                        if (say == 0L) litert = imza(t, n, "LITERTLM")
                        // Grafik çipinde çalışan tür yalnız Dil içindir (3.7.0, K94).
                        if (say == 0L && !imza(t, n, "GGUF") && !(rol == ModelRolu.DIL && litert)) {
                            throw ModelHatasi(if (rol == ModelRolu.DIL) "Model dosyası değil (.litertlm ya da .gguf olmalı)." else "Model dosyası değil (.gguf olmalı).")
                        }
                        md.update(t, 0, n)
                        o.write(t, 0, n)
                        say += n
                        if (say - son > (16L shl 20)) { son = say; adim(rol, "Dosya kopyalanıyor", if (boy > 0) say.toFloat() / boy else null) }
                    }
                }
            }
            if (say == 0L) throw ModelHatasi("Dosya boş.")
            val id = md.digest().joinToString("") { "%02x".format(it) }
            liste.orEmpty().firstOrNull { it.id == id }?.let { throw ModelHatasi("Bu model zaten ekli: ${it.ad} (${it.rol.ad}).") }
            adim(rol, "Model deneniyor")
            val hedef = File(k, id).apply { deleteRecursively(); mkdirs() }
            try {
                val f = File(hedef, if (litert) "model.litertlm" else "model.gguf")
                if (!gecici.renameTo(f)) throw ModelHatasi("Dosya yerine konamadı.")
                return dene(c, rol, id, ad, say, f).also { yaz(c, it) }
            } catch (t: Throwable) {
                hedef.deleteRecursively()
                throw t
            }
        } finally {
            gecici.delete()
        }
    }

    private fun imza(t: ByteArray, n: Int, s: String) = n >= s.length && s.indices.all { t[it] == s[it].code.toByte() }

    /** Dil modeli grafik çipinde mi çalışıyor; GGUF'ta null (hep işlemci). */
    fun grafikte(c: Context, k: ModelKaydi): Boolean? = if (k.mimari == LITERT) GrafikKaydi.of(dosya(c, k)).denenebilir() else null

    /** Modeli açar, künyesine göre tarifini bulur ve küçük bir işle dener. */
    private fun dene(c: Context, rol: ModelRolu, id: String, dosyaAdi: String, bayt: Long, f: File): ModelKaydi {
        val tarifler = c.assets.open("mim/tarifler.json").use { String(it.readBytes(), Charsets.UTF_8) }
        val yalin = dosyaAdi.removeSuffix(".gguf").removeSuffix(".litertlm")
        val klasor = c.applicationInfo.nativeLibraryDir
        if (rol == ModelRolu.ANLAM) {
            // Tarif künyeye bağlı, havuzlama tarife: model önce kendi ayarıyla açılıp tanınır.
            val kunye = AnlamModeli.ac(f, klasor, 512, ModelTarifi.Havuz.SON.kod, 4).use { it.kunye }
            val tarif = ModelTarifi.sec(tarifler, rol, listOf(yalin, kunye.ad, kunye.mimari))
            return AnlamModeli.ac(f, klasor, tarif.enCok, tarif.havuz.kod, 4).use { m ->
                val v = m.vektorler(listOf(tarif.soruMetni(MimIstemleri.DENEME_SORUSU), tarif.belgeMetni(null, "Deniz kıyısında rüzgâr esiyordu."))).map { Vektor.normalize(it) }
                if (v.any { it == null } || v[0]!!.indices.sumOf { (v[0]!![it] * v[1]!![it]).toDouble() } > 0.9999) throw ModelHatasi("Model doğru çalışmadı.")
                ModelKaydi(id, rol, yalin, dosyaAdi, bayt, kunye.mimari, kunye.aciklama, m.boyut, tarif)
            }
        }
        if (rol == ModelRolu.ELEYICI) {
            return EleyiciModeli.ac(f, klasor, 384, 4).use { m ->
                val tarif = ModelTarifi.sec(tarifler, rol, listOf(yalin, m.kunye.ad, m.kunye.mimari))
                val p = m.puanla(MimIstemleri.DENEME_SORUSU, listOf("Abdestin farzları dörttür: yüzü yıkamak, kolları yıkamak, başı meshetmek, ayakları yıkamak.", "Deniz kıyısında rüzgâr esiyordu."))
                if (p[0] < tarif.esik || p[1] >= tarif.esik) throw ModelHatasi("Model doğru çalışmadı.")
                ModelKaydi(id, rol, yalin, dosyaAdi, bayt, m.kunye.mimari, m.kunye.aciklama, 0, tarif)
            }
        }
        fun dil(): Pair<ModelKaydi, Boolean> = DilModeli.ac(f, klasor, ModelTarifi().baglam, 6).use { m ->
            val kunye = m.kunye
            val tarif = ModelTarifi.sec(tarifler, rol, listOf(yalin, kunye.ad, kunye.mimari))
            // Grafik çipi hata verirse de işlemciye dönülür; işlemcideki hata modelin hatasıdır.
            val cevap = try { m.yaz(ceviriMesajlari(tarif, MimIstemleri.DENEME_SORUSU), 60) } catch (t: ModelHatasi) { if (!m.grafik) throw t; "" }
            val uyari = if (MimIstemleri.ceviriyiDenetle(cevap) == null) "Deneme sorusunu Arapçaya çeviremedi" else null
            ModelKaydi(id, rol, yalin, dosyaAdi, bayt, kunye.mimari, kunye.aciklama, 0, tarif, uyari) to m.grafik
        }
        val (k, grafik) = dil()
        if (k.uyari == null || !grafik) return k
        // Bazı telefonların grafik çipinde yazı bozuk çıkıyor.
        GrafikKaydi.of(f).kapat()
        GrafikKaydi.hizli(f).kapat()
        return dil().first
    }

    fun ceviriMesajlari(t: ModelTarifi, soru: String) = listOf(
        DilModeli.Mesaj(DilModeli.Rol.SISTEM, t.ceviri ?: MimIstemleri.CEVIRI), DilModeli.Mesaj(DilModeli.Rol.KULLANICI, soru),
    )

    fun boyutYaz(bayt: Long): String =
        if (bayt >= 1L shl 30) "%.1f GB".format(java.util.Locale.forLanguageTag("tr"), bayt / (1L shl 30).toDouble()) else "${bayt / (1L shl 20)} MB"

    private const val LITERT = "litertlm"
    internal const val EN_AZ_BOS_YER = 500L * 1024 * 1024
}
