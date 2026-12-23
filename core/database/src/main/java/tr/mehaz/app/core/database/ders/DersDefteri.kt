package tr.mehaz.app.core.database.ders

import tr.mehaz.app.core.database.Veritabani

/** Derslerde nerede kalındı, hangi soru yanlış yapıldı (3.4.0, K90, şema v17). Ders metni burada durmaz. */
class DersDefteri(private val vt: Veritabani) {
    data class Yer(val anahtar: String, val yer: Int, val bitti: Boolean, val zaman: Long)

    fun yerler(): List<Yer> = vt.sorgu("SELECT key,pos,done,updated_at FROM lesson ORDER BY updated_at DESC, key") { Yer(it.metin(0) ?: "", it.int(1), it.int(2) == 1, it.long(3)) }

    /** Biten ders yeniden açılınca bitmiş kalır; yalnız yeri değişir. */
    fun yaz(anahtar: String, yer: Int, bitti: Boolean, zaman: Long = System.currentTimeMillis()) {
        vt.calistir(
            "INSERT INTO lesson(key,pos,done,updated_at) VALUES(?,?,?,?) ON CONFLICT(key) DO UPDATE SET pos=excluded.pos, done=max(done,excluded.done), updated_at=excluded.updated_at",
            anahtar, yer, if (bitti) 1 else 0, zaman,
        )
    }

    fun sil(anahtar: String) { vt.calistir("DELETE FROM lesson WHERE key=?", anahtar) }

    /**
     * Sorunun sonucu. Yanlış ertesi gün yeniden sorulur; [GEREKEN] kez üst üste doğru olunca listeden çıkar. Listede
     * olmayan soruyu doğru bilmek kayıt açmaz.
     */
    fun cevap(soru: String, dogru: Boolean, bugun: Long, zaman: Long = System.currentTimeMillis()) = vt.islem {
        if (!dogru) {
            vt.calistir("INSERT INTO lesson_miss(id,right,day,updated_at) VALUES(?,0,?,?) ON CONFLICT(id) DO UPDATE SET right=0, day=excluded.day, updated_at=excluded.updated_at", soru, bugun + 1, zaman)
        } else {
            vt.calistir("UPDATE lesson_miss SET right=right+1, day=?, updated_at=? WHERE id=? AND day<=?", bugun + ARA, zaman, soru, bugun)
            vt.calistir("DELETE FROM lesson_miss WHERE id=? AND right>=$GEREKEN", soru)
        }
    }

    /** Sorusu artık çıkarılamayan kayıt. */
    fun yanlisSil(soru: String) { vt.calistir("DELETE FROM lesson_miss WHERE id=?", soru) }

    /** Bugün yeniden sorulacaklar, en eskisi önce. */
    fun tekrarlar(bugun: Long, adet: Int): List<String> = vt.sorgu("SELECT id FROM lesson_miss WHERE day<=? ORDER BY day, updated_at, id LIMIT ?", bugun, adet) { it.metin(0) ?: "" }

    companion object {
        const val GEREKEN = 2
        const val ARA = 3
    }
}
