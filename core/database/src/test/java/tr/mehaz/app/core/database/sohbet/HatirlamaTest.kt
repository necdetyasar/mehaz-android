package tr.mehaz.app.core.database.sohbet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import java.io.File

class HatirlamaTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun ac() = KutuphaneSemasi.ac(File(klasor.root, "a.db"), File(klasor.root, "g"))

    private fun soz(vt: Veritabani, sohbet: String, no: Int, metin: String, zaman: Long, cevap: String? = null) {
        vt.calistir("INSERT OR IGNORE INTO chat_thread(id,title,kip,created_at,updated_at) VALUES(?,'S','sohbet',1,1)", sohbet)
        vt.calistir("INSERT INTO chat_message(id,thread_id,ord,role,kip,text,state,created_at) VALUES(?,?,?,'user','sohbet',?,'done',?)", "$sohbet-$no", sohbet, no, metin, zaman)
        if (cevap != null) vt.calistir("INSERT INTO chat_message(id,thread_id,ord,role,kip,text,state,label,created_at) VALUES(?,?,?,'assistant','sohbet','','done',?,?)", "$sohbet-${no + 1}", sohbet, no + 1, cevap, zaman)
    }

    @Test fun kelimeyleBulurKartlariVeBuKonusmayiAlmaz() = ac().use { vt ->
        soz(vt, "a", 0, "Kardeşimin düğünü için Konya'ya gideceğiz", 100)
        soz(vt, "a", 1, "Bugün hava çok sıcaktı, canım sıkıldı", 110)
        soz(vt, "b", 0, "Düğünde namaz nasıl kılınır acaba", 120, "sor")
        soz(vt, "c", 0, "Düğün hazırlığı beni yordu", 130)
        val h = Hatirlama(vt)
        assertEquals(listOf("a-0"), h.ara("Düğün nasıl geçmişti?", null, null, "c", null, 0.4, 3).map { it.soz.id })
        assertEquals(setOf("a-0", "c-0"), h.ara("Düğün nasıl geçmişti?", null, null, null, null, 0.4, 3).map { it.soz.id }.toSet())
        assertTrue(h.ara("Düğün nasıl geçmişti?", null, null, null, null, 0.4, 3, enAzKelime = 2).isEmpty())
        assertTrue(h.ara("Araba tamiri ne kadar tutar", null, null, null, null, 0.4, 3).isEmpty())
        assertEquals(listOf("c-0"), h.ara("Düğün nasıl geçmişti?", null, null, null, 125L..200L, 0.4, 3).map { it.soz.id })
    }

    @Test fun anlamlaBulurVeSilineninIziKalmaz() = ac().use { vt ->
        soz(vt, "a", 0, "İmtihandan geçemedim, moralim bozuk", 100)
        soz(vt, "b", 0, "Akşam yemeğinde mercimek pişirdim", 110)
        val m = Hafiza(vt).ekle("goal", "Her gün iki sayfa ezber", null, null, zaman = 120)
        val h = Hatirlama(vt)
        assertEquals(3, h.eksikler("m1", 10).size)
        for (s in h.eksikler("m1", 10)) h.yaz(s, "m1", when (s.id) { "a-0" -> floatArrayOf(1f, 0f, 0f); "b-0" -> floatArrayOf(0f, 1f, 0f); else -> floatArrayOf(0f, 0f, 1f) })
        assertTrue(h.eksikler("m1", 10).isEmpty())
        assertEquals(3, h.eksikler("m2", 10).size)
        val soru = floatArrayOf(0.9f, 0.1f, 0f)
        assertEquals(listOf("a-0"), h.ara("Sınavlar ne oldu", soru, "m1", null, null, 0.5, 3).map { it.soz.id })
        val iz = { vt.tek("SELECT count(*) FROM recall") { it.int(0) } }
        // Metin değişince eski vektör geçersizdir.
        Hafiza(vt).duzelt(m.id, "Her gün üç sayfa ezber")
        assertEquals(2, iz())
        vt.calistir("DELETE FROM chat_thread WHERE id='a'")
        assertEquals(1, iz())
        assertTrue(h.ara("Sınavlar ne oldu", soru, "m1", null, null, 0.5, 3).isEmpty())
        h.yaz(Hatirlama.Soz(Hatirlama.Tur.MESAJ, "yok", "a", "x", 1), "m1", soru)
        assertEquals(1, iz())
    }
}
