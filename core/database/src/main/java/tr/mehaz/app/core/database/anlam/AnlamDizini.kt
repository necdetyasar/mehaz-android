package tr.mehaz.app.core.database.anlam

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.Pasaj
import tr.mehaz.app.core.database.arama.SayfaMetni

/** Dizini dolduran model. Vektörler birim uzunlukta döner; [ozet] model dosyasının SHA-256'sıdır. */
interface Gomucu {
    val ozet: String
    val boyut: Int

    /** (başlık, metin) çiftleri; başlık yoksa null. */
    fun belgeler(parcalar: List<Pair<String?, String>>): List<FloatArray>
}

/** Vektör ↔ dizin biçimi: birim vektörün her sayısı −127…127 arası bir bayt (dörtte bir yer; sqlite-vec int8). */
object Vektor {
    fun normalize(v: FloatArray): FloatArray? {
        var t = 0.0
        for (x in v) {
            if (!x.isFinite()) return null
            t += x.toDouble() * x
        }
        if (t <= 1e-12) return null
        val k = (1.0 / Math.sqrt(t)).toFloat()
        return FloatArray(v.size) { v[it] * k }
    }

    /** En büyük sayıya göre ölçeklenir; kosinüs uzaklığı ölçekten etkilenmez. */
    fun blob(v: FloatArray): ByteArray {
        val enBuyuk = v.maxOf { Math.abs(it) }.takeIf { it > 0f } ?: 1f
        return ByteArray(v.size) { Math.round(v[it] / enBuyuk * 127f).toByte() }
    }

    /** Soru vektörlerinin toplamı (Türkçe + Arapça): puanların toplamıyla aynı sırayı verir. */
    fun topla(l: List<FloatArray>): FloatArray {
        require(l.isNotEmpty())
        return FloatArray(l[0].size) { i -> l.sumOf { it[i].toDouble() }.toFloat() }
    }
}

/**
 * Anlam dizini (v6, v14; 3.1.0, K81): kitapların parçalarının vektörleri. Kuşak = model + boyut + kurallar; her modelin
 * dizini ayrıdır ve yan yana durur, bu yüzden model değişince eskisi yenisi bitene dek çalışır ve geri dönülebilir.
 * Türetilmiş veridir; yalnız bu tablolara yazar. İş kitap kitap ilerler, kesilince kaldığı yerden sürer.
 */
class AnlamDizini(private val vt: Veritabani, private val saat: () -> Long = System::currentTimeMillis) {

    data class Durum(val hazirSayfa: Int, val toplamSayfa: Int, val hazirKitap: Int, val toplamKitap: Int) {
        val hazir: Boolean get() = hazirKitap == toplamKitap
        val yuzde: Int get() = if (toplamSayfa == 0) 100 else (hazirSayfa * 100L / toplamSayfa).toInt()
    }

    enum class Sonuc { HAZIR, KESILDI }

    /** Bir yer: kitabın [sira]. sayfasında, sayfa metninin [bas]–[son] aralığı. [uzaklik] 0'a yakınsa anlamca yakın. */
    data class Yer(val bulgu: LafizArama.Bulgu, val bas: Int, val son: Int, val metin: String, val dil: String, val uzaklik: Double)

    private fun kusak(ozet: String): Pair<Long, Int>? = vt.tek(
        "SELECT id, dim FROM sem_gen WHERE model_sha256=? AND norm_version=? AND chunk_version=? ORDER BY id DESC LIMIT 1",
        ozet, AramaNormu.SURUM, Parcalayici.SURUM,
    ) { it.long(0) to it.int(1) }

    private fun kusakAc(ozet: String, boyut: Int): Long = vt.islem {
        val k = kusak(ozet)
        if (k != null && k.second == boyut) return@islem k.first
        // Aynı modelin eski kurallarla kurulmuş dizini yer tutmasın.
        vt.calistir("DELETE FROM sem_gen WHERE model_sha256=?", ozet)
        vt.calistir(
            "INSERT INTO sem_gen(model_sha256,dim,norm_version,chunk_version,state,created_at) VALUES(?,?,?,?,'building',?)",
            ozet, boyut, AramaNormu.SURUM, Parcalayici.SURUM, saat(),
        )
        vt.sonEklenenId
    }

