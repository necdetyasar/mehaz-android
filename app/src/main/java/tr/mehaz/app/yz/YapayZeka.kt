package tr.mehaz.app.yz

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.ag.Ag
import tr.mehaz.app.core.database.MiniJson
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Yapay zekânın üç işi (K101); [kod] sağlayıcı tarifindeki model listesinin adıdır. */
enum class YzIsi(val kod: String) { TERCUME("tercume"), SOR("sor"), HAZIRLIK("hazirlik") }

/** Sağlayıcının ayar sayfasında görünen hâli; [ETKIN] tektir, hakkı dolunca kendiliğinden sıradakine geçer. */
enum class SaglayiciHali { ANAHTAR_YOK, KAPALI, HATALI, BAKIYE, DOLU, ETKIN, SIRADA }

/**
 * Yapay zekâya giden tek yol (K99, K101): Tercüme, Sor ve hazırlık. Kitap sayfası ve Sor'a yazılan soru gider; not, vurgu ve
 * Defterim'in hiçbir kaydı gitmez (`YzGizlilikTest` denetler). Bir model yoğunsa ya da hakkı bittiyse sıradaki, sağlayıcının hepsi
 * bittiyse sıradaki sağlayıcı denenir (K102).
 */
object YapayZeka {
    enum class Sebep { ANAHTAR, AG, HAK, YOGUN }
    class Durdu(val sebep: Sebep, mesaj: String) : Exception(mesaj)

    private val havuz = Executors.newCachedThreadPool()

    private enum class Neden { YOGUN, GUNLUK, BAKIYE, ANAHTAR }
    private class Dinlenme(val kadar: Long, val neden: Neden)
    /** Dinlenen model (adres ve ad; sağlayıcının hepsi için [HEPSI]) → yeniden denenebileceği an ve sebebi. */
    private val dinlenen = ConcurrentHashMap<Pair<String, String>, Dinlenme>()
    private fun dinlenme(adres: String, model: String): Dinlenme? =
        (dinlenen[adres to HEPSI] ?: dinlenen[adres to model])?.takeIf { it.kadar > System.currentTimeMillis() }

    /** Sağlayıcıların hâli ya da kullanımı değişince artar (ayar sayfası bununla yenilenir). */
    var surum by mutableStateOf(0)
        private set
    private fun degisti() { Handler(Looper.getMainLooper()).post { surum++ } }

    /**
     * Açık sağlayıcıların modellerini sırayla dener. [yedekSn] verilirse o sürede cevap gelmeyince beklemeden sıradakini de başlatır,
     * ilk gelen alınır. [json]: cevap JSON istenir. Dönen: cevabı veren model ve metin. Bekletir; ana iş parçacığında çağrılmaz.
     */
    fun sor(app: Context, i: YzIsi, sistem: String, soru: String, yedekSn: Long?, json: Boolean = false): Pair<String, String> {
        hatirla(app)
        val l = YzAyari.baglantilar(app, i)
        val acik = l.filterNot { YzKullanim.sinirda(app, it.tarif) }
        if (acik.isEmpty() && l.isNotEmpty()) throw Durdu(Sebep.HAK, "Günlük harcama sınırı doldu.")
        acik.forEach { listeTazele(app, it) }
        return try {
            sirayla(acik, yedekSn) { b, m -> gonder(b, m, sistem, soru, json).also { YzKullanim.ekle(app, b.tarif, m, it) } }
        } finally {
            sakla(app)
        }
    }

