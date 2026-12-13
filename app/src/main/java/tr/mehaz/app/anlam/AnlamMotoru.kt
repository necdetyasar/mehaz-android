package tr.mehaz.app.anlam

import android.content.Context
import android.os.Handler
import android.util.Log
import tr.mehaz.app.core.database.anlam.Gomucu
import tr.mehaz.app.model.CihazOlcumu
import tr.mehaz.app.model.merkez.AnlamDosyalari
import tr.mehaz.app.model.merkez.ModelKaydi
import java.io.File

/**
 * Etkin anlam modelinin (rol "embedding") bellekteki tek örneği (Görev 6.3). Hibrit arama ve anlam dizinleme
 * aynı örneği kullanır; ikinci bir anlam modeli yüklenmez (ARAMA.md 6). Kullanılmayınca [BEKLEME] sonra bellekten
 * çıkar. Dil modeli yüklenmeden önce [bosalt] çağrılır (aynı anda tek ağır iş).
 */
object AnlamMotoru {
    private const val ETIKET = "MehazAnlam"
    /** Son kullanımdan bu kadar sonra bellekten çıkar. */
    private const val BEKLEME = 90_000L
    /** Yüklemeden önce model dosyalarının üstüne istenen boş bellek payı. */
    private const val PAY = 400L * 1024 * 1024

    private val kilit = Any()
    private var yuklu: YerelGomucu? = null
    private var yukluId: String? = null
    /** Zamanlayıcı kendi iş parçacığında: kilit dizinleme ya da yükleme sürerken ana iş parçacığını dondurmasın. */
    private val ana: Handler by lazy { Handler(android.os.HandlerThread("MehazAnlamZaman").apply { start() }.looper) }
    private var sonKullanim = 0L
    private var zamanlayiciVar = false