    /** [kitaplar] null: arşivde olmayan bütün kitaplar. */
    fun durum(ozet: String, kitaplar: Collection<String>? = null): Durum {
        val gen = kusak(ozet)?.first ?: -1L
        var hs = 0; var ts = 0; var hk = 0; var tk = 0
        val (kosul, degerler) = kapsam("b.id", kitaplar)
        vt.sorgu(
            """SELECT b.text_revision, (SELECT count(*) FROM page p WHERE p.book_id=b.id AND p.searchable=1), s.text_revision, s.indexed_pages, s.done
               FROM book b LEFT JOIN sem_index s ON s.book_id=b.id AND s.gen=? WHERE b.archived_at IS NULL$kosul""",
            gen, *degerler,
        ) { r ->
            tk++
            ts += r.int(1)
            val guncel = r.intVeyaBos(2) == r.int(0)
            if (guncel) hs += minOf(r.int(3), r.int(1))
            if (guncel && r.int(4) == 1 || r.int(1) == 0) hk++
        }
        return Durum(hs, ts, hk, tk)
    }

    /** Bu modelin dizininde bitmiş kitaplar. */
    fun hazirKitaplar(ozet: String): Set<String> {
        val gen = kusak(ozet)?.first ?: return emptySet()
        return vt.sorgu("SELECT s.book_id FROM sem_index s JOIN book b ON b.id=s.book_id AND b.text_revision=s.text_revision WHERE s.gen=? AND s.done=1", gen) { it.metin(0)!! }.toSet()
    }

    /** Modelin dizinini siler (model kaldırılınca). Kitaplara dokunmaz. */
    fun sil(ozet: String) { vt.islem { vt.calistir("DELETE FROM sem_gen WHERE model_sha256=?", ozet) } }

    /** Kurulu olmayan modellerin dizinlerini siler. */
    fun kalanlariSil(kurulu: Collection<String>) = vt.islem {
        for (o in vt.sorgu("SELECT DISTINCT model_sha256 FROM sem_gen") { it.metin(0)!! }) {
            if (o !in kurulu) vt.calistir("DELETE FROM sem_gen WHERE model_sha256=?", o)
        }
    }

    /**
     * [kitaplar] sırasıyla (null: hepsi, eklenme sırası) eksik sayfaları tarar. [devamMi] her küçük gruptan önce
     * sorulur; false olunca bitmiş sayfalar yazılıp bırakılır, sonra kaldığı yerden sürer.
     */
    fun calis(g: Gomucu, kitaplar: List<String>? = null, devamMi: () -> Boolean = { true }, ilerleme: () -> Unit = {}): Sonuc {
        val gen = kusakAc(g.ozet, g.boyut)
        val hepsi = vt.sorgu("SELECT id FROM book WHERE archived_at IS NULL ORDER BY added_at, rowid") { it.metin(0)!! }
        for (kitap in kitaplar?.filter { it in hepsi } ?: hepsi) {
            while (true) {
                if (!devamMi()) return Sonuc.KESILDI
                if (!parti(gen, kitap, g, devamMi)) break
                ilerleme()
            }
        }
        if (kitaplar == null) vt.islem { vt.calistir("UPDATE sem_gen SET state='active' WHERE id=?", gen) }
        return Sonuc.HAZIR
    }

    private class Yazilacak(val sayfa: Long, val p: Parcalayici.Parca, val v: ByteArray)

