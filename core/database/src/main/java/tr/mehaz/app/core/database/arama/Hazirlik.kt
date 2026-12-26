package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.KitapSayilari
import java.security.MessageDigest

/**
 * Hazırlık (`page_ask`, v21, K101): her sayfanın cevapladığı sorular. Yapay zekâ yazar, yalnız aramada kullanılır; hiçbir yerde
 * gösterilmez ve kaynak sayılmaz. Sayfa değişirse [AramaDizini] satırı siler ve sayfa yeniden hazırlanır.
 */
class Hazirlik(private val vt: Veritabani) {
    class Sayfa(val kitap: String, val no: Int, val sira: Int, val metin: String, val ozet: String)

    data class Durum(val hazir: Int, val toplam: Int)

    fun durum(): Durum = vt.sorgu(
        "SELECT ${KitapSayilari.sutun("searchable")},(SELECT count(*) FROM page_ask a WHERE a.book_id=b.id) FROM book b LEFT JOIN book_stat bs ON bs.book_id=b.id WHERE b.archived_at IS NULL",
    ) { r -> r.int(0).let { minOf(it, r.int(1)) to it } }.let { l -> Durum(l.sumOf { it.first }, l.sumOf { it.second }) }

    /** Hazırlanacak kitaplar; son eklenen önce. */
    fun kitaplar(): List<String> = vt.sorgu("SELECT id FROM book WHERE archived_at IS NULL ORDER BY added_at DESC, rowid DESC") { it.metin(0)!! }

    /** [kitap]'ın [sonraki]'nden başlayan hazırlanmamış sayfaları. */
    fun bekleyen(kitap: String, sonraki: Int, adet: Int): List<Sayfa> = vt.sorgu(
        """SELECT no, idx, blocks FROM page p WHERE book_id=? AND idx>=? AND searchable=1
           AND NOT EXISTS (SELECT 1 FROM page_ask a WHERE a.book_id=p.book_id AND a.page_no=p.no) ORDER BY idx LIMIT ?""", kitap, sonraki, adet,
    ) { r -> SayfaMetni.cikar(r.metin(2) ?: "[]").let { Sayfa(kitap, r.int(0), r.int(1), it, ozet(it)) } }

    /** Soruları yazar; boş liste sayfanın soru taşımadığını gösterir. Sayfa bu arada değiştiyse dizin yazılırken fark edilir. */
    fun yaz(s: Sayfa, sorular: List<String>, zaman: Long = System.currentTimeMillis()) {
        val body = sorular.map { it.replace('\n', ' ').trim().take(EN_UZUN) }.filter { it.isNotEmpty() }.distinct().take(EN_COK).joinToString("\n")
        vt.calistir("INSERT OR REPLACE INTO page_ask(book_id,page_no,source,body,created_at) VALUES(?,?,?,?,?)", s.kitap, s.no, s.ozet, body, zaman)
    }

    companion object {
        /** `ask_one` sıra numarası 32'den küçük kalmalı. */
        const val EN_COK = 24
        private const val EN_UZUN = 300

        fun ozet(metin: String): String = MessageDigest.getInstance("SHA-256").digest(metin.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
