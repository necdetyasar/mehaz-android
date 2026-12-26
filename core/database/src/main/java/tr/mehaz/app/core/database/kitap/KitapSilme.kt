package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.Veritabani

/**
 * Kitabı kütüphaneden siler (Görev 4.2c, K36): kitap, sayfaları, içindekiler, son sayfa, arama dizini kaydı ve
 * dizindeki metni tek işlemde gider. Kişisel kayıtlar (yer imi, vurgu/not, pasaj, düzeltilen ve kontrol edilen sayfalar) yalnız kullanıcı açıkça
 * seçerse silinir; seçmezse kalır ve kitap aynı dosyadan yeniden eklenince geri gelir.
 */
class KitapSilme(private val vt: Veritabani) {

    /** Onay penceresi için: silinecek sayfa ve bu kitaba ait kişisel kayıtların sayısı. */
    data class Ozet(val baslik: String, val sayfa: Int, val yerImi: Int, val vurgu: Int, val not: Int, val pasaj: Int, val duzeltme: Int = 0) {
        val kisiselVar: Boolean get() = yerImi + vurgu + pasaj + duzeltme > 0
    }

    fun ozet(id: String): Ozet? {
        val baslik = vt.tek("SELECT title FROM book WHERE id=?", id) { it.metin(0) ?: "" } ?: return null
        fun n(sql: String) = vt.tek(sql, id) { it.int(0) } ?: 0
        return Ozet(
            baslik = baslik,
            sayfa = n("SELECT count(*) FROM page WHERE book_id=?"),
            yerImi = n("SELECT count(*) FROM bookmark WHERE book_id=?"),
            vurgu = n("SELECT count(*) FROM highlight WHERE book_id=?"),
            not = n("SELECT count(*) FROM highlight WHERE book_id=? AND note<>''"),
            pasaj = n("SELECT count(*) FROM saved_passage WHERE book_id=?"),
            duzeltme = n("SELECT count(*) FROM page_edit WHERE book_id=?"),
        )
    }

    /** Siler; kitap yoksa false. Hata olursa hiçbir şey değişmez. */
    fun sil(id: String, kisiselDeSil: Boolean): Boolean = vt.islem {
        if (vt.tek("SELECT 1 FROM book WHERE id=?", id) { true } == null) return@islem false
        // page, toc, position, search_index: ON DELETE CASCADE; dizin satırlarını page tetikleyicileri siler.
        vt.calistir("DELETE FROM book WHERE id=?", id)
        if (kisiselDeSil) {
            vt.calistir("DELETE FROM bookmark WHERE book_id=?", id)
            vt.calistir("DELETE FROM highlight WHERE book_id=?", id)
            vt.calistir("DELETE FROM saved_passage WHERE book_id=?", id)
            vt.calistir("DELETE FROM page_edit WHERE book_id=?", id)
            vt.calistir("DELETE FROM page_tr WHERE book_id=?", id)
            vt.calistir("DELETE FROM page_ask WHERE book_id=?", id)
        }
        val kalan = vt.tek(
            """SELECT (SELECT count(*) FROM page WHERE book_id=?1) + (SELECT count(*) FROM toc WHERE book_id=?1)
                    + (SELECT count(*) FROM position WHERE book_id=?1) + (SELECT count(*) FROM search_index WHERE book_id=?1)""",
            id,
        ) { it.int(0) } ?: 0
        check(kalan == 0) { "Kitabın kayıtları tam silinemedi." }
        true
    }

    /**
     * Boşalan yeri telefona geri verir: silinen sayfaların yeri küçük adımlarla dosyanın sonundan kesilir; ek yer istemez, araya
     * başka yazma girebilir. 4.0.0'dan önce kurulmuş dosyada yer içeride kalır ve sonraki kitaplarda kullanılır. Küçüldüyse true.
     */
    fun kucult(): Boolean {
        if (vt.dosya == null || vt.tek("PRAGMA auto_vacuum") { it.int(0) } != 2) return false
        fun bos() = vt.tek("PRAGMA freelist_count") { it.long(0) } ?: 0L
        var once = bos()
        val ilk = once
        while (once > 0) {
            vt.gez("PRAGMA incremental_vacuum(4096)") { true }
            val simdi = bos()
            if (simdi >= once) break
            once = simdi
        }
        return once < ilk
    }
}
