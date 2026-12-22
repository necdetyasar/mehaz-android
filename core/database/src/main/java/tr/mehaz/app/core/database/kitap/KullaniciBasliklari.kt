package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.Veritabani
import java.util.UUID

/**
 * Kullanıcının İçindekiler başlıkları (3.0.0, K76; şema v12 `toc_user`). Okuyucuda seçilen satır "Başlık olarak ekle"
 * ile eklenir; İçindekiler'de kullanıcı başlığı yeniden adlandırılır ya da silinir, otomatik başlık gizlenir.
 * Kişisel veridir: yedeğe girer, kitap yeniden okunup yenilenince korunur (yalnız `toc` tablosu yeniden yazılır).
 */
class KullaniciBasliklari(private val vt: Veritabani) {

    /** Birleşik İçindekiler satırı. [kimlik] yalnız kullanıcı başlığında dolu ("u:<id>"). */
    data class Satir(val duzey: Int, val baslik: String, val sayfa: Int, val kimlik: String? = null)

    /** Yeni başlık; döner: kimlik. Başlık kırpılır (en çok 200 harf), düzey 1–3, sayfa kitapta bulunmalıdır. */
    fun ekle(kitap: String, sayfa: Int, baslik: String, duzey: Int = 1, zaman: Long = System.currentTimeMillis()): String {
        val t = temiz(baslik)
        require(t.isNotEmpty()) { "Başlık boş" }
        require(sayfaVar(kitap, sayfa)) { "Sayfa kitapta yok" }
        val id = UUID.randomUUID().toString()
        vt.calistir(
            "INSERT INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) VALUES(?,?,?,?,?,0,?)",
            id, kitap, sayfa, t, duzey.coerceIn(1, 3), zaman,
        )
        return id
    }

    /** Kullanıcı başlığının adı; yoksa false. */
    fun yenidenAdlandir(kitap: String, id: String, baslik: String): Boolean {
        val t = temiz(baslik)
        require(t.isNotEmpty()) { "Başlık boş" }
        return vt.calistir("UPDATE toc_user SET title=? WHERE id=? AND book_id=? AND hidden=0", t, id, kitap) == 1
    }

    /** Kullanıcı başlığını siler; yoksa false. */
    fun sil(kitap: String, id: String): Boolean =
        vt.calistir("DELETE FROM toc_user WHERE id=? AND book_id=? AND hidden=0", id, kitap) == 1

    /** Otomatik başlığı gizler (aynı sayfa ve başlık); zaten gizliyse bir şey yapmaz. */
    fun gizle(kitap: String, sayfa: Int, baslik: String, zaman: Long = System.currentTimeMillis()) {
        val t = temiz(baslik)
        if (t.isEmpty()) return
        val var_ = vt.tek("SELECT 1 FROM toc_user WHERE book_id=? AND page_no=? AND title=? AND hidden=1", kitap, sayfa, t) { 1 } != null
        if (!var_ && sayfaVar(kitap, sayfa)) {
            vt.calistir(
                "INSERT INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) VALUES(?,?,?,?,1,1,?)",
                UUID.randomUUID().toString(), kitap, sayfa, t, zaman,
            )
        }
    }

    /** Gizlenen otomatik başlıkları geri getirir; döner: kaç tane. */
    fun gizlenenleriGeriGetir(kitap: String): Int = vt.calistir("DELETE FROM toc_user WHERE book_id=? AND hidden=1", kitap)

    /**
     * Okuyucunun İçindekiler'i: otomatik başlıklar (gizlenenler hariç) ve kullanıcı başlıkları, sayfa sırasıyla.
     * Aynı sayfada otomatik başlıklar kendi sırasını korur, kullanıcı başlıkları onlardan sonra eklenme sırasıyla gelir.
     */
    fun birlesik(kitap: String): List<Satir> {
        val gizli = HashSet<Pair<Int, String>>()
        val kullanici = ArrayList<Satir>()
        vt.sorgu("SELECT id, page_no, title, level, hidden FROM toc_user WHERE book_id=? ORDER BY created_at, rowid", kitap) { s ->
            val sayfa = s.int(1)
            val t = s.metin(2) ?: ""
            if (s.int(4) == 1) gizli += sayfa to t else kullanici += Satir(s.int(3), t, sayfa, "u:" + (s.metin(0) ?: ""))
        }
        val otomatik = vt.sorgu("SELECT level, title, page_no FROM toc WHERE book_id=? ORDER BY ord", kitap) { s ->
            Satir(s.int(0), s.metin(1) ?: "", s.int(2))
        }.filter { (it.sayfa to temiz(it.baslik)) !in gizli && (it.sayfa to it.baslik) !in gizli }
        if (kullanici.isEmpty()) return otomatik
        // Otomatik liste genelde sayfa sırasındadır; kullanıcı başlığı ilk büyük sayfalı otomatik başlıktan önce girer.
        val sonuc = ArrayList<Satir>(otomatik.size + kullanici.size)
        val kalan = kullanici.sortedBy { it.sayfa }.toMutableList()
        for (o in otomatik) {
            while (kalan.isNotEmpty() && kalan[0].sayfa < o.sayfa) sonuc += kalan.removeAt(0)
            sonuc += o
        }
        sonuc += kalan
        return sonuc
    }

    private fun sayfaVar(kitap: String, sayfa: Int): Boolean =
        vt.tek("SELECT 1 FROM page WHERE book_id=? AND no=?", kitap, sayfa) { 1 } != null

    companion object {
        /**
         * [kitap] ve [sayfa] SQL ifadeleriyle verilen yerin bölüm adı: İçindekiler'de o sayfadan önceki son başlık.
         * Kullanıcının eklediği başlıklar sayılır, gizledikleri sayılmaz (3.0.3; Araştır ve Defterim).
         */
        internal fun bolumSql(kitap: String, sayfa: String): String =
            """(SELECT x.title FROM (
                 SELECT t.title AS title, t.page_no AS pn, 0 AS k, t.ord AS o FROM toc t WHERE t.book_id=$kitap AND t.page_no<=$sayfa
                   AND NOT EXISTS(SELECT 1 FROM toc_user g WHERE g.book_id=t.book_id AND g.page_no=t.page_no AND g.hidden=1 AND (g.title=t.title OR g.title=trim(t.title)))
                 UNION ALL
                 SELECT u.title, u.page_no, 1, u.created_at FROM toc_user u WHERE u.book_id=$kitap AND u.page_no<=$sayfa AND u.hidden=0
               ) x ORDER BY x.pn DESC, x.k DESC, x.o DESC LIMIT 1)"""

        /** Satır sonu ve fazla boşluk tek boşluk, kalın imleri silinir, en çok 200 harf. */
        fun temiz(s: String): String =
            s.replace("\u0001", "").replace("\u0002", "").replace(Regex("\\s+"), " ").trim().let { t -> if (t.codePointCount(0, t.length) > 200) t.substring(0, t.offsetByCodePoints(0, 200)) else t }.trim()
    }
}
