package tr.mehaz.app.tercume

import android.content.Context
import android.util.Log
import tr.mehaz.app.IlimDallari
import tr.mehaz.app.ag.Yardimci
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Okuyucudaki sayfanın tercümesi (K99): önce telefonda saklanan, yoksa yardımcı uygulamayla yapay zekâdan. Yalnız kitap
 * sayfasının metni ve kitabın adı gider; not, soru, vurgu gitmez. Bir model yoğunsa ya da hakkı bittiyse sıradaki denenir.
 */
object TercumeServisi {
    sealed interface Yanit {
        data class Hazir(val json: String) : Yanit
        /** [ayar]: Ayarlar › Tercüme'de bir şey eksik. */
        data class Olmadi(val mesaj: String, val ayar: Boolean = false) : Yanit
    }

    /** [onden]: okunan sayfadan sonrakinin hazırlığı; yedek modele koşturmaz, hakkı boşa harcamaz. */
    class Istek(
        val kitap: String, val sayfa: Int, val gorunus: Gorunus, val paragraflar: List<Paragraf>,
        val onceki: String?, val bab: String?, val onden: Boolean, val yenile: Boolean,
    )

    private val isci = Executors.newFixedThreadPool(3)
    private val havuz = Executors.newCachedThreadPool()
    private val suren = ConcurrentHashMap<String, CompletableFuture<Yanit>>()
    /** Dinlenen model → yeniden denenebileceği an (epoch ms) ve günlük hak mı bitti. */
    private val dinlenen = ConcurrentHashMap<String, Pair<Long, Boolean>>()

    private class Durdu(mesaj: String, val ayar: Boolean = false) : Exception(mesaj)

    fun iste(c: Context, i: Istek): CompletableFuture<Yanit> {
        val app = c.applicationContext
        val ozet = TercumeMetni.ozet(i.paragraflar)
        val anahtar = "${i.kitap}/${i.sayfa}/${i.gorunus.kod}/$ozet"
        val yeni = CompletableFuture<Yanit>()
        // Önden hazırlanan sayfaya gelindiyse ikinci istek gitmez; süren iş beklenir.
        suren.putIfAbsent(anahtar, yeni)?.let { return it }
        isci.execute {
            val r = try {
                (if (i.yenile) null else sakli(app, i, ozet))?.let { Yanit.Hazir(it) } ?: cevir(app, i, ozet)
            } catch (e: Durdu) {
                Yanit.Olmadi(e.message!!, e.ayar)
            } catch (e: Yardimci.YardimciYok) {
                Yanit.Olmadi(e.message!!, ayar = true)
            } catch (e: Throwable) {
                Log.e(ETIKET, "Tercüme yapılamadı", e)
                Yanit.Olmadi("Tercüme alınamadı.")
            }
            suren.remove(anahtar)
            yeni.complete(r)
        }
        return yeni
    }

    private fun sakli(app: Context, i: Istek, ozet: String): String? =
        KutuphaneDeposu.vt(app).tek("SELECT body FROM page_tr WHERE book_id=? AND page_no=? AND view=? AND source=?", i.kitap, i.sayfa, i.gorunus.kod, ozet) { it.metin(0) }
            ?.takeIf(TercumeMetni::gecerliMi)

    private fun cevir(app: Context, i: Istek, ozet: String): Yanit {
        val b = TercumeAyari.baglanti(app) ?: throw Durdu("Tercüme için anahtar gir.", ayar = true)
        val hedef = TercumeMetni.cevrilecek(i.paragraflar)
        if (hedef.isEmpty()) return Yanit.Hazir("[]")
        val kayit = KutuphaneDeposu.kitaplik(app).kitap(i.kitap) ?: throw Durdu("Kitap bulunamadı.")
        val baglam = KitapBaglami(kayit.arapcaBaslik ?: kayit.baslik, kayit.muellif, kayit.dal?.let(::dalYolu), i.bab?.take(200))
        val sistem = TercumeMetni.sistem(i.gorunus)
        var model = ""
        val sonuc = ArrayList<Pair<TercumeMetni.Parca, Any?>>()
        for ((n, istek) in TercumeMetni.istekler(hedef, i.gorunus).withIndex()) {
            val onceki = if (n == 0) i.onceki else sonuc.lastOrNull()?.first?.metin
            fun al(l: List<TercumeMetni.Parca>): List<Any?> {
                val (m, metin) = sor(app, b, sistem, TercumeMetni.soru(baglam, onceki, l), hizli = !i.onden)
                model = m
                return TercumeMetni.ayir(metin, l.size).mapIndexed { k, t -> t?.let { denetle(i.gorunus, l[k].metin, it) } }
            }
            val ilk = al(istek).toMutableList()
            // Atlanan ya da kısaltılan paragraflar bir kez daha, yalnız kendileri istenir.
            val eksik = ilk.indices.filter { ilk[it] == null }
            if (eksik.isNotEmpty()) runCatching { al(eksik.map { istek[it] }) }.getOrNull()?.forEachIndexed { k, s -> ilk[eksik[k]] = s }
            istek.forEachIndexed { k, p -> sonuc += p to ilk[k] }
        }
        if (sonuc.all { it.second == null }) throw Durdu("Tercüme alınamadı.")
        val json = TercumeMetni.yaz(sonuc.groupBy { it.first.blok }.map { (blok, l) -> birlestir(blok, l) })
        runCatching {
            KutuphaneDeposu.vt(app).calistir(
                "INSERT OR REPLACE INTO page_tr(book_id,page_no,view,source,model,body,created_at) VALUES(?,?,?,?,?,?,?)",
                i.kitap, i.sayfa, i.gorunus.kod, ozet, model, json, System.currentTimeMillis(),
            )
        }.onFailure { Log.w(ETIKET, "Tercüme saklanamadı", it) }
        return Yanit.Hazir(json)
    }

