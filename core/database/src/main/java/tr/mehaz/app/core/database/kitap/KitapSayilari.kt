package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.Veritabani

/**
 * Kitapların sayıları (`book_stat`, v20, K97): raf, dizin durumu ve arama milyonlarca sayfayı her seferinde saymasın. Tetikleyici,
 * sayfası değişen kitabın satırını siler; [tamamla] eksik satırları yazar. Satır yoksa okuyan sorgular sayfalardan sayar.
 */
object KitapSayilari {
    /** `book b LEFT JOIN book_stat bs ON bs.book_id=b.id` olan sorguda bir sayı. */
    internal fun sutun(ad: String): String = when (ad) {
        "pages" -> "coalesce(bs.pages,(SELECT count(*) FROM page p WHERE p.book_id=b.id))"
        "first_no" -> "coalesce(bs.first_no,(SELECT min(no) FROM page p WHERE p.book_id=b.id))"
        "last_no" -> "coalesce(bs.last_no,(SELECT max(no) FROM page p WHERE p.book_id=b.id))"
        "searchable" -> "coalesce(bs.searchable,(SELECT count(*) FROM page p WHERE p.book_id=b.id AND p.searchable=1))"
        "ocr" -> "coalesce(bs.ocr,(SELECT count(*) FROM page p WHERE p.book_id=b.id AND p.ocr>0))"
        "checked" -> "coalesce(bs.checked,(SELECT count(*) FROM page p WHERE p.book_id=b.id AND p.ocr=2))"
        "first_id" -> "coalesce(bs.first_id,(SELECT min(id) FROM page p WHERE p.book_id=b.id))"
        "last_id" -> "coalesce(bs.last_id,(SELECT max(id) FROM page p WHERE p.book_id=b.id))"
        else -> error(ad)
    }

    /** Eksik satırları yazar (null: bütün kitaplar). Sayfası olmayan kitaba satır yazılmaz. */
    fun tamamla(vt: Veritabani, kitap: String? = null) {
        val eksik = if (kitap != null) listOf(kitap)
        else vt.sorgu("SELECT id FROM book WHERE id NOT IN (SELECT book_id FROM book_stat)") { it.metin(0)!! }
        for (k in eksik) vt.calistir(
            """INSERT OR REPLACE INTO book_stat(book_id,pages,first_no,last_no,searchable,ocr,checked,first_id,last_id)
               SELECT book_id,count(*),min(no),max(no),sum(searchable=1),sum(ocr>0),sum(ocr=2),min(id),max(id) FROM page WHERE book_id=? GROUP BY book_id""", k,
        )
    }

    /** Bir kitabın sayfalarının `page.id` aralığı. */
    internal class Aralik(val kitap: String, val ilk: Long, val son: Long)

    /** Arşivde olmayan [kitaplar]'ın (null: hepsi) aralıkları, sırayla. Aralıklar çakışıyorsa (olmamalı) null: sayfa sayfa bakılmalı. */
    internal fun araliklar(vt: Veritabani, kitaplar: Collection<String>?): List<Aralik>? {
        val secili = kitaplar?.toHashSet()
        val l = vt.sorgu("SELECT b.id,${sutun("first_id")},${sutun("last_id")} FROM book b LEFT JOIN book_stat bs ON bs.book_id=b.id") {
            if (it.bosMu(1)) null else Aralik(it.metin(0)!!, it.long(1), it.long(2))
        }.filterNotNull().sortedBy { it.ilk }
        for (i in 1 until l.size) if (l[i].ilk <= l[i - 1].son) return null
        val arsiv = vt.sorgu("SELECT id FROM book WHERE archived_at IS NOT NULL") { it.metin(0)!! }.toHashSet()
        return l.filter { it.kitap !in arsiv && (secili == null || it.kitap in secili) }
    }
}
