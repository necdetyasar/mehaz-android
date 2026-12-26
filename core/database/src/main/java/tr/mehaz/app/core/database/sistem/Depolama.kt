package tr.mehaz.app.core.database.sistem

import tr.mehaz.app.core.database.Veritabani

/**
 * Veritabanının içindeki yer dağılımı (Görev 4.3): SQLite'ın `dbstat` sanal tablosundan gerçek sayfa boyutları.
 * Dizinler (index) ait oldukları tabloya sayılır; FTS5'in gölge tabloları arama dizinine.
 */
object Depolama {
    data class Dagilim(val kitaplar: Long, val aramaDizini: Long, val kisisel: Long, val bos: Long, val diger: Long) {
        val toplam: Long get() = kitaplar + aramaDizini + kisisel + bos + diger
    }

    private val KITAP = setOf("book", "page", "toc", "book_stat")
    private val KISISEL = setOf("position", "bookmark", "highlight", "saved_passage", "tag", "pref", "toc_user", "page_edit", "page_tr", "asked")

    /** Bundan büyük dosyada her sayfaya tek tek bakmak dakikalar sürer; kitap metni örnekten hesaplanır (K97). */
    private const val BUYUK = 1L shl 30

    private fun buyukDagilim(vt: Veritabani, toplam: Long, bos: Long): Dagilim {
        val son = vt.tek("SELECT max(id) FROM page") { it.long(0) } ?: 0L
        // Kütüphaneye yayılmış örnek sayfaların ortalama boyu × sayfa sayısı; SQLite'ın satır ve dizin payı yaklaşık onda birdir.
        var n = 0
        var bayt = 0L
        for (i in 0 until 400) vt.tek("SELECT length(CAST(blocks AS BLOB)) FROM page WHERE id>=? LIMIT 1", son * i / 400) { it.long(0) }?.let { n++; bayt += it }
        val sayfa = vt.tek("SELECT coalesce(sum(${tr.mehaz.app.core.database.kitap.KitapSayilari.sutun("pages")}),0) FROM book b LEFT JOIN book_stat bs ON bs.book_id=b.id") { it.long(0) } ?: 0L
        val kisisel = KISISEL.sumOf { t -> vt.tek("SELECT sum(pgsize) FROM dbstat('main') WHERE name=?", t) { it.long(0) } ?: 0L }
        val kitap = (if (n == 0) 0L else bayt * 11 / 10 / n * sayfa).coerceAtMost(toplam - bos - kisisel)
        return Dagilim(kitap, toplam - bos - kisisel - kitap, kisisel, bos, 0)
    }

    fun dagilim(vt: Veritabani): Dagilim {
        val boy = vt.tek("PRAGMA page_size") { it.long(0) } ?: 0L
        val toplam = (vt.tek("PRAGMA page_count") { it.long(0) } ?: 0L) * boy
        if (toplam > BUYUK) return buyukDagilim(vt, toplam, (vt.tek("PRAGMA freelist_count") { it.long(0) } ?: 0L) * boy)
        var kitap = 0L
        var dizin = 0L
        var kisisel = 0L
        var diger = 0L
        vt.sorgu(
            """SELECT coalesce(m.tbl_name, s.name), sum(s.pgsize)
               FROM dbstat('main') s LEFT JOIN sqlite_schema m ON m.name=s.name
               GROUP BY 1""",
        ) { it.metin(0) to it.long(1) }.forEach { (ad, boyut) ->
            when {
                ad == null -> diger += boyut
                ad in KITAP -> kitap += boyut
                ad.startsWith("page_fts") || ad.startsWith("page_word") || ad.startsWith("ask_") || ad == "page_ask" || ad == "word_todo" || ad == "search_index" -> dizin += boyut
                ad in KISISEL -> kisisel += boyut
                else -> diger += boyut
            }
        }
        val sayfa = vt.tek("PRAGMA page_size") { it.long(0) } ?: 0L
        val bos = (vt.tek("PRAGMA freelist_count") { it.long(0) } ?: 0L) * sayfa
        // SQLite'ın kendi yer haritası dbstat'ta görünmez.
        return Dagilim(kitap, dizin, kisisel, bos, maxOf(diger, toplam - kitap - dizin - kisisel - bos))
    }
}