    /** Kitabın sıradaki birkaç sayfası; kitap bitmişse false. Hesap işlem dışında, yazma tek işlemde. */
    private fun parti(gen: Long, kitap: String, g: Gomucu, devamMi: () -> Boolean): Boolean {
        val surum = vt.tek("SELECT text_revision FROM book WHERE id=?", kitap) { it.int(0) } ?: return false
        val kayit = vt.tek("SELECT text_revision, next_idx, done FROM sem_index WHERE gen=? AND book_id=?", gen, kitap) { Triple(it.int(0), it.int(1), it.int(2)) }
        if (kayit == null || kayit.first != surum) {
            vt.islem {
                vt.calistir("DELETE FROM sem_chunk WHERE gen=? AND page_id IN (SELECT id FROM page WHERE book_id=?)", gen, kitap)
                vt.calistir(
                    """INSERT OR REPLACE INTO sem_index(gen,book_id,text_revision,next_idx,indexed_pages,total_pages,done,updated_at)
                       VALUES(?,?,?,0,0,(SELECT count(*) FROM page WHERE book_id=? AND searchable=1),0,?)""",
                    gen, kitap, surum, kitap, saat(),
                )
            }
        } else if (kayit.third == 1) return false
        val bas = if (kayit != null && kayit.first == surum) kayit.second else 0
        class Ham(val id: Long, val sira: Int, val baslik: String?, val bloklar: String)
        val sayfalar = vt.sorgu("SELECT id, idx, title, blocks FROM page WHERE book_id=? AND idx>=? AND searchable=1 ORDER BY idx LIMIT ?", kitap, bas, SAYFA) {
            Ham(it.long(0), it.int(1), it.metin(2), it.metin(3) ?: "[]")
        }
        val yaz = ArrayList<Yazilacak>()
        var biten = 0
        for (h in sayfalar) {
            val metin = SayfaMetni.cikar(h.bloklar)
            val parcalar = Parcalayici.parcala(metin)
            val baslik = h.baslik?.let { Parcalayici.modelMetni(it).trim().take(BASLIK) }?.ifEmpty { null }
            val v = ArrayList<ByteArray>()
            for (grup in parcalar.chunked(GRUP)) {
                if (!devamMi()) break
                v += g.belgeler(grup.map { baslik to Parcalayici.modelMetni(metin.substring(it.bas, it.son)) }).map(Vektor::blob)
            }
            if (v.size != parcalar.size) break
            check(v.all { it.size == g.boyut }) { "vektör boyutu tutmadı" }
            parcalar.forEachIndexed { i, p -> yaz += Yazilacak(h.id, p, v[i]) }
            biten++
        }
        if (sayfalar.isNotEmpty() && biten == 0) return true // kesildi; [calis] durur
        vt.islem {
            // Bu arada kitap değiştiyse ya da silindiyse bu parti atılır.
            val simdi = vt.tek("SELECT s.next_idx FROM sem_index s JOIN book b ON b.id=s.book_id WHERE s.gen=? AND s.book_id=? AND s.text_revision=? AND b.text_revision=?", gen, kitap, surum, surum) { it.int(0) }
            if (simdi != bas) return@islem
            for (h in sayfalar.take(biten)) vt.calistir("DELETE FROM sem_chunk WHERE gen=? AND page_id=?", gen, h.id)
            vt.hazirla("INSERT INTO sem_chunk(gen,page_id,ord,start,\"end\",text_sha256,embedding,lang) VALUES(?,?,?,?,?,'',?,?)").use { e ->
                for (y in yaz) e.calistir(gen, y.sayfa, y.p.sira, y.p.bas, y.p.son, y.v, y.p.dil)
            }
            vt.calistir(
                "UPDATE sem_index SET next_idx=?, indexed_pages=indexed_pages+?, done=?, updated_at=? WHERE gen=? AND book_id=?",
                if (biten == 0) bas else sayfalar[biten - 1].sira + 1, biten, if (biten == sayfalar.size && sayfalar.size < SAYFA) 1 else 0, saat(), gen, kitap,
            )
        }
        return true
    }

