package tr.mehaz.app.core.database.sohbet

import tr.mehaz.app.core.database.Veritabani

/**
 * Mim'in denediği yollar ve tutup tutmadıkları (3.3.2, K87, şema v16 `approach`). Konuşma başına bir yol. Sonucu yalnız
 * kullanıcının kendi işareti ("Yaptım", ezber kaydı) belirler; bilinmeyen sonuç sayılmaz.
 */
class Yollar(private val vt: Veritabani) {
    data class Kayit(val sohbetId: String, val tur: String, val sonuc: Boolean?, val zaman: Long)

    fun liste(): List<Kayit> = vt.sorgu("SELECT thread_id,kind,outcome,created_at FROM approach ORDER BY created_at, rowid") { s ->
        Kayit(s.metin(0) ?: "", s.metin(1) ?: "", s.metin(2)?.let { it == "worked" }, s.long(3))
    }

    /** Konuşmada ilk kullanıldığında yazılır; sonrakiler sayılmaz. */
    fun kullanildi(sohbetId: String, tur: String, zaman: Long = System.currentTimeMillis()) {
        vt.calistir("INSERT OR IGNORE INTO approach(thread_id,kind,created_at) VALUES(?,?,?)", sohbetId, tur, zaman)
    }

    /** Sonuç bir kez yazılır. */
    fun sonuc(sohbetId: String, tuttu: Boolean) {
        vt.calistir("UPDATE approach SET outcome=? WHERE thread_id=? AND outcome IS NULL", if (tuttu) "worked" else "failed", sohbetId)
    }

    fun turuSil(tur: String) { vt.calistir("DELETE FROM approach WHERE kind=?", tur) }
    fun hepsiniSil() { vt.calistir("DELETE FROM approach") }
}
