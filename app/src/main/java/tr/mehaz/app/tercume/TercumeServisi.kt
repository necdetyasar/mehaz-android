package tr.mehaz.app.tercume

import android.content.Context
import android.util.Log
import tr.mehaz.app.IlimDallari
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.yz.TelefonModeli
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
        /** Yapay zekâya ulaşılamadı; okuyucu paragrafları tek tek telefondaki modele ([Istek.yerel]) çevirtir. [json]: daha önce çevrilenler. */
        data class Telefon(val json: String) : Yanit
        data class Olmadi(val mesaj: String, val ayar: Boolean = false) : Yanit
    }

    /**
     * [onden]: okunan sayfadan sonrakinin hazırlığı; yedek modele koşturmaz, hakkı boşa harcamaz. [yerel]: yalnız bu paragraf telefondaki
     * modele çevirtilir. [secim]: [paragraflar] sayfa değil, seçilen yerdir; saklanmaz. [cevre]: seçilen yerin paragrafı.
     */
    class Istek(
        val kitap: String, val sayfa: Int, val paragraflar: List<Paragraf>,
        val onceki: String?, val bab: String?, val onden: Boolean, val yenile: Boolean, val yerel: Int? = null, val secim: Boolean = false, val cevre: String? = null,
    )

    private val isci = Executors.newFixedThreadPool(3)
    private val suren = ConcurrentHashMap<String, CompletableFuture<Yanit>>()

    private class Durdu(mesaj: String) : Exception(mesaj)

    fun iste(c: Context, i: Istek): CompletableFuture<Yanit> {
        val app = c.applicationContext
        val ozet = TercumeMetni.ozet(i.paragraflar)
        val anahtar = "${i.kitap}/${i.sayfa}/$ozet/${i.yerel}/${i.secim}"
        val yeni = CompletableFuture<Yanit>()
        // Önden hazırlanan sayfaya gelindiyse ikinci istek gitmez; süren iş beklenir.
        suren.putIfAbsent(anahtar, yeni)?.let { return it }
        isci.execute {
            val r = try {
                if (i.yerel != null) telefonda(app, i, ozet, i.yerel)
                else (if (i.yenile || i.secim) null else sakli(app, i, ozet))?.let { Yanit.Hazir(it) } ?: cevir(app, i, ozet)
            } catch (e: YapayZeka.Durdu) {
                if (i.onden || !TelefonModeli.hazir(app)) Yanit.Olmadi(e.message!!, e.sebep == YapayZeka.Sebep.ANAHTAR)
                else if (!i.secim) Yanit.Telefon(TercumeMetni.topluYaz(toplu(app, i, ozet)))
                else runCatching { Yanit.Hazir(TercumeMetni.topluYaz(i.paragraflar.associate { it.blok to telefonCevir(app, it.metin) })) }.getOrElse { Yanit.Olmadi("Tercüme alınamadı.") }
            } catch (e: TelefonModeli.Olmadi) {
                Yanit.Olmadi(e.message.orEmpty())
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

    /** Telefondaki modelin bu sayfada daha önce çevirdikleri. */
    private fun toplu(app: Context, i: Istek, ozet: String): Map<Int, String> =
        KutuphaneDeposu.vt(app).tek("SELECT body FROM page_tr WHERE book_id=? AND page_no=? AND view=? AND source=?", i.kitap, i.sayfa, TOPLU, ozet) { it.metin(0) }
            ?.let { runCatching { TercumeMetni.topluOku(it) }.getOrNull() }.orEmpty()

    private fun telefonCevir(app: Context, metin: String): String = KirikMana.parcala(metin).joinToString(" ") { TelefonModeli.cevir(app, it, "tr") }

    private fun telefonda(app: Context, i: Istek, ozet: String, blok: Int): Yanit {
        val metin = i.paragraflar.firstOrNull { it.blok == blok }?.metin ?: throw Durdu("Tercüme alınamadı.")
        val eski = toplu(app, i, ozet)
        val t = eski[blok] ?: telefonCevir(app, metin).also { yaz(app, i, TOPLU, ozet, TelefonModeli.secili(app)?.ad.orEmpty(), TercumeMetni.topluYaz((eski + (blok to it)).toSortedMap())) }
        return Yanit.Hazir(TercumeMetni.topluYaz(mapOf(blok to t)))
    }

    private fun yaz(app: Context, i: Istek, gorunus: String, ozet: String, model: String, json: String) {
        runCatching {
            KutuphaneDeposu.vt(app).calistir(
                "INSERT OR REPLACE INTO page_tr(book_id,page_no,view,source,model,body,created_at) VALUES(?,?,?,?,?,?,?)",
                i.kitap, i.sayfa, gorunus, ozet, model, json, System.currentTimeMillis(),
            )
        }.onFailure { Log.w(ETIKET, "Tercüme saklanamadı", it) }
    }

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
                val (m, metin) = YapayZeka.sor(app, YzIsi.TERCUME, TercumeMetni.SISTEM, TercumeMetni.soru(baglam, onceki, l, i.cevre), if (i.onden) null else YEDEK_SN)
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
        if (!i.secim) yaz(app, i, GORUNUS, ozet, model, json)
        return Yanit.Hazir(json)
    }

    private fun birlestir(blok: Int, l: List<Pair<TercumeMetni.Parca, List<KirikMana.Satir>?>>): TercumeMetni.Sonuc =
        // Alınamayan parça manasız ibare olarak kalır; paragraf eksik gösterilmez.
        TercumeMetni.Sonuc(blok, if (l.all { it.second == null }) null else l.flatMap { (p, s) -> s ?: listOf(KirikMana.Satir(p.metin, null)) })

    private fun dalYolu(id: String): String? = IlimDallari.all.firstNotNullOfOrNull { d ->
        if (d.id == id) d.title else d.children.firstOrNull { it.id == id }?.let { "${d.title} › ${it.title}" }
    }

    /** `page_tr.view`: sağlayıcının kırık manası; telefondaki modelin toplu manası (şemadaki "akici"). */
    private const val GORUNUS = "kirik"
    private const val TOPLU = "akici"
    private const val YEDEK_SN = 25L
    private const val ETIKET = "Tercume"
}