    internal fun sirayla(l: List<Baglanti>, yedekSn: Long?, gonder: (Baglanti, String) -> SohbetBicimi.Sonuc): Pair<String, String> {
        if (l.isEmpty()) throw Durdu(Sebep.ANAHTAR, "Yapay zekâ anahtarı yok.")
        // Ulaşılamayan sağlayıcının öteki modelleri denenmez; öteki sağlayıcı denenir.
        val ulasilmayan = ConcurrentHashMap<Baglanti, Boolean>()
        val kalan = ArrayDeque(l.flatMap { b -> b.modeller.map { b to it } })
        fun siradaki(): Pair<Baglanti, String>? {
            while (true) {
                val (b, m) = kalan.removeFirstOrNull() ?: return null
                if (!ulasilmayan.containsKey(b) && dinlenme(b.adres, m) == null) return b to m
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
            fun dinlen(model: String, kadar: Long, neden: Neden) { dinlenen[b.adres to model] = Dinlenme(kadar, neden) }
            val simdi = System.currentTimeMillis()
            when (s) {
                is SohbetBicimi.Sonuc.Metin -> return m to s.metin
                SohbetBicimi.Sonuc.AnahtarGecersiz -> dinlen(HEPSI, simdi + SAAT_MS, Neden.ANAHTAR)
                SohbetBicimi.Sonuc.BakiyeYok -> dinlen(HEPSI, simdi + SAAT_MS, Neden.BAKIYE)
                is SohbetBicimi.Sonuc.AgYok -> ulasilmayan[b] = s.internetYok
                is SohbetBicimi.Sonuc.Gecici ->
                    if (!s.bugunluk) dinlen(m, simdi + 60_000, Neden.YOGUN)
                    // OpenRouter'ın günlük hakkı bütün ücretsiz modellerin ortağıdır; başarısız istek de haktan düşer.
                    else for (x in if (m.endsWith(UCRETSIZ)) b.modeller.filter { it.endsWith(UCRETSIZ) } else listOf(m)) dinlen(x, b.tarif.yarin(), Neden.GUNLUK)
                SohbetBicimi.Sonuc.Uymadi -> dinlen(m, simdi + 600_000, Neden.YOGUN)
            }
            if (bekleyen == 0) baslat()
        }
        val haller = l.map { it to hal(it.adres, it.modeller) }
        throw when {
            haller.all { it.second?.neden == Neden.ANAHTAR } -> Durdu(Sebep.ANAHTAR, "Anahtar geçersiz.")
            ulasilmayan.isNotEmpty() -> Durdu(Sebep.AG, if (ulasilmayan.values.all { it }) "İnternet yok." else "Bağlantı kurulamadı.")
            haller.filter { it.second?.neden != Neden.ANAHTAR }.let { h -> h.all { it.second != null } && h.all { it.second!!.neden == Neden.BAKIYE } } -> Durdu(Sebep.HAK, "Yapay zekâ hesabında bakiye yok.")
            haller.all { it.second != null } -> Durdu(Sebep.HAK, "Yapay zekâ hakkı doldu · ${saat(haller.filter { it.second!!.neden == Neden.GUNLUK }.minOf { it.second!!.kadar })}")
            else -> Durdu(Sebep.YOGUN, "Yapay zekâ sunucusu yoğun; biraz sonra dene.")
        }
    }

    /** Sağlayıcı şimdi kullanılamıyorsa sebebi ve ne zaman açılacağı; kısa süreli yoğunluk sayılmaz. */
    private fun hal(adres: String, modeller: List<String>): Dinlenme? {
        val l = modeller.map { dinlenme(adres, it) ?: return null }
        if (l.any { it.neden == Neden.YOGUN }) return null
        return l.minBy { it.kadar }
    }

    /** Telefonun saatiyle "10.00". */
    fun saat(an: Long): String {
        val z = ZonedDateTime.ofInstant(Instant.ofEpochMilli(an), ZoneId.systemDefault())
        return "%02d.%02d".format(z.hour, z.minute)
    }

    private fun gonder(b: Baglanti, model: String, sistem: String, soru: String, json: Boolean): SohbetBicimi.Sonuc {
        val bicim = b.tarif.bicim
        fun bir(ek: Map<String, Any?>, json: Boolean) = SohbetBicimi.coz(
            Ag.gonder(SohbetBicimi.sohbetAdresi(b.adres, bicim), SohbetBicimi.basliklar(bicim, b.anahtar), SohbetBicimi.govde(model, sistem, soru, ek, bicim, json), SURE_SN * 1000),
        )
        val ek = b.ek(model)
        val r = bir(ek, json)
        // Her model her ek ayarı kabul etmez.
        return if (r == SohbetBicimi.Sonuc.Uymadi && (ek.isNotEmpty() || json)) bir(emptyMap(), false) else r
    }

    // ------------------------------------------------------------ ayar sayfası

    class Gorunen(val tarif: SaglayiciTarifi, val hal: SaglayiciHali, val kadar: Long?, val kullanim: YzKullanim.Gun)

    /** Bütün sağlayıcılar, sırayla, şimdiki hâlleriyle. */
    fun haller(c: Context): List<Gorunen> {
        hatirla(c)
        var etkin = false
        return YzAyari.saglayicilar(c).map { s ->
            // Anahtar burada çözülmez; yalnız var mı diye bakılır.
            val m = if (YzAyari.adres(c, s).isEmpty()) emptyList() else YzAyari.modeller(c, s, YzIsi.TERCUME)
            val d = if (m.isEmpty()) null else hal(YzAyari.adres(c, s), m)
            val (h, kadar) = when {
                !YzAyari.anahtarVar(c, s) -> SaglayiciHali.ANAHTAR_YOK to null
                !YzAyari.acik(c, s) -> SaglayiciHali.KAPALI to null
                d?.neden == Neden.ANAHTAR -> SaglayiciHali.HATALI to null
                d?.neden == Neden.BAKIYE -> SaglayiciHali.BAKIYE to null
                d != null -> SaglayiciHali.DOLU to d.kadar
                YzKullanim.sinirda(c, s) -> SaglayiciHali.DOLU to s.yarin()
                m.isEmpty() || etkin -> SaglayiciHali.SIRADA to null
                else -> { etkin = true; SaglayiciHali.ETKIN to null }
            }
            Gorunen(s, h, kadar, YzKullanim.bugun(c, s))
        }
    }

    /**
     * Anahtar ve adres çalışıyor mu: modeller okunur, sonra gerçekten cevap yazdırılır (model listesi anahtarsız da açılabildiği için
     * tek başına yetmez). Bekletir; olmadıysa sebebi.
     */
    fun dene(c: Context, s: SaglayiciTarifi): String? = try {
        dinlenen.keys.removeIf { it.first == YzAyari.adres(c, s) }
        val b = YzAyari.adres(c, s).ifEmpty { throw java.io.IOException("Adres yok.") }
        val anahtar = YzAyari.anahtar(c, s) ?: throw java.io.IOException("Anahtar yok.")
        val l = modelleriSor(s, b, anahtar)
        YzAyari.listeYaz(c, s, l)
        val baglanti = YzAyari.baglanti(c, s, YzIsi.TERCUME) ?: throw java.io.IOException("Model seç.")
        sirayla(listOf(baglanti), null) { x, m -> gonder(x, m, "Kısa cevap ver.", "Yalnız \"tamam\" yaz.", false) }
        null
    } catch (e: Durdu) {
        e.message
    } catch (e: java.io.IOException) {
        e.message
    } finally {
        sakla(c)
    }

    private fun modelleriSor(s: SaglayiciTarifi, adres: String, anahtar: String): List<SunulanModel> {
        val y = Ag.gonder(SohbetBicimi.modellerAdresi(adres, s.bicim), SohbetBicimi.basliklar(s.bicim, anahtar), null, 30_000)
        val l = if (y.durum in 200..299) SohbetBicimi.modeller(y.metin) else null
        return l ?: throw java.io.IOException(
            when (SohbetBicimi.coz(y)) {
                SohbetBicimi.Sonuc.AnahtarGecersiz -> {
                    dinlenen[adres to HEPSI] = Dinlenme(System.currentTimeMillis() + SAAT_MS, Neden.ANAHTAR)
                    "Anahtar geçersiz."
                }
                is SohbetBicimi.Sonuc.AgYok -> if (y.durum == Ag.AG_YOK) "İnternet yok." else "Bağlantı kurulamadı."
                else -> "Sunucu cevap vermedi (${y.durum})."
            },
        )
    }

    /** Sağlayıcının model listesi günde bir arkada yenilenir; yeni çıkan sürüme böyle geçilir. */
    private fun listeTazele(app: Context, b: Baglanti) {
        val l = YzAyari.liste(app, b.tarif)
        if (System.currentTimeMillis() - (l?.zaman ?: 0) in 0 until GUN_MS || !tazelenen.add(b.tarif.kimlik)) return
        havuz.execute {
            try {
                YzAyari.listeYaz(app, b.tarif, modelleriSor(b.tarif, b.adres, b.anahtar))
            } catch (e: java.io.IOException) {
                Log.w(ETIKET, "model listesi okunamadı: ${e.message}")
            } finally {
                tazelenen.remove(b.tarif.kimlik)
            }
        }
    }
    private val tazelenen: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Ayar değişti: dinlenen modeller yeniden denenebilir. */
    fun ayarDegisti() = dinlenen.clear()

    // ------------------------------------------------------------ uygulama kapanınca da bilinsin

    private fun kayit(c: Context) = c.getSharedPreferences("yz-durum", Context.MODE_PRIVATE)
    private var hatirlandi = false

    @Synchronized private fun hatirla(c: Context) {
        if (hatirlandi) return
        hatirlandi = true
        runCatching {
            for (o in MiniJson.oku(kayit(c).getString("dinlenen", null) ?: return) as List<*>) {
                val l = o as List<*>
                dinlenen.putIfAbsent(l[0] as String to l[1] as String, Dinlenme((l[2] as Number).toLong(), Neden.valueOf(l[3] as String)))
            }
        }
    }

    private fun sakla(c: Context) {
        val simdi = System.currentTimeMillis()
        val l = dinlenen.entries.filter { it.value.neden != Neden.YOGUN && it.value.kadar > simdi }.map { (k, v) -> listOf(k.first, k.second, v.kadar, v.neden.name) }
        kayit(c).edit().putString("dinlenen", MiniJson.yaz(l)).apply()
        degisti()
    }

    /** Kitap hazırlığının günlük sayacı Gemini'nin gününe göredir. */
    fun bugun(): String = ZonedDateTime.now(ZoneId.of("America/Los_Angeles")).toLocalDate().toString()

    private const val ETIKET = "YapayZeka"
    private const val HEPSI = "*"
    private const val UCRETSIZ = ":free"
    private const val SURE_SN = 90
    private const val SAAT_MS = 3_600_000L
    private const val GUN_MS = 24 * SAAT_MS
}

/** Sağlayıcıların bugünkü kullanımı: istek sayısı ve sunucunun bildirdiği parçalardan (token) hesaplanan yaklaşık ücret. */
object YzKullanim {
    class Gun(val istek: Int, /** Doların milyonda biri. */ val ucret: Long)

