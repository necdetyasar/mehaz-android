package tr.mehaz.app.tercume

import android.content.Context
import android.util.Log
import tr.mehaz.app.IlimDallari
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.yz.YapayZeka
import tr.mehaz.app.yz.YzIsi
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Okuyucudaki sayfanın tercümesi (K99): önce telefonda saklanan, yoksa yapay zekâdan. Yalnız kitap
 * sayfasının metni ve kitabın adı gider; not ve vurgu gitmez.
 */
object TercumeServisi {
    sealed interface Yanit {
        data class Hazir(val json: String) : Yanit
        /** [ayar]: Ayarlar › Yapay zekâ'da bir şey eksik. */
        data class Olmadi(val mesaj: String, val ayar: Boolean = false) : Yanit
    }

    /** [onden]: okunan sayfadan sonrakinin hazırlığı; yedek modele koşturmaz, hakkı boşa harcamaz. */
    class Istek(
        val kitap: String, val sayfa: Int, val paragraflar: List<Paragraf>,
        val onceki: String?, val bab: String?, val onden: Boolean, val yenile: Boolean,
    )

    private val isci = Executors.newFixedThreadPool(3)
    private val suren = ConcurrentHashMap<String, CompletableFuture<Yanit>>()

    private class Durdu(mesaj: String) : Exception(mesaj)

    fun iste(c: Context, i: Istek): CompletableFuture<Yanit> {
        val app = c.applicationContext
        val ozet = TercumeMetni.ozet(i.paragraflar)
        val anahtar = "${i.kitap}/${i.sayfa}/$ozet"
        val yeni = CompletableFuture<Yanit>()
        // Önden hazırlanan sayfaya gelindiyse ikinci istek gitmez; süren iş beklenir.
        suren.putIfAbsent(anahtar, yeni)?.let { return it }
        isci.execute {
            val r = try {
                (if (i.yenile) null else sakli(app, i, ozet))?.let { Yanit.Hazir(it) } ?: cevir(app, i, ozet)
            } catch (e: YapayZeka.Durdu) {
                Yanit.Olmadi(e.message!!, e.sebep == YapayZeka.Sebep.ANAHTAR)
            } catch (e: Durdu) {
                Yanit.Olmadi(e.message!!)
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
        KutuphaneDeposu.vt(app).tek("SELECT body FROM page_tr WHERE book_id=? AND page_no=? AND view=? AND source=?", i.kitap, i.sayfa, GORUNUS, ozet) { it.metin(0) }
            ?.takeIf(TercumeMetni::gecerliMi)

    private fun cevir(app: Context, i: Istek, ozet: String): Yanit {
        val hedef = TercumeMetni.cevrilecek(i.paragraflar)
        if (hedef.isEmpty()) return Yanit.Hazir("[]")
        val kayit = KutuphaneDeposu.kitaplik(app).kitap(i.kitap) ?: throw Durdu("Kitap bulunamadı.")
        val baglam = KitapBaglami(kayit.arapcaBaslik ?: kayit.baslik, kayit.muellif, kayit.dal?.let(::dalYolu), i.bab?.take(200))
        var model = ""
        val sonuc = ArrayList<Pair<TercumeMetni.Parca, List<KirikMana.Satir>?>>()
        for ((n, istek) in TercumeMetni.istekler(hedef).withIndex()) {
            val onceki = if (n == 0) i.onceki else sonuc.lastOrNull()?.first?.metin
            fun al(l: List<TercumeMetni.Parca>): List<List<KirikMana.Satir>?> {
                val (m, metin) = YapayZeka.sor(app, YzIsi.TERCUME, TercumeMetni.SISTEM, TercumeMetni.soru(baglam, onceki, l), if (i.onden) null else YEDEK_SN)
                model = m
                return TercumeMetni.ayir(metin, l.size).mapIndexed { k, t -> t?.let { KirikMana.hizala(l[k].metin, it) } }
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
                i.kitap, i.sayfa, GORUNUS, ozet, model, json, System.currentTimeMillis(),
            )
        }.onFailure { Log.w(ETIKET, "Tercüme saklanamadı", it) }
        return Yanit.Hazir(json)
    }

    private fun birlestir(blok: Int, l: List<Pair<TercumeMetni.Parca, List<KirikMana.Satir>?>>): TercumeMetni.Sonuc =
        // Alınamayan parça manasız ibare olarak kalır; paragraf eksik gösterilmez.
        TercumeMetni.Sonuc(blok, if (l.all { it.second == null }) null else l.flatMap { (p, s) -> s ?: listOf(KirikMana.Satir(p.metin, null)) })

    private fun dalYolu(id: String): String? = IlimDallari.all.firstNotNullOfOrNull { d ->
        if (d.id == id) d.title else d.children.firstOrNull { it.id == id }?.let { "${d.title} › ${it.title}" }
    }

    /** `page_tr.view`: tek görünüş kırık manadır. */
    private const val GORUNUS = "kirik"
    private const val YEDEK_SN = 25L
    private const val ETIKET = "Tercume"
}