    /** "Test et"in ölçüp seçtiği çekirdek sayısı (model başına); ölçülmediyse 4 (ya da telefonda daha azsa o). */
    fun cekirdek(context: Context, modelOzeti: String): Int =
        ayar(context).getInt("cekirdek_$modelOzeti", 4).coerceIn(1, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))

    fun cekirdekKaydet(context: Context, modelOzeti: String, cekirdek: Int, hiz: Double) {
        ayar(context).edit().putInt("cekirdek_$modelOzeti", cekirdek).putFloat("hiz_$modelOzeti", hiz.toFloat()).apply()
        // Yüklü model eski ayarla açıldıysa sonraki kullanımda yenisiyle açılsın.
        bosalt()
    }

    /** Son "Test et"in ölçtüğü en iyi hız (saniyede parça); iki motor oturumlar arasında karşılaştırılabilsin. */
    fun hiz(context: Context, modelOzeti: String): Double? =
        ayar(context).getFloat("hiz_$modelOzeti", -1f).takeIf { it > 0f }?.toDouble()

    private fun ayar(context: Context) = context.applicationContext.getSharedPreferences("anlam", Context.MODE_PRIVATE)

    fun kayit(context: Context) = ModelKaydi(File(context.applicationContext.filesDir, "modeller"))

    /** Etkin anlam modeli (yoksa null). */
    fun etkin(context: Context): ModelKaydi.Kayitli? {
        val k = kayit(context)
        return k.bul(k.rol(AnlamDosyalari.ROL).etkin)?.takeIf { it.manifest.role == AnlamDosyalari.ROL }
    }

    /** Etkin modelin özeti ve boyutu (dizin kuşağı); model yoksa null. Modeli yüklemez. */
    fun kimlik(context: Context): Pair<String, Int>? = etkin(context)?.let { m ->
        m.manifest.embeddingDimension?.let { m.manifest.anaDosya.sha256 to it }
    }

    /**
     * Etkin modeli (gerekirse yükleyerek) verir; model yoksa null. Bellek yetmezse ya da dosya bozuksa
     * [AnlamModeliHatasi]. Dönen nesne [kullan] bloğu içinde kullanılmalı (arada bellekten çıkmasın).
     */
    fun <T> kullan(context: Context, blok: (YerelGomucu) -> T): T? {
        val app = context.applicationContext
        val m = etkin(app) ?: return null
        synchronized(kilit) {
            val g = yuklu?.takeIf { yukluId == m.manifest.modelId } ?: yukle(app, m)
            try {
                return blok(g)
            } finally {
                bosaltmayiErtele()
            }
        }
    }

    private fun yukle(app: Context, m: ModelKaydi.Kayitli): YerelGomucu {
        yuklu?.close()
        yuklu = null
        yukluId = null
        val model = m.dosya
        val llama = m.manifest.engine == AnlamDosyalari.MOTOR_LLAMA
        val belirtecleyici = if (llama) null else m.manifest.files.firstOrNull { it.purpose == AnlamDosyalari.AMAC_BELIRTECLEYICI }?.let { File(m.klasor, it.path) }
            ?: throw AnlamModeliHatasi("Anlam modelinin belirteçleyici dosyası kayıtta yok; modeli silip yeniden ekle.")
        m.manifest.files.forEach { f ->
            if (File(m.klasor, f.path).length() != f.bytes) throw AnlamModeliHatasi("Anlam modelinin dosyası değişmiş ya da eksik (${f.path}). Modeli yeniden ekle.")
        }
        val o = CihazOlcumu.olc(app)
        val gereken = m.manifest.toplamBayt + PAY
        if (o.bosBellek - o.esik < gereken) {
            throw AnlamModeliHatasi("Anlam modeli için bellek yetmiyor (boş ${gb(o.bosBellek)}, gereken ~${gb(gereken + o.esik)}). Diğer uygulamaları kapatıp yeniden dene.")
        }
        val cekirdek = cekirdek(app, m.manifest.anaDosya.sha256)
        val g: YerelGomucu = if (llama) LlamaGomucu.ac(app, model, m.manifest.anaDosya.sha256, cekirdek)
        else OnnxGomucu.ac(model, belirtecleyici!!, m.manifest.anaDosya.sha256, cekirdek)
        if (m.manifest.embeddingDimension != null && g.boyut != m.manifest.embeddingDimension) {
            g.close()
            throw AnlamModeliHatasi("Anlam modelinin boyutu kayıttakiyle aynı değil; modeli yeniden ekle.")
        }
        Log.i(ETIKET, "anlam modeli yüklendi: ${m.manifest.modelId}")
        yuklu = g
        yukluId = m.manifest.modelId
        return g
    }

    /** Tek zamanlayıcı: süre dolunca son kullanım yeniyse yeniden kurulur, değilse model çıkar. */
    private fun bosaltmayiErtele() {
        sonKullanim = android.os.SystemClock.elapsedRealtime()
        if (zamanlayiciVar) return
        zamanlayiciVar = true
        ana.postDelayed(::zamanDoldu, BEKLEME)
    }

    private fun zamanDoldu() {
        synchronized(kilit) {
            val kalan = sonKullanim + BEKLEME - android.os.SystemClock.elapsedRealtime()
            if (kalan > 0 && yuklu != null) {
                ana.postDelayed(::zamanDoldu, kalan)
            } else {
                zamanlayiciVar = false
                bosaltIcinden()
            }
        }
    }

    /**
     * Dizinleme için vekil gömücü: her çağrı modeli kısa süre kilitler (Hibrit arama araya girebilir). Model yoksa null.
     */
    fun gomucu(context: Context): Gomucu? {
        val app = context.applicationContext
        val m = etkin(app) ?: return null
        val modelBoyutu = m.manifest.embeddingDimension ?: return null
        val ozet = m.manifest.anaDosya.sha256
        return object : Gomucu {
            override val boyut: Int = modelBoyutu
            override val modelOzeti: String = ozet
            private fun <T> k(b: (YerelGomucu) -> T): T {
                if (etkin(app)?.manifest?.modelId != m.manifest.modelId) throw AnlamModeliHatasi("Anlam modeli değişti.")
                return kullan(app, b) ?: throw AnlamModeliHatasi("Anlam modeli yok.")
            }
            // ONNX: belirteçleyici bir kez alınır, sayım modeli kilitlemez (parçalama sayfa başına onlarca kez sayar).
            // llama.cpp: belirteçleyici modelin içindedir; sayım model kilidinde yapılır.
            @Volatile private var sayac: ((String) -> Int)? = null
            override fun belirtecSay(metin: String): Int {
                val t0 = System.nanoTime()
                try {
                    return say(metin)
                } finally {
                    Olcum.sayNs.addAndGet(System.nanoTime() - t0)
                }
            }

            private fun say(metin: String): Int {
                sayac?.let { s ->
                    try {
                        return s(metin)
                    } catch (_: IllegalStateException) {
                        sayac = null // model bellekten çıkmış; aşağıda yeniden alınır
                    }
                }
                return k { g -> g.serbestSayac?.let { sayac = it }; g.belirtecSay(metin) }
            }
            override fun belgeler(parcalar: List<Pair<String?, String>>): List<FloatArray> {
                val t0 = System.nanoTime()
                val v = k { it.belgeler(parcalar) }
                Olcum.modelNs.addAndGet(System.nanoTime() - t0)
                Olcum.parca.addAndGet(parcalar.size.toLong())
                return v
            }
            override fun sorgu(metin: String) = k { it.sorgu(metin) }
        }
    }

    /**
     * Dizinleme ölçümü (1.13.1, tanı): vekil gömücüde modelde ve belirteç saymada geçen süre ve gömülen parça.
     * [AnlamDizinleyici] her çalışmanın başında sıfırlar; ekranda süre dağılımı olarak gösterilir.
     */
    object Olcum {
        val modelNs = java.util.concurrent.atomic.AtomicLong()
        val sayNs = java.util.concurrent.atomic.AtomicLong()
        val parca = java.util.concurrent.atomic.AtomicLong()
        fun sifirla() { modelNs.set(0); sayNs.set(0); parca.set(0) }
    }

    /** Bellekten çıkarır (dil modeli yüklenmeden önce, model silinmeden önce). Çalışan bir gömme bitince çıkar. */
    fun bosalt() = synchronized(kilit) { bosaltIcinden() }

    /** [klasor]'deki model yüklüyse bellekten çıkarır. */
    fun bosaltEger(klasor: File) = synchronized(kilit) {
        if (yukluId != null && File(klasor.parentFile, yukluId!!) == klasor) bosaltIcinden()
    }

    private fun bosaltIcinden() {
        yuklu?.close()
        if (yuklu != null) Log.i(ETIKET, "anlam modeli bellekten çıktı")
        yuklu = null
        yukluId = null
    }

    val yukluMu: Boolean get() = synchronized(kilit) { yuklu != null }

    private fun gb(b: Long) = "%.1f GB".format(java.util.Locale.ROOT, b / 1e9)
}
