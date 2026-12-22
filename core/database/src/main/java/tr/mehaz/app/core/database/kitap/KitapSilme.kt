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
        // Dizindeki metin sayfa kimliğiyle bağlıdır; sayfalar gitmeden önce silinir.
        vt.calistir("DELETE FROM page_fts WHERE rowid IN (SELECT id FROM page WHERE book_id=?)", id)
        // page, toc, position, search_index: ON DELETE CASCADE.
        vt.calistir("DELETE FROM book WHERE id=?", id)
        if (kisiselDeSil) {
            vt.calistir("DELETE FROM bookmark WHERE book_id=?", id)
            vt.calistir("DELETE FROM highlight WHERE book_id=?", id)
            vt.calistir("DELETE FROM saved_passage WHERE book_id=?", id)
            vt.calistir("DELETE FROM page_edit WHERE book_id=?", id)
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
     * Boşalan yeri dosyadan geri verir (VACUUM). Veritabanı boyutu kadar geçici yer ister; [bosYer] yetmezse
     * yapılmaz (veri yine silinmiştir, yer sonraki küçültmede açılır). Küçültüldüyse true.
     */
    fun kucult(bosYer: Long): Boolean {
        val dosya = vt.dosya ?: return false
        val boyut = dosya.length() + java.io.File(dosya.path + "-wal").length()
        if (bosYer < boyut + boyut / 10) return false
        vt.calistir("VACUUM")
        return true
    }
}
