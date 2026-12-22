package tr.mehaz.app.core.database.sohbet

import tr.mehaz.app.core.database.Veritabani
import java.util.UUID

/**
 * Mim'in hafızası (3.3.0, K84, şema v15 `memory`): yalnız kullanıcının onayladığı kendi sözleri. Model buraya yazmaz.
 * Silinen kaydın içeriği dosyada da kalmaz (`secure_delete` ve WAL'ın boşaltılması).
 */
class Hafiza(private val vt: Veritabani) {
    data class Kayit(
        val id: String,
        /** goal, promise, like, difficulty, about */
        val tur: String,
        val metin: String,
        val soz: String,
        val sohbetId: String?,
        /** active, done, failed */
        val durum: String,
        val vakit: Long?,
        val olusturma: Long,
    )

    fun liste(): List<Kayit> = vt.sorgu("SELECT id,kind,text,quote,thread_id,state,due_at,created_at FROM memory ORDER BY created_at, id") { s ->
        Kayit(s.metin(0) ?: "", s.metin(1) ?: "", s.metin(2) ?: "", s.metin(3) ?: "", s.metin(4), s.metin(5) ?: "", s.metin(6)?.toLongOrNull(), s.long(7))
    }

    /** Aynı söz ikinci kez yazılmaz; var olan kayıt döner. */
    fun ekle(tur: String, soz: String, sohbetId: String?, vakit: Long?, zaman: Long = System.currentTimeMillis()): Kayit = vt.islem {
        val s = soz.trim().take(EN_UZUN)
        liste().firstOrNull { it.durum == "active" && it.tur == tur && it.soz == s } ?: run {
            val id = UUID.randomUUID().toString()
            vt.calistir("INSERT INTO memory(id,kind,text,quote,thread_id,state,due_at,created_at,updated_at) VALUES(?,?,?,?,?,'active',?,?,?)", id, tur, s, s, sohbetId, vakit, zaman, zaman)
            Kayit(id, tur, s, s, sohbetId, "active", vakit, zaman)
        }
    }

    /** Boş metin kabul edilmez. */
    fun duzelt(id: String, metin: String, zaman: Long = System.currentTimeMillis()): Boolean {
        val m = metin.trim().take(EN_UZUN)
        return m.isNotEmpty() && vt.calistir("UPDATE memory SET text=?, updated_at=? WHERE id=?", m, zaman, id) > 0
    }

    fun durumYaz(id: String, durum: String, zaman: Long = System.currentTimeMillis()) {
        vt.calistir("UPDATE memory SET state=?, updated_at=? WHERE id=?", durum, zaman, id)
    }

    fun sil(id: String) = temizle { vt.calistir("DELETE FROM memory WHERE id=?", id) }

    fun hepsiniSil() = temizle { vt.calistir("DELETE FROM memory") }

    private fun temizle(sil: () -> Unit) {
        vt.sorgu("PRAGMA secure_delete=ON") { it.int(0) }
        sil()
        // Başka bir bağlantı o anda okuyorsa boşaltma sonraki silmeye kalır; silme yine geçerlidir.
        runCatching { vt.sorgu("PRAGMA wal_checkpoint(TRUNCATE)") { it.int(0) } }
    }

    companion object {
        const val EN_UZUN = 500
    }
}
