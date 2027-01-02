package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.Veritabani

/**
 * Kişisel yedekten dönen ama telefonda olmayan kitaplar (v23, K106): kitabın bilgisi, son sayfası ve kullanıcının İçindekiler
 * başlıkları bekler; aynı kitap eklenince kendiliğinden yerine konur. Yer imi, vurgu, not ve pasajlar zaten kendi tablolarındadır.
 */
class BekleyenKitaplar(private val vt: Veritabani) {

    data class Kitap(val id: String, val baslik: String, val muellif: String?, val cilt: String?, val kaynakAdi: String?, val depoYolu: String?) {
        /** Genel Şamile arşivindeki numarası. */
        val samile: Int? get() = SamileListesi.kaynakNo(kaynakAdi)
        /** Dosyası seçtirilmeden indirilebilir. */
        val inebilir: Boolean get() = depoYolu != null || samile != null
    }

    fun liste(): List<Kitap> = vt.sorgu("SELECT id,title,author,volume,source_name,repo_path FROM book_wait ORDER BY title,volume,id") {
        Kitap(it.metin(0)!!, it.metin(1)!!, it.metin(2), it.metin(3), it.metin(4), it.metin(5))
    }

    /** Yeni eklenen kitaba bekleyen bilgisini yazar; ekleyenin işlemi içinde çağrılır. Bekleyen yoksa false. */
    fun uygula(id: String): Boolean {
        if (vt.tek("SELECT 1 FROM book_wait WHERE id=?", id) { 1 } == null) return false
        // OR IGNORE: bozuk bir alan kitabın eklenmesini engellemesin.
        vt.calistir(
            """UPDATE OR IGNORE book SET title=w.title, title_ar=w.title_ar, author=w.author, lang=w.lang, lang_mixed=w.lang_mixed, kurdish=w.kurdish, category=w.category,
                 category_auto=w.category_auto, volume=w.volume, edition=w.edition, commentary_of=w.commentary_of, same_work=w.same_work, archived_at=w.archived_at, edited_at=w.edited_at
               FROM book_wait w WHERE w.id=book.id AND book.id=?""", id,
        )
        vt.calistir("INSERT OR IGNORE INTO position(book_id,page_no,updated_at) SELECT id,page_no,coalesce(read_at,0) FROM book_wait WHERE id=?1 AND page_no IN (SELECT no FROM page WHERE book_id=?1)", id)
        vt.calistir("INSERT OR IGNORE INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) SELECT id,book_id,page_no,title,level,hidden,created_at FROM toc_wait WHERE book_id=?", id)
        birak(id)
        return true
    }

    /** Kullanıcı bu kitabı beklemekten vazgeçti; yer imi ve notlarına dokunulmaz. */
    fun birak(id: String) {
        vt.calistir("DELETE FROM book_wait WHERE id=?", id)
        vt.calistir("DELETE FROM toc_wait WHERE book_id=?", id)
    }
}
