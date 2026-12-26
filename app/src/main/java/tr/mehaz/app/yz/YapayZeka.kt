package tr.mehaz.app.yz

import android.content.Context
import tr.mehaz.app.ag.Ag
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Yapay zekânın üç işi (K101); [kod] sağlayıcı tarifindeki model listesinin adıdır. */
enum class YzIsi(val kod: String) { TERCUME("tercume"), SOR("sor"), HAZIRLIK("hazirlik") }

/**
 * Yapay zekâya giden tek yol (K99, K101): Tercüme, Sor ve hazırlık. Kitap sayfası ve Sor'a yazılan soru gider; not, vurgu ve
 * Defterim'in hiçbir kaydı gitmez (`YzGizlilikTest` denetler). Bir model yoğunsa ya da hakkı bittiyse sıradaki, seçili sağlayıcının
 * hepsi bittiyse anahtarı girilmiş öteki sağlayıcı denenir (K102).
 */
object YapayZeka {
    enum class Sebep { ANAHTAR, AG, HAK, YOGUN }
    class Durdu(val sebep: Sebep, mesaj: String) : Exception(mesaj)

    private val havuz = Executors.newCachedThreadPool()
    /** Dinlenen model (adres ve ad) → yeniden denenebileceği an (epoch ms) ve günlük hak mı bitti. */
    private val dinlenen = ConcurrentHashMap<Pair<String, String>, Pair<Long, Boolean>>()

    /**
     * Seçili sağlayıcının, sonra anahtarı girilmiş ötekilerin modellerini sırayla dener. [yedekSn] verilirse o sürede cevap
     * gelmeyince beklemeden sıradakini de başlatır, ilk gelen alınır. [json]: cevap JSON istenir. Dönen: cevabı veren model ve
     * metin. Bekletir; ana iş parçacığında çağrılmaz.
     */
    fun sor(app: Context, i: YzIsi, sistem: String, soru: String, yedekSn: Long?, json: Boolean = false): Pair<String, String> =
        sirayla(YzAyari.baglantilar(app, i), yedekSn) { b, m ->
            gonder(b, m, sistem, soru, if (json) b.ek(m) + ("response_format" to mapOf("type" to "json_object")) else b.ek(m))
        }

    internal fun sirayla(l: List<Baglanti>, yedekSn: Long?, gonder: (Baglanti, String) -> SohbetBicimi.Sonuc): Pair<String, String> {
        if (l.isEmpty()) throw Durdu(Sebep.ANAHTAR, "Yapay zekâ anahtarı yok.")
        val gecersiz = HashSet<Baglanti>()
        // Ulaşılamayan sağlayıcının öteki modelleri denenmez; öteki sağlayıcı denenir.
        val ulasilmayan = HashMap<Baglanti, Boolean>()
        val kalan = ArrayDeque(l.flatMap { b -> b.modeller.map { b to it } })
        fun siradaki(): Pair<Baglanti, String>? {
            while (true) {
                val (b, m) = kalan.removeFirstOrNull() ?: return null
                if (b !in gecersiz && b !in ulasilmayan && (dinlenen[b.adres to m]?.first ?: 0) <= System.currentTimeMillis()) return b to m
            }
        }
        val bitenler = ExecutorCompletionService<Triple<Baglanti, String, SohbetBicimi.Sonuc>>(havuz)
        var bekleyen = 0
        fun baslat(): Boolean {
            val (b, m) = siradaki() ?: return false
            bekleyen++
            bitenler.submit(java.util.concurrent.Callable { Triple(b, m, gonder(b, m)) })
            return true
        }
        baslat()
        while (bekleyen > 0) {
            val yedekli = yedekSn != null && kalan.isNotEmpty()
            val f = bitenler.poll(if (yedekli) yedekSn!! else SURE_SN + 20L, TimeUnit.SECONDS)
            if (f == null) {
                if (yedekli) { baslat(); continue }
                break
            }
            bekleyen--
            val (b, m, s) = try { f.get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }
            when (s) {
                is SohbetBicimi.Sonuc.Metin -> return m to s.metin
                SohbetBicimi.Sonuc.AnahtarGecersiz -> gecersiz += b
                is SohbetBicimi.Sonuc.AgYok -> ulasilmayan[b] = s.internetYok
                is SohbetBicimi.Sonuc.Gecici -> {
                    val dinlen = (if (s.bugunluk) b.yarin() else System.currentTimeMillis() + 60_000) to s.bugunluk
                    // OpenRouter'ın günlük hakkı bütün ücretsiz modellerin ortağıdır; başarısız istek de haktan düşer.
                    val ortak = if (s.bugunluk && m.endsWith(UCRETSIZ)) b.modeller.filter { it.endsWith(UCRETSIZ) } else listOf(m)
                    for (x in ortak) dinlenen[b.adres to x] = dinlen
                }
                SohbetBicimi.Sonuc.Uymadi -> dinlenen[b.adres to m] = (System.currentTimeMillis() + 600_000) to false
            }
            if (bekleyen == 0) baslat()
        }
        val calisan = l.filter { it !in gecersiz }
        throw when {
            calisan.isEmpty() -> Durdu(Sebep.ANAHTAR, "Anahtar geçersiz.")
            ulasilmayan.isNotEmpty() -> Durdu(Sebep.AG, if (ulasilmayan.values.all { it }) "İnternet yok." else "Bağlantı kurulamadı.")
            calisan.all { b -> b.modeller.all { dinlenen[b.adres to it]?.second == true } } -> Durdu(Sebep.HAK, "Bugünkü yapay zekâ hakkı bitti; yarın yenilenir.")
            else -> Durdu(Sebep.YOGUN, "Yapay zekâ sunucusu yoğun; biraz sonra dene.")
        }
    }