    private fun kayit(c: Context) = c.getSharedPreferences("yz-durum", Context.MODE_PRIVATE)

    fun bugun(c: Context, s: SaglayiciTarifi): Gun {
        val k = kayit(c)
        return if (k.getString("gun-${s.kimlik}", null) != s.bugun()) Gun(0, 0) else Gun(k.getInt("istek-${s.kimlik}", 0), k.getLong("ucret-${s.kimlik}", 0))
    }

    @Synchronized internal fun ekle(c: Context, s: SaglayiciTarifi, model: String, r: SohbetBicimi.Sonuc) {
        if (r !is SohbetBicimi.Sonuc.Metin) return
        val g = bugun(c, s)
        kayit(c).edit().putString("gun-${s.kimlik}", s.bugun()).putInt("istek-${s.kimlik}", g.istek + 1)
            .putLong("ucret-${s.kimlik}", g.ucret + s.ucret(model, r.giren, r.cikan, YzAyari.liste(c, s)?.modeller)).apply()
    }

    fun sinirda(c: Context, s: SaglayiciTarifi): Boolean = YzAyari.sinir(c, s).let { it > 0 && bugun(c, s).ucret >= it * 10_000L }

    /** "62 istek" ya da "8 istek · 1 sent". */
    fun yazi(g: Gun): String {
        val u = when {
            g.ucret <= 0 -> null
            g.ucret < 10_000 -> "1 sentten az"
            g.ucret < 1_000_000 -> "${g.ucret / 10_000} sent"
            else -> "%.2f dolar".format(java.util.Locale.forLanguageTag("tr"), g.ucret / 1_000_000.0)
        }
        return listOfNotNull("${g.istek} istek", u).joinToString(" · ")
    }
}
