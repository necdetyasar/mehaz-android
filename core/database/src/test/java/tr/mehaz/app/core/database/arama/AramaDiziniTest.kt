package tr.mehaz.app.core.database.arama

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.IceAktarici
import tr.mehaz.app.core.database.kitap.UydurmaKutuphane
import java.io.File
import java.security.MessageDigest

class AramaDiziniTest {
    @get:Rule val klasor = TemporaryFolder()

    private val kitaplar = listOf(
        UydurmaKutuphane.Kitap(
            id = "bir", baslik = "Birinci", nums = (1..25).toList(), ch = 10, ns = listOf(3),
            sayfa = { no -> listOf(listOf("h1", "Bölüm $no"), listOf("p", "Kur’an-ı Kerîm sayfa$no namaz ve oruç"), listOf("M", "künyegizli")) },
        ),
        UydurmaKutuphane.Kitap(
            id = "iki", baslik = "İkinci", nums = (560..564).toList(), ch = 4, lang = "ar",
            sayfa = { no -> listOf(listOf("p", "كِتَابُ الصَّلاةِ ${no}")) },
        ),
    )

    private fun hazir(dosyaAdi: String = "library.db"): Veritabani {
        val f = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(kitaplar)) }
        val ozet = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        val vt = KutuphaneSemasi.ac(File(klasor.root, dosyaAdi), File(klasor.root, "yedek"))
        IceAktarici(vt).aktar(f, ozet)
        return vt
    }

    /** Sorgu, FTS5 trigram ile (3+ harf) veya LIKE ile (2 harf) normalize metinde aranır. */
    private fun bul(vt: Veritabani, sorgu: String): List<String> {
        val q = AramaNormu.normallestir(sorgu)
        val sql = if (q.length >= 3) {
            "SELECT p.book_id||':'||p.no FROM page_fts f JOIN page p ON p.id=f.rowid WHERE page_fts MATCH ? ORDER BY p.book_id, p.idx"
        } else {
            "SELECT p.book_id||':'||p.no FROM page_fts f JOIN page p ON p.id=f.rowid WHERE f.text LIKE ? ORDER BY p.book_id, p.idx"
        }
        val arg = if (q.length >= 3) "\"" + q.replace("\"", "\"\"") + "\"" else "%$q%"
        return vt.sorgu(sql, arg) { it.metin(0)!! }
    }

    private fun fts(vt: Veritabani) = vt.tek("SELECT count(*) FROM page_fts") { it.int(0) }

    @Test fun mevcutKitaplarDizinlenirVeAranir() {
        hazir().use { vt ->
            val d = AramaDizini(vt)
            assertEquals(AramaDizini.Durum(0, 29, 0, 2), d.durum())
            assertEquals(AramaDizini.Sonuc.HAZIR, d.calis(parti = 7))
            assertEquals(AramaDizini.Durum(29, 29, 2, 2), d.durum())
            assertEquals(29, fts(vt)) // 25 + 5 sayfa, aranmayan 1 sayfa (ns) yok
            assertEquals(listOf("bir:12"), bul(vt, "SAYFA12 namaz"))
            assertEquals(24, bul(vt, "kuran").size)
            assertEquals(listOf("bir:4"), bul(vt, "bölüm 4"))
            assertTrue(bul(vt, "bölüm 3").isEmpty()) // aramaya girmeyen sayfa (ns)
            assertTrue(bul(vt, "künyegizli").isEmpty()) // M bloğu aranmaz
            assertEquals(listOf("iki:560", "iki:561", "iki:562", "iki:563", "iki:564"), bul(vt, "صلاه"))
            assertEquals(5, bul(vt, "56").size) // iki harf: LIKE
        }
    }

    /** Kesilirse kaldığı yerden sürer; sonuç kesintisiz çalışmayla aynıdır. */
    @Test fun kesilirseKaldigiYerdenSurer() {
        val tam = hazir("tam.db").use { vt ->
            AramaDizini(vt).calis(parti = 4)
            vt.sorgu("SELECT rowid, text FROM page_fts ORDER BY rowid") { it.long(0) to it.metin(1) }
        }
        hazir().use { vt ->
            var parti = 0
            vt.calistir("DELETE FROM word_todo") // yalnız lafız dizininin partileri sayılsın
            assertEquals(AramaDizini.Sonuc.IPTAL, AramaDizini(vt).calis(parti = 4, iptalMi = { parti++ >= 3 }))
            val ara = AramaDizini(vt).durum()
            assertEquals(12, ara.hazirSayfa)
            assertFalse(ara.hazir)
            assertEquals(12, fts(vt))
        }
        // Uygulama yeniden açıldı (yeni bağlantı).
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            val d = AramaDizini(vt)
            assertEquals(AramaDizini.Sonuc.HAZIR, d.calis(parti = 4))
            assertEquals(tam, vt.sorgu("SELECT rowid, text FROM page_fts ORDER BY rowid") { it.long(0) to it.metin(1) })
            // Tekrar çalışmak bir şey değiştirmez (aynı iş anahtarı).
            assertEquals(AramaDizini.Sonuc.HAZIR, d.calis(parti = 4))
            assertEquals(29, fts(vt))
        }
    }

    @Test fun surumDegisinceKitapYenidenDizinlenir() {
        hazir().use { vt ->
            val d = AramaDizini(vt)
            d.calis()
            vt.calistir("UPDATE page SET blocks='[[\"p\",\"yeni metin\"]]' WHERE book_id='iki'")
            vt.calistir("UPDATE book SET text_revision=2 WHERE id='iki'")
            assertFalse(d.durum().hazir)
            assertEquals(24, d.durum().hazirSayfa)
            assertEquals(AramaDizini.Sonuc.HAZIR, d.calis())
            assertEquals(5, bul(vt, "yeni metin").size)
            assertTrue(bul(vt, "صلاه").isEmpty())
            // Normalizasyon sürümü değişmiş gibi: kitap baştan kurulur.
            vt.calistir("UPDATE search_index SET norm_version=0 WHERE book_id='bir'")
            assertEquals(5, d.durum().hazirSayfa)
            assertEquals(AramaDizini.Sonuc.HAZIR, d.calis())
            assertEquals(29, fts(vt))
        }
    }

    @Test fun olmayanSayfalarinDiziniSilinir() {
        hazir().use { vt ->
            val d = AramaDizini(vt)
            d.calis()
            vt.calistir("DELETE FROM book WHERE id='iki'") // sayfalar ON DELETE CASCADE ile gider
            assertEquals(0, vt.tek("SELECT count(*) FROM search_index WHERE book_id='iki'") { it.int(0) })
            assertEquals(AramaDizini.Sonuc.HAZIR, d.calis())
            assertEquals(24, fts(vt))
            assertEquals(AramaDizini.Durum(24, 24, 1, 1), d.durum())
        }
    }

    @Test fun yenidenKurKaynakMetneDokunmaz() {
        hazir().use { vt ->
            val d = AramaDizini(vt)
            d.calis()
            val sayfalar = vt.sorgu("SELECT blocks FROM page ORDER BY id") { it.metin(0) }
            d.yenidenKur()
            assertEquals(0, fts(vt))
            assertEquals(AramaDizini.Durum(0, 29, 0, 2), d.durum())
            assertEquals(sayfalar, vt.sorgu("SELECT blocks FROM page ORDER BY id") { it.metin(0) })
            assertEquals(AramaDizini.Sonuc.HAZIR, d.calis())
            assertEquals(29, fts(vt))
        }
    }

    /** Yer azalınca durur; yer açılınca kaldığı yerden sürer. İlerleme bellekte doğru sayılır. */
    @Test fun yerYoksaDururSonraSurer() {
        hazir().use { vt ->
            val d = AramaDizini(vt)
            var sayac = 0
            vt.calistir("DELETE FROM word_todo")
            val gorulen = ArrayList<AramaDizini.Durum>()
            assertEquals(AramaDizini.Sonuc.YER_YOK, d.calis(parti = 5, yerVar = { sayac++ < 2 }, ilerleme = { gorulen += it }))
            assertEquals(listOf(5, 10), gorulen.map { it.hazirSayfa })
            assertEquals(10, d.durum().hazirSayfa)
            gorulen.clear()
            assertEquals(AramaDizini.Sonuc.HAZIR, d.calis(parti = 5, ilerleme = { gorulen += it }))
            assertEquals(d.durum(), gorulen.last())
            assertEquals(AramaDizini.Durum(29, 29, 2, 2), gorulen.last())
        }
    }

    @Test fun saglamDizinButunlukDenetimindenGecer() {
        hazir().use { vt ->
            val d = AramaDizini(vt)
            d.calis()
            assertTrue(d.butunlukDenetle())
            assertEquals(29, fts(vt))
        }
    }

    @Test fun ftsTanimiSemaylaAyni() {
        assertTrue(KutuphaneSemasi.V1.lines().contains(AramaDizini.FTS_TANIMI))
    }

    @Test fun bosKutuphaneHazir() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            assertEquals(AramaDizini.Sonuc.HAZIR, AramaDizini(vt).calis())
            assertEquals(AramaDizini.Durum(0, 0, 0, 0), AramaDizini(vt).durum())
        }
    }
}