    /**
     * [soru] vektörüne en yakın [adet] sayfa, yalnız [dil] ("tr"/"ar") parçalarında; her sayfanın en yakın parçası.
     * [kitaplar] null: hepsi. Metin, sayfa numarası ve bölüm veritabanından gelir.
     */
    fun ara(ozet: String, soru: FloatArray, dil: String, kitaplar: Collection<String>?, adet: Int): List<Yer> {
        require(adet > 0)
        val (gen, boyut) = kusak(ozet) ?: return emptyList()
        if (boyut != soru.size) return emptyList()
        val (kosul, degerler) = kapsam("p.book_id", kitaplar)
        class Ham(val parca: Long, val uzaklik: Double)
        val ham = vt.sorgu(
            """SELECT id, min(d) FROM (SELECT c.id, c.page_id, vec_distance_cosine(vec_int8(c.embedding), vec_int8(?)) AS d
                 FROM sem_chunk c JOIN page p ON p.id=c.page_id JOIN book b ON b.id=p.book_id
                 WHERE c.gen=? AND c.lang=? AND b.archived_at IS NULL$kosul)
               GROUP BY page_id ORDER BY 2 LIMIT ?""",
            Vektor.blob(soru), gen, dil, *degerler, adet,
        ) { Ham(it.long(0), it.double(1)) }
        val lafiz = LafizArama(vt)
        return ham.mapNotNull { h ->
            vt.tek(
                """SELECT p.book_id, p.idx, p.no, p.title, p.blocks, p.ocr, c.start, c."end" FROM sem_chunk c JOIN page p ON p.id=c.page_id WHERE c.id=?""",
                h.parca,
            ) { r ->
                val metin = SayfaMetni.cikar(r.metin(4) ?: "[]")
                val b = r.int(6)
                val s = minOf(r.int(7), metin.length)
                if (b >= s) return@tek null
                val kesit = metin.substring(b, s)
                val temiz = kesit.replace("\u0001", "").replace("\u0002", "")
                val pasaj = Pasaj(temiz, emptyList(), b > 0, s < metin.length, 0)
                Yer(LafizArama.Bulgu(r.metin(0)!!, r.int(1), r.int(2), r.metin(3), pasaj, r.int(5)), b, s, temiz, dil, h.uzaklik)
            }?.let { y -> if (y.bulgu.bolum != null) y else y.copy(bulgu = y.bulgu.copy(bolum = lafiz.bolum(y.bulgu.kitap, y.bulgu.sayfaNo))) }
        }
    }

    /** Her soru vektörünün, [dil] parçalarında en yakın yere uzaklığı (arşivdekiler hariç); dizinde o dil yoksa null. */
    fun enYakinlar(ozet: String, sorular: List<FloatArray>, dil: String): List<Double>? {
        val (gen, boyut) = kusak(ozet) ?: return null
        if (sorular.any { it.size != boyut }) return null
        // Tablo birkaç soruda bir baştan okunur; SQLite sütun ve parametre sınırına takılmaz.
        return sorular.chunked(12).flatMap { l ->
            vt.tek(
                """SELECT ${l.joinToString(",") { "min(vec_distance_cosine(vec_int8(c.embedding), vec_int8(?)))" }}
                   FROM sem_chunk c JOIN page p ON p.id=c.page_id JOIN book b ON b.id=p.book_id WHERE c.gen=? AND c.lang=? AND b.archived_at IS NULL""",
                *l.map { Vektor.blob(it) }.toTypedArray(), gen, dil,
            ) { r -> List(l.size) { if (r.bosMu(it)) null else r.double(it) } }?.takeIf { d -> d.none { it == null } }?.map { it!! } ?: return null
        }
    }

    private fun kapsam(sutun: String, kitaplar: Collection<String>?): Pair<String, Array<String>> =
        if (kitaplar == null) "" to emptyArray()
        else " AND $sutun IN (${kitaplar.joinToString(",") { "?" }})" to kitaplar.toTypedArray()

    companion object {
        /** Bir partideki sayfa ve bir model çağrısındaki parça (Durdur birkaç saniyede tutsun). */
        private const val SAYFA = 8
        private const val GRUP = 4
        private const val BASLIK = 80
    }
}
