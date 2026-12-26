package tr.mehaz.app.core.database.anlam

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.Pasaj
import tr.mehaz.app.core.database.arama.SayfaMetni
import tr.mehaz.app.core.database.kitap.KitapSayilari
import tr.mehaz.app.core.database.kitap.KullaniciBasliklari
import java.nio.ByteBuffer
import java.nio.ByteOrder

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

    /** Kısa iz: her sayının işareti bir bit, küçük uçlu 64'lük kelimeler (3.7.0, K94). */
    fun iz(v: ByteArray): LongArray {
        val l = LongArray((v.size + 63) / 64)
        for (i in v.indices) if (v[i] > 0) l[i ushr 6] = l[i ushr 6] or (1L shl (i and 63))
        return l
    }

    /** Soru vektörlerinin toplamı (Türkçe + Arapça): puanların toplamıyla aynı sırayı verir. */
    fun topla(l: List<FloatArray>): FloatArray {
        require(l.isNotEmpty())
        return FloatArray(l[0].size) { i -> l.sumOf { it[i].toDouble() }.toFloat() }
    }

    fun ac(v: ByteArray): FloatArray = FloatArray(v.size) { v[it].toFloat() }.let { normalize(it) ?: it }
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

    /** Bir yer: kitabın [sira]. sayfasında, sayfa metninin [bas]–[son] aralığı. [uzaklik] 0'a yakınsa anlamca yakın; [puan] Eleyici'nin verdiği (0–1). */
    data class Yer(val bulgu: LafizArama.Bulgu, val bas: Int, val son: Int, val metin: String, val dil: String, val uzaklik: Double, val puan: Double? = null)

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
            """SELECT b.text_revision, ${KitapSayilari.sutun("searchable")}, s.text_revision, s.indexed_pages, s.done
               FROM book b LEFT JOIN book_stat bs ON bs.book_id=b.id LEFT JOIN sem_index s ON s.book_id=b.id AND s.gen=? WHERE b.archived_at IS NULL$kosul""",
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
                vt.calistir("DELETE FROM sem_sketch WHERE gen=? AND book_id=?", gen, kitap)
                vt.calistir("DELETE FROM sem_head WHERE gen=? AND book_id=?", gen, kitap)
                vt.calistir(
                    """INSERT OR REPLACE INTO sem_index(gen,book_id,text_revision,next_idx,indexed_pages,total_pages,done,updated_at)
                       VALUES(?,?,?,0,0,(SELECT count(*) FROM page WHERE book_id=? AND searchable=1),0,?)""",
                    gen, kitap, surum, kitap, saat(),
                )
            }
        } else if (kayit.third == 1) return false
        val bas = if (kayit != null && kayit.first == surum) kayit.second else 0
        if (bas == 0 && basliklariYaz(gen, kitap, surum, g)) return true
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
            vt.hazirla("INSERT INTO sem_chunk(gen,page_id,ord,start,\"end\",text_sha256,embedding,lang) VALUES(?,?,?,?,?,'',?,?)").use { e ->
                for ((dil, l) in yaz.groupBy { it.p.dil }) {
                    izYaz(gen, kitap, dil, 0, l.map { y ->
                        e.calistir(gen, y.sayfa, y.p.sira, y.p.bas, y.p.son, y.v, dil)
                        vt.sonEklenenId to y.v
                    })
                }
            }
            vt.calistir(
                "UPDATE sem_index SET next_idx=?, indexed_pages=indexed_pages+?, done=?, updated_at=? WHERE gen=? AND book_id=?",
                if (biten == 0) bas else sayfalar[biten - 1].sira + 1, biten, if (biten == sayfalar.size && sayfalar.size < SAYFA) 1 else 0, saat(), gen, kitap,
            )
        }
        return true
    }

    /**
     * Kitabın İçindekiler başlıklarından sıradaki birkaçı (sayfalardan önce, K98); hepsi yazılmışsa false. Aynı başlık kitapta bir
     * kez yazılır, ilk sayfasıyla.
     */
    private fun basliklariYaz(gen: Long, kitap: String, surum: Int, g: Gomucu): Boolean {
        val hepsi = KullaniciBasliklari(vt).birlesik(kitap).map { it.sayfa to KullaniciBasliklari.temiz(it.baslik) }
            .filter { Parcalayici.dil(it.second) != null }.distinctBy { AramaNormu.normallestir(it.second) }
        val yazilan = vt.tek("SELECT count(*) FROM sem_head WHERE gen=? AND book_id=?", gen, kitap) { it.int(0) } ?: 0
        val l = hepsi.drop(yazilan).take(BASLIK_GRUBU)
        if (l.isEmpty()) return false
        val v = g.belgeler(l.map { null to Parcalayici.modelMetni(it.second).take(BASLIK) }).map(Vektor::blob)
        check(v.size == l.size && v.all { it.size == g.boyut }) { "vektör boyutu tutmadı" }
        vt.islem {
            if (vt.tek("SELECT text_revision FROM sem_index WHERE gen=? AND book_id=?", gen, kitap) { it.int(0) } != surum) return@islem
            if (vt.tek("SELECT count(*) FROM sem_head WHERE gen=? AND book_id=?", gen, kitap) { it.int(0) } != yazilan) return@islem
            for ((dil, x) in l.indices.groupBy { Parcalayici.dil(l[it].second)!! }) izYaz(gen, kitap, dil, 1, x.map { i ->
                vt.calistir("INSERT INTO sem_head(gen,book_id,page_no,title,embedding) VALUES(?,?,?,?,?)", gen, kitap, l[i].first, l[i].second, v[i])
                vt.sonEklenenId to v[i]
            })
        }
        return true
    }

    private fun izYaz(gen: Long, kitap: String, dil: String, tur: Int, l: List<Pair<Long, ByteArray>>) {
        val kimlik = ByteBuffer.allocate(l.size * 8).order(ByteOrder.LITTLE_ENDIAN)
        val izler = ByteBuffer.allocate(l.size * ((l[0].second.size + 63) / 64) * 8).order(ByteOrder.LITTLE_ENDIAN)
        for ((id, v) in l) {
            kimlik.putLong(id)
            Vektor.iz(v).forEach(izler::putLong)
        }
        vt.calistir("INSERT INTO sem_sketch(gen,book_id,lang,ids,bits,kind) VALUES(?,?,?,?,?,?)", gen, kitap, dil, kimlik.array(), izler.array(), tur)
    }

    /** Bir İçindekiler başlığı: [sayfa] sayfa numarası. */
    class Baslik(val kitap: String, val sayfa: Int, val baslik: String, val uzaklik: Double, val vektor: FloatArray)

    /** [soru]'ya anlamca en yakın başlıklar (K98); aynı yazılı başlık bir kez. */
    fun basliklar(ozet: String, soru: FloatArray, kitaplar: Collection<String>?, adet: Int): List<Baslik> {
        val (gen, boyut) = kusak(ozet) ?: return emptyList()
        if (boyut != soru.size) return emptyList()
        val v = Vektor.blob(soru)
        return adaylar(gen, v, null, kitaplar, maxOf(300, adet * 10), 1).toList().chunked(400).flatMap { l ->
            vt.sorgu("SELECT book_id,page_no,title,vec_distance_cosine(vec_int8(embedding), vec_int8(?)),embedding FROM sem_head WHERE id IN (${l.joinToString(",")})", v) {
                Baslik(it.metin(0)!!, it.int(1), it.metin(2)!!, it.double(3), Vektor.ac(it.blob(4)!!))
            }
        }.sortedBy { it.uzaklik }.distinctBy { AramaNormu.normallestir(it.baslik) }.take(adet)
    }

    /**
     * [soru] vektörüne en yakın [adet] sayfa, yalnız [dil] ("tr"/"ar") parçalarında; her sayfanın en yakın parçası.
     * [kitaplar] null: hepsi. Metin, sayfa numarası ve bölüm veritabanından gelir.
     */
    fun ara(ozet: String, soru: FloatArray, dil: String, kitaplar: Collection<String>?, adet: Int): List<Yer> {
        require(adet > 0)
        val (gen, boyut) = kusak(ozet) ?: return emptyList()
        if (boyut != soru.size) return emptyList()
        val v = Vektor.blob(soru)
        // Sayfa başına birkaç parça olabildiği ve iz kaba olduğu için gerekenden çok aday okunur.
        val ham = tamUzaklik(v, adaylar(gen, v, dil, kitaplar, maxOf(EN_AZ_ADAY, adet * 5)))
            .groupBy { it.sayfa }.map { (_, l) -> l.minBy { it.uzaklik } }.sortedBy { it.uzaklik }.take(adet)
        val lafiz = LafizArama(vt)
        return ham.mapNotNull { h ->
            vt.tek(
                """SELECT p.book_id, p.idx, p.no, p.title, p.blocks, p.ocr, c.start, c."end" FROM sem_chunk c JOIN page p ON p.id=c.page_id WHERE c.id=?""",
                h.parca,
            ) { r ->
                val metin = SayfaMetni.cikar(r.metin(4) ?: "[]")
                val bos = Pasaj("", emptyList(), false, false, 0)
                yer(LafizArama.Bulgu(r.metin(0)!!, r.int(1), r.int(2), r.metin(3), bos, r.int(5)), metin, r.int(6), minOf(r.int(7), metin.length), dil, h.uzaklik)
            }?.let { y -> if (y.bulgu.bolum != null) y else y.copy(bulgu = y.bulgu.copy(bolum = lafiz.bolum(y.bulgu.kitap, y.bulgu.sayfaNo))) }
        }
    }

    /** Kelimeyle bulunmuş [y]'nin [soru]'ya uzaklığı; parça taranmamışsa null. */
    fun uzaklik(ozet: String, soru: FloatArray, y: Yer): Double? {
        val (gen, boyut) = kusak(ozet) ?: return null
        if (boyut != soru.size) return null
        return vt.tek(
            """SELECT vec_distance_cosine(vec_int8(c.embedding), vec_int8(?)) FROM sem_chunk c JOIN page p ON p.id=c.page_id
               WHERE p.book_id=? AND p.idx=? AND c.gen=? AND c.start=?""",
            Vektor.blob(soru), y.bulgu.kitap, y.bulgu.sira, gen, y.bas,
        ) { it.double(0) }
    }

    private class Ham(val parca: Long, val sayfa: Long, val uzaklik: Double)

    /**
     * İzlere göre [v]'ye en yakın parçalar ([tur] 1: başlıklar): en az [enAz], büyük dizinde her bin parçada bir. Bütün izler diskten
     * sırayla okunur (1 milyon parça ≈ 100 MB) ama bellekte yalnız en yakın [KAP] tanesi durur: kütüphane ne kadar büyürse büyüsün
     * bellek sabittir (K97). Puan, sorunun sayılarının izdeki işaretlerle toplamıdır; bayt bayt hazır tablodan okunur. Gerçek
     * vektörlerde yalnız farklı bit saymaktan belirgin iyi çıktı (3.7.0, K94).
     */
    private fun adaylar(gen: Long, v: ByteArray, dil: String?, kitaplar: Collection<String>?, enAz: Int, tur: Int = 0): LongArray {
        val (kosul, degerler) = kapsam("s.book_id", kitaplar)
        val en = (v.size + 63) / 64 * 8
        val tablo = IntArray(en * 256)
        for (b in 0 until en) for (x in 0..255) {
            var t = 0
            for (i in 0..7) (b * 8 + i).let { if (it < v.size) t += if (x shr i and 1 == 1) v[it].toInt() else -v[it] }
            tablo[b * 256 + x] = t
        }
        val tavan = v.sumOf { kotlin.math.abs(it.toInt()) }
        val sayim = IntArray(tavan * 2 / DILIM + 1) // 0. dilim en yakın; yalnız tamponda duranlar
        val kimlik = LongArray(KAP)
        val dilimler = ShortArray(KAP)
        var n = 0
        var toplam = 0L
        var esik = sayim.size - 1 // bundan uzak dilimler artık alınmaz

        /** Tamponda yalnız en yakın [adet] kalır; sınırda eşit çoksa ilk gelenler. */
        fun sikistir(adet: Int) {
            var t = 0
            var sinir = 0
            while (sinir < sayim.size) { t += sayim[sinir]; if (t >= adet) break; sinir++ }
            if (sinir == sayim.size) return
            var yer = adet - (t - sayim[sinir])
            var m = 0
            for (i in 0 until n) {
                val d = dilimler[i].toInt()
                if (d < sinir || (d == sinir && yer-- > 0)) { kimlik[m] = kimlik[i]; dilimler[m++] = dilimler[i] } else sayim[d]--
            }
            n = m
            esik = sinir
        }
        vt.gez(
            "SELECT s.ids, s.bits FROM sem_sketch s WHERE s.gen=? AND s.kind=?${if (dil == null) "" else " AND s.lang=?"} AND s.book_id IN (SELECT id FROM book WHERE archived_at IS NULL)$kosul",
            gen, tur, *listOfNotNull(dil).toTypedArray(), *degerler,
        ) { r ->
            val ids = ByteBuffer.wrap(r.blob(0) ?: return@gez true).order(ByteOrder.LITTLE_ENDIAN).asLongBuffer()
            val iz = r.blob(1) ?: return@gez true
            var k = 0
            repeat(ids.limit()) { i ->
                var puan = 0
                var t = 0
                while (t < tablo.size) { puan += tablo[t + (iz[k++].toInt() and 255)]; t += 256 }
                toplam++
                val d = (tavan - puan) / DILIM
                if (d <= esik) {
                    if (n == KAP) sikistir(KAP / 2)
                    kimlik[n] = ids.get(i)
                    dilimler[n++] = d.toShort()
                    sayim[d]++
                }
            }
            true
        }
        sikistir(maxOf(enAz, minOf(toplam / 1000, EN_COK_ADAY.toLong()).toInt()))
        return kimlik.copyOf(n)
    }

    private fun tamUzaklik(v: ByteArray, parcalar: LongArray): List<Ham> = parcalar.toList().chunked(400).flatMap { l ->
        vt.sorgu(
            "SELECT id, page_id, vec_distance_cosine(vec_int8(embedding), vec_int8(?)) FROM sem_chunk WHERE id IN (${l.joinToString(",")})", v,
        ) { Ham(it.long(0), it.long(1), it.double(2)) }
    }

    /** Her soru vektörünün, [dil] parçalarında en yakın yere uzaklığı (arşivdekiler hariç); dizinde o dil yoksa null. */
    fun enYakinlar(ozet: String, sorular: List<FloatArray>, dil: String): List<Double>? {
        val (gen, boyut) = kusak(ozet) ?: return null
        if (sorular.any { it.size != boyut }) return null
        return sorular.map { q -> Vektor.blob(q).let { v -> tamUzaklik(v, adaylar(gen, v, dil, null, EN_AZ_ADAY)).minOfOrNull { it.uzaklik } } ?: return null }
    }

    private fun kapsam(sutun: String, kitaplar: Collection<String>?): Pair<String, Array<String>> =
        if (kitaplar == null) "" to emptyArray()
        else " AND $sutun IN (${kitaplar.joinToString(",") { "?" }})" to kitaplar.toTypedArray()

    companion object {
        /** Bir partideki sayfa ve bir model çağrısındaki parça (Durdur birkaç saniyede tutsun). */
        private const val SAYFA = 8
        private const val GRUP = 4
        private const val BASLIK = 80
        private const val BASLIK_GRUBU = 16

        /** [sayfa] metninin [bas]–[son] aralığı, [bulgu]'nun pasajı olarak; aralık boşsa null. */
        internal fun yer(bulgu: LafizArama.Bulgu, sayfa: String, bas: Int, son: Int, dil: String, uzaklik: Double): Yer? {
            if (bas >= son) return null
            val temiz = sayfa.substring(bas, son).replace("\u0001", "").replace("\u0002", "")
            return Yer(bulgu.copy(pasaj = Pasaj(temiz, emptyList(), bas > 0, son < sayfa.length, 0)), bas, son, temiz, dil, uzaklik)
        }

        /** İzle seçilip tam vektörü okunan en az parça. */
        private const val EN_AZ_ADAY = 1000
        private const val EN_COK_ADAY = 5000
        private const val DILIM = 16
        private const val KAP = 32_768
    }
}
