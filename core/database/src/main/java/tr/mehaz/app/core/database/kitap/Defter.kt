package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.Veritabani

/**
 * Defterim'in verisi (EKRANLAR.md "Defterim"): okuyucuda eklenen yer imi, vurgu ve notlar `library.db`'den.
 * Not, vurgunun `note` alanıdır; notu silmek vurguyu silmez. Kitap kütüphaneden kalkmışsa kayıt yine
 * gösterilir (kitap adı boş gelir).
 */
class Defter(private val vt: Veritabani) {

    enum class Tur { YER_IMI, VURGU }

    data class Kayit(
        val tur: Tur,
        val id: String,
        val kitapId: String,
        /** Kitap kütüphanede yoksa null. */
        val kitapAdi: String?,
        val muellif: String?,
        val dal: String?,
        val sayfa: Int,
        /** Yer iminde sayfanın bulunduğu bölüm; vurguda boş. */
        val bolum: String?,
        /** Vurguda 1 sarı, 2 yeşil, 3 pembe; yer iminde 0. */
        val renk: Int,
        val alinti: String,
        val not: String,
        val zaman: Long,
    )

    fun yerImleri(): List<Kayit> = vt.sorgu(
        """SELECT m.id, m.book_id, b.title, b.author, b.category, m.page_no, m.created_at,
                  (SELECT t.title FROM toc t WHERE t.book_id=m.book_id AND t.page_no<=m.page_no ORDER BY t.page_no DESC, t.ord DESC LIMIT 1)
           FROM bookmark m LEFT JOIN book b ON b.id=m.book_id
           ORDER BY m.created_at DESC, m.id""",
    ) { s ->
        Kayit(
            Tur.YER_IMI, s.metin(0) ?: "", s.metin(1) ?: "", s.metin(2), s.metin(3), s.metin(4), s.int(5),
            s.metin(7), 0, "", "", s.long(6),
        )
    }

    fun vurgular(): List<Kayit> = vt.sorgu(
        """SELECT h.id, h.book_id, b.title, b.author, b.category, h.page_no, h.color, h.quote, h.note, h.created_at
           FROM highlight h LEFT JOIN book b ON b.id=h.book_id
           ORDER BY h.created_at DESC, h.id""",
    ) { s ->
        Kayit(
            Tur.VURGU, s.metin(0) ?: "", s.metin(1) ?: "", s.metin(2), s.metin(3), s.metin(4), s.int(5),
            null, s.int(6), s.metin(7) ?: "", s.metin(8) ?: "", s.long(9),
        )
    }

    /** Notu olan vurgular. */
    fun notlar(): List<Kayit> = vurgular().filter { it.not.isNotBlank() }

    fun yerImiSil(id: String): Boolean = vt.calistir("DELETE FROM bookmark WHERE id=?", id) == 1

    /** Vurguyu (notuyla birlikte) siler. */
    fun vurguSil(id: String): Boolean = vt.calistir("DELETE FROM highlight WHERE id=?", id) == 1

    /** Yalnız notu siler; vurgu kalır. */
    fun notSil(id: String): Boolean = vt.calistir("UPDATE highlight SET note='' WHERE id=? AND note<>''", id) == 1

    fun tumYerImleriniSil(): Int = vt.calistir("DELETE FROM bookmark")

    /** Bütün vurgular ve notları silinir. */
    fun tumVurgulariSil(): Int = vt.calistir("DELETE FROM highlight")

    /** Bütün notlar silinir; vurgular kalır. */
    fun tumNotlariSil(): Int = vt.calistir("UPDATE highlight SET note='' WHERE note<>''")
}
