package tr.mehaz.app.kutuphane

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.ag.Ag
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.kitap.SamileKitabi
import tr.mehaz.app.yz.Anahtarlik
import java.io.File
import java.io.IOException
import java.net.URLEncoder

/**
 * Kullanıcının kendi Hugging Face kitap deposu (4.3.0, K106). Salt okunur anahtarla bağlanır; uygulama depoya hiçbir şey yazmaz.
 * Şamile arşivinin kopyası da buradaysa kitaplar önce buradan iner.
 */
object KitapDeposu {
    private const val ETIKET = "KitapDeposu"
    private const val API = "https://${Ag.HF}/api"
    /** Anahtar sayfası, adı ve türü seçilmiş olarak açılır. */
    const val ANAHTAR_SAYFASI = "https://${Ag.HF}/settings/tokens/new?tokenType=read&displayName=mehaz-okuma"
    private const val EN_COK_SAYFA = 50
    private const val ESKIME_MS = 5 * 60_000L

    private fun kayit(c: Context) = c.getSharedPreferences("depo", Context.MODE_PRIVATE)
    private fun dosya(c: Context) = File(c.filesDir, "depo.json")

    class Liste(val kitaplar: List<DepoKitabi>, val klasorler: List<String>, val zaman: Long)

    /** Son okunan liste; internetsiz de görünür. */
    var liste: Liste? by mutableStateOf(null)
        private set
    var suruyor by mutableStateOf(false)
        private set
    /** Son yenilemenin sorunu. */
    var hata: String? by mutableStateOf(null)
        private set
    /** Bağlanınca ve ayrılınca değişir. */
    var surum by mutableStateOf(0)
        private set

    /** "kullanıcı/depo"; bağlı değilse null. */
    fun ad(c: Context): String? = kayit(c).getString("ad", null)
    fun bagli(c: Context): Boolean = ad(c) != null && kayit(c).contains("anahtar")
    fun anahtar(c: Context): String? = Anahtarlik.oku(kayit(c), "anahtar")

    private fun yol(y: String) = y.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    private fun kok(ad: String) = "https://${Ag.HF}/datasets/$ad/resolve/main/"
    fun adres(c: Context, yol: String): String? = ad(c)?.let { kok(it) + yol(yol) }
    fun adres(c: Context, k: SamileKitabi): String? = adres(c, k.yol)

    private class Olmadi(mesaj: String) : IOException(mesaj)

    private fun sor(adres: String, anahtar: String): Ag.Cevap {
        val c = Ag.bilgi(adres, anahtar)
        throw Olmadi(
            when (c.durum) {
                in 200..299 -> return c
                401, 403 -> "Anahtar geçersiz."
                404 -> "Depo bulunamadı."
                429 -> "Sunucu yoğun."
                Ag.AG_YOK -> "İnternet yok."
                else -> "Bağlantı kurulamadı."
            },
        )
    }

