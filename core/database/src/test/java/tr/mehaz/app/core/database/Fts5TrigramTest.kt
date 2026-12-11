package tr.mehaz.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Test

/** Görev 2.2a şartı: FTS5 trigram paketli SQLite'ta çalışır (uydurma metinlerle). */
class Fts5TrigramTest {

    private fun kur(vt: Veritabani) {
        vt.betik("CREATE VIRTUAL TABLE f USING fts5(text, tokenize='trigram')")
        val metinler = listOf(
            "namaz imanın ikinci rüknüdür",
            "oruç ramazan ayında tutulur",
            "الصلاة عماد الدين",
            "kitabın birinci bölümü örnek metin",
        )
        metinler.forEachIndexed { i, m -> vt.calistir("INSERT INTO f(rowid, text) VALUES(?, ?)", i + 1, m) }
    }

    private fun ara(vt: Veritabani, ifade: String) =
        vt.sorgu("SELECT rowid FROM f WHERE f MATCH ? ORDER BY rowid", ifade) { it.int(0) }

    @Test fun ucHarfVeUzeriKelimeIcindeBulur() {
        Veritabani.bellekte().use { vt ->
            kur(vt)
            assertEquals(listOf(1), ara(vt, "\"namaz\""))
            assertEquals(listOf(1, 2), ara(vt, "\"maz\"")) // kelime ortası: namaz, ramazan
            assertEquals(listOf(2), ara(vt, "\"ramazan ay\"")) // kelimeler arası
            assertEquals(listOf(4), ara(vt, "\"örnek\""))
            assertEquals(listOf(1, 4), ara(vt, "\"ikinci\" OR \"birinci\""))
        }
    }

    @Test fun arapcaBulur() {
        Veritabani.bellekte().use { vt ->
            kur(vt)
            assertEquals(listOf(3), ara(vt, "\"الصلاة\""))
            assertEquals(listOf(3), ara(vt, "\"عماد\""))
        }
    }

    @Test fun ikiHarfLikeIle() {
        Veritabani.bellekte().use { vt ->
            kur(vt)
            // Trigram dizini LIKE'ı da hızlandırır; iki harf MATCH ile aranmaz (v1-reader.sql notu).
            val like = { k: String -> vt.sorgu("SELECT rowid FROM f WHERE text LIKE ? ORDER BY rowid", k) { it.int(0) } }
            assertEquals(listOf(2), like("%ru%")) // oruç
            assertEquals(listOf(1), like("%ük%")) // rüknüdür
        }
    }

    @Test fun asciiBuyukKucukHarfDuyarsiz() {
        Veritabani.bellekte().use { vt ->
            kur(vt)
            assertEquals(listOf(1), ara(vt, "\"NAMAZ\""))
        }
    }

    @Test fun kullaniciMetniParametreOlarakGuvenli() {
        Veritabani.bellekte().use { vt ->
            kur(vt)
            // Kullanıcının yazdığı metin FTS sözdizimine çevrilmeden önce tırnaklanır; burada yalnız
            // bağlanan değerin SQL'e karışmadığı gösterilir.
            assertEquals(emptyList<Int>(), ara(vt, "\"'); DROP TABLE f; --\""))
            assertEquals(4, vt.tek("SELECT count(*) FROM f") { it.int(0) })
        }
    }
}
