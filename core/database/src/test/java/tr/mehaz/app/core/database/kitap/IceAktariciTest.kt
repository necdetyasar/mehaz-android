package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

class IceAktariciTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun vt(): Veritabani = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))

    private fun ozet(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }

    private val uc = listOf(
        UydurmaKutuphane.Kitap(id = "bir", baslik = "Birinci", nums = (1..120).toList(), ch = 40, ns = listOf(120)),
        UydurmaKutuphane.Kitap(id = "iki", baslik = "İkinci", nums = (560..574).toList(), ch = 4, lang = "ar"),
        UydurmaKutuphane.Kitap(id = "uc", baslik = "Üçüncü", nums = listOf(1, 2, 3), ch = 1),
    )

    private fun dosya(kitaplar: List<UydurmaKutuphane.Kitap>): File =
        klasor.newFile().also { it.writeText(UydurmaKutuphane.html(kitaplar)) }

    @Test fun kitaplarSayfalarVeIcindekilerEklenir() {
        val f = dosya(uc)
        vt().use { v ->
            val ilerlemeler = ArrayList<IceAktarmaIlerlemesi>()
            val r = IceAktarici(v, saat = { 1000L }).aktar(f, ozet(f)) { ilerlemeler += it }
            assertEquals(3, r.eklenenKitap)
            assertEquals(138, r.eklenenSayfa)
            assertEquals(listOf(120, 15, 3), r.kitaplar.map { it.sayfaSayisi })
            assertFalse(r.iptalEdildi)
            val kitaplar = v.sorgu("SELECT b.title, (SELECT count(*) FROM page p WHERE p.book_id=b.id) FROM book b ORDER BY b.added_at, b.rowid") { it.metin(0) to it.int(1) }
            assertEquals(listOf("Birinci" to 120, "İkinci" to 15, "Üçüncü" to 3), kitaplar)
            assertEquals(0, v.tek("SELECT searchable FROM page WHERE book_id='bir' AND no=120") { it.int(0) })
            assertEquals(560, v.tek("SELECT no FROM page WHERE book_id='iki' AND idx=0") { it.int(0) })
            assertEquals("ar", v.tek("SELECT lang FROM book WHERE id='iki'") { it.metin(0) })
            assertEquals(ozet(f), v.tek("SELECT source_sha256 FROM book WHERE id='uc'") { it.metin(0) })
            assertEquals(3, v.tek("SELECT count(*) FROM toc") { it.int(0) })
            assertEquals("""[["p","Uydurma sayfa 7"]]""", v.tek("SELECT blocks FROM page WHERE book_id='bir' AND no=7") { it.metin(0) })
            assertTrue(ilerlemeler.isNotEmpty())
            assertEquals(138, ilerlemeler.last().toplamSayfa)
        }
    }

    @Test fun ayniDosyaIkinciKezKopyaUretmezNotlarKalir() {
        val f = dosya(uc)
        vt().use { v ->
            IceAktarici(v).aktar(f, ozet(f))
            v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('y1','bir',5,1)")
            val r = IceAktarici(v).aktar(f, ozet(f))
            assertEquals(0, r.eklenenKitap)
            assertTrue(r.kitaplar.all { it.durum == KitapSonucu.Durum.ZATEN_VAR })
            assertEquals(3, v.tek("SELECT count(*) FROM book") { it.int(0) })
            assertEquals(138, v.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(1, v.tek("SELECT count(*) FROM bookmark") { it.int(0) })
        }
    }

    @Test fun baskaDosyadakiAyniKitapUzerineYazilmaz() {
        val f1 = dosya(uc)
        val f2 = dosya(listOf(UydurmaKutuphane.Kitap(id = "bir", baslik = "Birinci (yeni)", nums = (1..5).toList(), ch = 5)))
        vt().use { v ->
            IceAktarici(v).aktar(f1, ozet(f1))
            val r = IceAktarici(v).aktar(f2, ozet(f2))
            assertEquals(KitapSonucu.Durum.ATLANDI, r.kitaplar.single().durum)
            assertEquals("Birinci", v.tek("SELECT title FROM book WHERE id='bir'") { it.metin(0) })
            assertEquals(120, v.tek("SELECT count(*) FROM page WHERE book_id='bir'") { it.int(0) })
        }
    }

    @Test fun bozukKitapGeriAlinirDigerleriEklenir() {
        val html = UydurmaKutuphane.html(uc).replace(Regex("""<script type="text/plain" id="d-iki-2">[^<]*</script>"""), "")
        val f = klasor.newFile().also { it.writeText(html) }
        vt().use { v ->
            val r = IceAktarici(v).aktar(f, ozet(f))
            assertEquals(listOf(KitapSonucu.Durum.EKLENDI, KitapSonucu.Durum.HATA, KitapSonucu.Durum.EKLENDI), r.kitaplar.map { it.durum })
            assertTrue(r.kitaplar[1].aciklama!!.contains("parçası dosyada yok"))
            assertEquals(0, v.tek("SELECT count(*) FROM page WHERE book_id='iki'") { it.int(0) })
            assertEquals(0, v.tek("SELECT count(*) FROM book WHERE id='iki'") { it.int(0) })
            assertEquals(123, v.tek("SELECT count(*) FROM page") { it.int(0) })
        }
    }

    @Test fun iptaldeYarimKitapGeriAlinirTamamlananKalir() {
        val f = dosya(uc)
        vt().use { v ->
            var iptal = false
            val r = IceAktarici(v).aktar(f, ozet(f), iptalMi = { iptal }) { i ->
                if (i.kitapSirasi == 2 && i.islenenSayfa > 120) iptal = true
                if (i.kitapSirasi == 2) iptal = true
            }
            assertTrue(r.iptalEdildi)
            assertEquals(listOf(KitapSonucu.Durum.EKLENDI, KitapSonucu.Durum.IPTAL, KitapSonucu.Durum.IPTAL), r.kitaplar.map { it.durum })
            assertEquals(listOf("bir"), v.sorgu("SELECT id FROM book") { it.metin(0) })
            assertEquals(120, v.tek("SELECT count(*) FROM page") { it.int(0) })
            assertFalse(v.islemde)
            // Sonra aynı dosya yeniden: eksik kitaplar eklenir, ilki kopyalanmaz.
            val r2 = IceAktarici(v).aktar(f, ozet(f))
            assertEquals(listOf(KitapSonucu.Durum.ZATEN_VAR, KitapSonucu.Durum.EKLENDI, KitapSonucu.Durum.EKLENDI), r2.kitaplar.map { it.durum })
            assertEquals(138, v.tek("SELECT count(*) FROM page") { it.int(0) })
        }
    }

    @Test fun zararliHtmlTemizlenerekSaklanir() {
        val k = UydurmaKutuphane.Kitap(id = "h", baslik = "H", nums = listOf(1), ch = 1, sayfa = {
            listOf(listOf("H", "<p>a<img src=x onerror=\"alert(1)\"></p>"), listOf("F", "<ol><li><a href=\"javascript:x\">d</a></li></ol>"))
        })
        val f = dosya(listOf(k))
        vt().use { v ->
            val r = IceAktarici(v).aktar(f, ozet(f))
            assertEquals(3, r.temizlenenOge)
            assertEquals(
                """[["H","<p>a<img></p>"],["F","<ol><li><a>d</a></li></ol>"]]""",
                v.tek("SELECT blocks FROM page") { it.metin(0) },
            )
        }
    }

    @Test fun kopyalaVeOzetleDogruVeIptaldeDosyaKalmaz() {
        val veri = ByteArray(5 * 1024 * 1024) { (it % 251).toByte() }
        val hedef = File(klasor.root, "kopya/k.html")
        val o = IceAktarici.kopyalaVeOzetle(ByteArrayInputStream(veri), hedef)
        assertEquals(MessageDigest.getInstance("SHA-256").digest(veri).joinToString("") { "%02x".format(it) }, o)
        assertTrue(hedef.readBytes().contentEquals(veri))
        val h2 = File(klasor.root, "kopya/k2.html")
        try {
            IceAktarici.kopyalaVeOzetle(ByteArrayInputStream(veri), h2, iptalMi = { true })
            fail()
        } catch (e: IptalEdildi) {
            assertFalse(h2.exists())
        }
    }

    @Test fun kutuphaneDegilseHata() {
        val f = klasor.newFile().also { it.writeText("<html>başka bir dosya</html>") }
        vt().use { v ->
            try {
                IceAktarici(v).aktar(f, ozet(f))
                fail()
            } catch (e: KitapDosyasiHatasi) {
                assertTrue(e.message!!.contains("Me'haz kütüphanesi değil"))
            }
            assertEquals(0, v.tek("SELECT count(*) FROM book") { it.int(0) })
        }
    }
}