    /** Ağ ve dosya işleri sırayla burada yürür; sonuç [liste], [hata] ve [surum]'dedir. */
    private val isci = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "kitap-deposu").apply { isDaemon = true } }

    private fun calistir(is_: () -> Unit) {
        suruyor = true
        isci.execute {
            hata = try {
                is_()
                null
            } catch (e: Olmadi) {
                e.message
            } catch (e: Exception) {
                Log.w(ETIKET, "depo okunamadı", e)
                "Bağlantı kurulamadı."
            } finally {
                suruyor = false
            }
        }
    }

    /** Anahtarı dener, içinde [DepoKitabi.KOK] klasörü olan depoyu bulur ve bağlar. */
    fun bagla(context: Context, anahtar: String) = calistir {
        val c = context.applicationContext
        val kim = MiniJson.oku(sor("$API/whoami-v2", anahtar).metin) as Map<*, *>
        if (yazabilir(kim)) throw Olmadi("Bu yükleme anahtarı, Read türünde oluştur.")
        val kullanici = kim["name"] as? String ?: throw Olmadi("Anahtar geçersiz.")
        val depolar = (MiniJson.oku(sor("$API/datasets?author=${URLEncoder.encode(kullanici, "UTF-8")}&limit=100", anahtar).metin) as List<*>).mapNotNull { (it as? Map<*, *>)?.get("id") as? String }
        val ad = depolar.firstOrNull { Ag.bilgi("$API/datasets/$it/tree/main/${DepoKitabi.KOK}", anahtar).durum in 200..299 } ?: throw Olmadi("${DepoKitabi.KOK} klasörü bulunamadı.")
        Anahtarlik.yaz(kayit(c), "anahtar", anahtar)
        kayit(c).edit().putString("ad", ad).commit()
        surum++
        oku(c, ad, anahtar)
    }

    /** Anahtar depoya yazabiliyor mu (`whoami-v2` cevabı). Yapay zekâ çağırma yetkisi ("inference.serverless.write") hiçbir şey yazmaz, engel değildir. */
    internal fun yazabilir(kim: Map<*, *>): Boolean {
        val a = (kim["auth"] as? Map<*, *>)?.get("accessToken") as? Map<*, *> ?: return false
        fun izinler(o: Any?): List<String> = when (o) { is Map<*, *> -> o.values.flatMap(::izinler); is List<*> -> o.flatMap(::izinler); is String -> listOf(o); else -> emptyList() }
        return a["role"] == "write" || izinler(a["fineGrained"]).any { !it.startsWith("inference.") && (it.endsWith(".write") || it.endsWith(".manage")) }
    }

    fun ayril(c: Context) {
        kayit(c).edit().clear().apply()
        dosya(c).delete()
        liste = null
        hata = null
        surum++
    }

    /** Saklanan listeyi gösterir; eskimişse yeniler. Sayfa açılınca çağrılır. */
    fun ac(context: Context) {
        val c = context.applicationContext
        isci.execute {
            if (liste == null) liste = runCatching {
                val m = MiniJson.oku(dosya(c).readText()) as Map<*, *>
                val k = (m["kitaplar"] as List<*>).map { val l = it as List<*>; DepoKitabi(l[0] as String, (l[1] as Number).toLong()) }
                Liste(k, (m["klasorler"] as List<*>).map { it as String }, (m["zaman"] as Number).toLong())
            }.getOrNull()
            if (System.currentTimeMillis() - (liste?.zaman ?: 0) !in 0..ESKIME_MS) yenile(c)
        }
    }

    fun yenile(context: Context) = calistir {
        val c = context.applicationContext
        val ad = ad(c)
        if (ad != null) oku(c, ad, anahtar(c) ?: run { surum++; throw Olmadi("Anahtar açılamadı; yeniden gir.") })
    }

    private fun oku(c: Context, ad: String, anahtar: String) {
        val kitaplar = ArrayList<DepoKitabi>()
        val klasorler = ArrayList<String>()
        var a: String? = "$API/datasets/$ad/tree/main/${DepoKitabi.KOK}?recursive=true"
        var sayfa = 0
        while (a != null && sayfa++ < EN_COK_SAYFA) {
            val r = sor(a, anahtar)
            val (k, d) = DepoKitabi.oku(r.metin)
            kitaplar += k
            klasorler += d
            a = r.sonraki
        }
        val l = Liste(kitaplar, DepoKitabi.sirala(klasorler + kitaplar.map { it.klasor }.filter { it.isNotEmpty() }), System.currentTimeMillis())
        dosya(c).writeText(MiniJson.yaz(linkedMapOf("zaman" to l.zaman, "klasorler" to l.klasorler, "kitaplar" to l.kitaplar.map { listOf(it.yol, it.boyut) })))
        // Bu sırada depo ayrıldıysa liste gösterilmez.
        if (bagli(c)) liste = l else dosya(c).delete()
    }

    /**
     * Kütüphanedeki kitapların depodaki yolları. Dosya depoda başka klasöre taşındıysa adından tanınır.
     */
    fun eklenenler(c: Context): Set<String> {
        val kayitli = KutuphaneDeposu.yazici.submit<Set<String>> {
            KutuphaneDeposu.vt(c).sorgu("SELECT DISTINCT repo_path FROM book WHERE repo_path IS NOT NULL") { it.metin(0) ?: "" }.toSet()
        }.get()
        return eslestir(kayitli, liste?.kitaplar.orEmpty())
    }

    internal fun eslestir(kayitli: Set<String>, kitaplar: List<DepoKitabi>): Set<String> {
        val depodaki = kitaplar.mapTo(HashSet()) { it.yol }
        val tasinan = (kayitli - depodaki).mapTo(HashSet()) { it.substringAfterLast('/') }
        return kitaplar.filter { it.yol in kayitli || it.yol.substringAfterLast('/') in tasinan }.mapTo(HashSet()) { it.yol }
    }
}