    private fun denetle(g: Gorunus, asil: String, cevap: String): Any? =
        if (g == Gorunus.AKICI) cevap.takeIf { TercumeMetni.akiciUygun(asil, it) } else KirikMana.hizala(asil, cevap)

    @Suppress("UNCHECKED_CAST")
    private fun birlestir(blok: Int, l: List<Pair<TercumeMetni.Parca, Any?>>): TercumeMetni.Sonuc = when {
        l.all { it.second == null } -> TercumeMetni.Sonuc(blok, null, null)
        l.any { it.second is String } -> TercumeMetni.Sonuc(blok, l.mapNotNull { it.second as? String }.joinToString(" "), null)
        // Alınamayan parça manasız ibare olarak görünür; paragraf eksik gösterilmez.
        else -> TercumeMetni.Sonuc(blok, null, l.flatMap { (p, s) -> s as? List<KirikMana.Satir> ?: listOf(KirikMana.Satir(p.metin, null)) })
    }

    private fun dalYolu(id: String): String? = IlimDallari.all.firstNotNullOfOrNull { d ->
        if (d.id == id) d.title else d.children.firstOrNull { it.id == id }?.let { "${d.title} › ${it.title}" }
    }

    /**
     * Modelleri sırayla dener; [hizli] ise [YEDEK_SN] içinde cevap gelmeyince beklemeden sıradakini de başlatır, ilk gelen
     * alınır. Dönen: cevabı veren model ve metin.
     */
    private fun sor(app: Context, b: Baglanti, sistem: String, soru: String, hizli: Boolean): Pair<String, String> {
        val simdi = System.currentTimeMillis()
        val bosta = b.modeller.filter { (dinlenen[it]?.first ?: 0) <= simdi }
        if (bosta.isEmpty()) {
            if (b.modeller.all { dinlenen[it]?.second == true }) throw Durdu("Bugünkü tercüme hakkı bitti; yarın yenilenir.")
            throw Durdu("Tercüme sunucusu yoğun; biraz sonra dene.")
        }
        val bitenler = ExecutorCompletionService<Pair<String, SohbetBicimi.Sonuc>>(havuz)
        var sira = 0
        var bekleyen = 0
        fun baslat() {
            val m = bosta[sira++]
            bekleyen++
            bitenler.submit { m to gonder(app, b, m, sistem, soru) }
        }
        baslat()
        while (bekleyen > 0) {
            val f = bitenler.poll(if (hizli && sira < bosta.size) YEDEK_SN else SURE_SN + 20L, TimeUnit.SECONDS)
            if (f == null) {
                if (hizli && sira < bosta.size) { baslat(); continue }
                break
            }
            bekleyen--
            val (m, s) = try { f.get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }
            when (s) {
                is SohbetBicimi.Sonuc.Metin -> return m to s.metin
                SohbetBicimi.Sonuc.AnahtarGecersiz -> throw Durdu("Anahtar geçersiz.", ayar = true)
                SohbetBicimi.Sonuc.AgYok -> throw Durdu("İnternet yok.")
                is SohbetBicimi.Sonuc.Gecici -> dinlenen[m] = (if (s.bugunluk) yarin() else System.currentTimeMillis() + 60_000) to s.bugunluk
                SohbetBicimi.Sonuc.Uymadi -> dinlenen[m] = (System.currentTimeMillis() + 600_000) to false
            }
            if (bekleyen == 0 && sira < bosta.size) baslat()
        }
        throw Durdu("Tercüme sunucusu yoğun; biraz sonra dene.")
    }

    private fun gonder(app: Context, b: Baglanti, model: String, sistem: String, soru: String): SohbetBicimi.Sonuc {
        fun bir(ek: Map<String, Any?>) = SohbetBicimi.coz(
            Yardimci.gonder(app, SohbetBicimi.tercumeAdresi(b.adres), b.anahtar, SohbetBicimi.govde(model, sistem, soru, ek), SURE_SN * 1000),
        )
        val r = bir(b.ek)
        // Her model her ek ayarı kabul etmez.
        return if (r == SohbetBicimi.Sonuc.Uymadi && b.ek.isNotEmpty()) bir(emptyMap()) else r
    }

    /** Ayar sayfası: anahtar ve adres çalışıyor mu; çalışıyorsa modeller. */
    fun modelleriSor(c: Context, adres: String, anahtar: String): Result<List<String>> = runCatching {
        val y = Yardimci.gonder(c.applicationContext, SohbetBicimi.modellerAdresi(adres), anahtar, null, 30_000)
        val l = if (y.tamam) SohbetBicimi.modeller(y.metin) else null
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
    private fun yarin(): Long = ZonedDateTime.now(ZoneId.of("America/Los_Angeles")).toLocalDate().plusDays(1).atStartOfDay(ZoneId.of("America/Los_Angeles")).toInstant().toEpochMilli()

    private const val SURE_SN = 90
    private const val YEDEK_SN = 25L
    private const val ETIKET = "Tercume"
}