    private fun gonder(b: Baglanti, model: String, sistem: String, soru: String, ek: Map<String, Any?>): SohbetBicimi.Sonuc {
        fun bir(ek: Map<String, Any?>) = SohbetBicimi.coz(
            Ag.gonder(SohbetBicimi.sohbetAdresi(b.adres), b.anahtar, SohbetBicimi.govde(model, sistem, soru, ek), SURE_SN * 1000),
        )
        val r = bir(ek)
        // Her model her ek ayarı kabul etmez.
        return if (r == SohbetBicimi.Sonuc.Uymadi && ek.isNotEmpty()) bir(emptyMap()) else r
    }

    /** Ayar sayfası: seçili sağlayıcı gerçekten cevap yazıyor mu. Model listesi anahtarsız da açılabildiği için tek başına yetmez. */
    fun dene(b: Baglanti): Result<Unit> = runCatching { sirayla(listOf(b), null) { x, m -> gonder(x, m, "Kısa cevap ver.", "Yalnız \"tamam\" yaz.", x.ek(m)) } }

    /** Ayar sayfası: anahtar ve adres çalışıyor mu; çalışıyorsa modeller. */
    fun modelleriSor(adres: String, anahtar: String): Result<List<String>> = runCatching {
        val y = Ag.gonder(SohbetBicimi.modellerAdresi(adres), anahtar, null, 30_000)
        val l = if (y.durum in 200..299) SohbetBicimi.modeller(y.metin) else null
        l ?: throw java.io.IOException(
            when (SohbetBicimi.coz(y)) {
                SohbetBicimi.Sonuc.AnahtarGecersiz -> "Anahtar geçersiz."
                is SohbetBicimi.Sonuc.AgYok -> if (y.durum == Ag.AG_YOK) "İnternet yok." else "Bağlantı kurulamadı."
                else -> "Sunucu cevap vermedi (${y.durum})."
            },
        )
    }

    /** Ayar değişti: dinlenen modeller yeniden denenebilir. */
    fun ayarDegisti() = dinlenen.clear()

    /** Gemini'nin ücretsiz hakları Pasifik saatiyle gece yarısı yenilenir. */
    fun bugun(): String = ZonedDateTime.now(PASIFIK).toLocalDate().toString()

    private val PASIFIK = ZoneId.of("America/Los_Angeles")
    private const val UCRETSIZ = ":free"
    private const val SURE_SN = 90
}
