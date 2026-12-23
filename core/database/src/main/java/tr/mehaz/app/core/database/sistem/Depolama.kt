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

    private val KITAP = setOf("book", "page", "toc")
    private val KISISEL = setOf("position", "bookmark", "highlight", "saved_passage", "tag", "pref")

    fun dagilim(vt: Veritabani): Dagilim {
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
                ad.startsWith("page_fts") || ad == "search_index" || ad.startsWith("sem_") -> dizin += boyut
                ad in KISISEL -> kisisel += boyut
                else -> diger += boyut
            }
        }
        val sayfa = vt.tek("PRAGMA page_size") { it.long(0) } ?: 0L
        val bos = (vt.tek("PRAGMA freelist_count") { it.long(0) } ?: 0L) * sayfa
        return Dagilim(kitap, dizin, kisisel, bos, diger)
    }
}
