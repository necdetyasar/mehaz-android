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
 * Defterim'in hiçbir kaydı gitmez (`YzGizlilikTest` denetler). Bir model yoğunsa ya da hakkı bittiyse sıradaki denenir.
 */
object YapayZeka {
    enum class Sebep { ANAHTAR, AG, HAK, YOGUN }
    class Durdu(val sebep: Sebep, mesaj: String) : Exception(mesaj)

    private val havuz = Executors.newCachedThreadPool()
    /** Dinlenen model → yeniden denenebileceği an (epoch ms) ve günlük hak mı bitti. */
    private val dinlenen = ConcurrentHashMap<String, Pair<Long, Boolean>>()

    /**
     * Modelleri sırayla dener. [yedekSn] verilirse o sürede cevap gelmeyince beklemeden sıradakini de başlatır, ilk gelen alınır.
     * [json]: cevap JSON istenir. Dönen: cevabı veren model ve metin. Bekletir; ana iş parçacığında çağrılmaz.
     */
    fun sor(app: Context, i: YzIsi, sistem: String, soru: String, yedekSn: Long?, json: Boolean = false): Pair<String, String> {
        val b = YzAyari.baglanti(app, i) ?: throw Durdu(Sebep.ANAHTAR, "Yapay zekâ anahtarı yok.")
        val simdi = System.currentTimeMillis()
        val bosta = b.modeller.filter { (dinlenen[it]?.first ?: 0) <= simdi }
        if (bosta.isEmpty()) throw olmadi(b)
        val ek = if (json) b.ek + ("response_format" to mapOf("type" to "json_object")) else b.ek
        val bitenler = ExecutorCompletionService<Pair<String, SohbetBicimi.Sonuc>>(havuz)
        var sira = 0
        var bekleyen = 0
        fun baslat() {
            val m = bosta[sira++]
            bekleyen++
            bitenler.submit { m to gonder(b, m, sistem, soru, ek) }
        }
        baslat()
        while (bekleyen > 0) {
            val f = bitenler.poll(if (yedekSn != null && sira < bosta.size) yedekSn else SURE_SN + 20L, TimeUnit.SECONDS)
            if (f == null) {
                if (yedekSn != null && sira < bosta.size) { baslat(); continue }
                break
            }
            bekleyen--
            val (m, s) = try { f.get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }
            when (s) {
                is SohbetBicimi.Sonuc.Metin -> return m to s.metin
                SohbetBicimi.Sonuc.AnahtarGecersiz -> throw Durdu(Sebep.ANAHTAR, "Anahtar geçersiz.")
                SohbetBicimi.Sonuc.AgYok -> throw Durdu(Sebep.AG, "İnternet yok.")
                is SohbetBicimi.Sonuc.Gecici -> dinlenen[m] = (if (s.bugunluk) yarin() else System.currentTimeMillis() + 60_000) to s.bugunluk
                SohbetBicimi.Sonuc.Uymadi -> dinlenen[m] = (System.currentTimeMillis() + 600_000) to false
            }
            if (bekleyen == 0 && sira < bosta.size) baslat()
        }
        throw olmadi(b)
    }

    private fun olmadi(b: Baglanti) =
        if (b.modeller.all { dinlenen[it]?.second == true }) Durdu(Sebep.HAK, "Bugünkü yapay zekâ hakkı bitti; yarın yenilenir.")
        else Durdu(Sebep.YOGUN, "Yapay zekâ sunucusu yoğun; biraz sonra dene.")

    private fun gonder(b: Baglanti, model: String, sistem: String, soru: String, ek: Map<String, Any?>): SohbetBicimi.Sonuc {
        fun bir(ek: Map<String, Any?>) = SohbetBicimi.coz(
            Ag.gonder(SohbetBicimi.sohbetAdresi(b.adres), b.anahtar, SohbetBicimi.govde(model, sistem, soru, ek), SURE_SN * 1000),
        )
        val r = bir(ek)
        // Her model her ek ayarı kabul etmez.
        return if (r == SohbetBicimi.Sonuc.Uymadi && ek.isNotEmpty()) bir(emptyMap()) else r
    }

    /** Ayar sayfası: anahtar ve adres çalışıyor mu; çalışıyorsa modeller. */
    fun modelleriSor(adres: String, anahtar: String): Result<List<String>> = runCatching {
        val y = Ag.gonder(SohbetBicimi.modellerAdresi(adres), anahtar, null, 30_000)
        val l = if (y.durum in 200..299) SohbetBicimi.modeller(y.metin) else null
        l ?: throw java.io.IOException(
            when (SohbetBicimi.coz(y)) {
                SohbetBicimi.Sonuc.AnahtarGecersiz -> "Anahtar geçersiz."
                SohbetBicimi.Sonuc.AgYok -> "İnternet yok."
                else -> "Sunucu cevap vermedi (${y.durum})."
            },
        )
    }

    /** Ayar değişti: dinlenen modeller yeniden denenebilir. */
    fun ayarDegisti() = dinlenen.clear()

    /** Ücretsiz haklar Pasifik saatiyle gece yarısı yenilenir. */
    fun bugun(): String = ZonedDateTime.now(PASIFIK).toLocalDate().toString()
    private fun yarin(): Long = ZonedDateTime.now(PASIFIK).toLocalDate().plusDays(1).atStartOfDay(PASIFIK).toInstant().toEpochMilli()

    private val PASIFIK = ZoneId.of("America/Los_Angeles")
    private const val SURE_SN = 90
}
