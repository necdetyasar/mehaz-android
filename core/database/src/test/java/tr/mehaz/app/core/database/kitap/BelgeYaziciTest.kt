package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.SayfaMetni
import java.io.File

/** Eklenen belgenin veritabanına yazılması (K73). Yalnız uydurma metin. */
class BelgeYaziciTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun vt(): Veritabani = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))

    private val ozet = "a".repeat(64)

    private fun kitap(dal: String? = "cat-02", oto: Boolean = true) = BelgeKitabi(
        baslik = "Uydurma Tefsir", muellif = "Uydurma Müellif", dil = "tr", dal = dal, dalOtomatik = oto,
        kaynakTuru = "md", kaynakAdi = "uydurma.md",
        icerik = BelgeMetni.md("# Giriş\n\nUydurma paragraf.\n\n# İkinci\n\n" + "kelime ".repeat(500)),
    )

    @Test fun kitapSayfalarVeIcindekilerYazilir() {
        vt().use { v ->
            val r = BelgeYazici(v, saat = { 5L }).yaz(kitap(), ozet)
            assertEquals(KitapSonucu.Durum.EKLENDI, r.durum)
            assertEquals("b-" + "a".repeat(24), r.id)
            val k = Kitaplik(v).kitap(r.id)!!
            assertEquals("Uydurma Tefsir", k.baslik)
            assertEquals("Uydurma Müellif", k.muellif)
            assertEquals("cat-02", k.dal)
            assertTrue(k.dalOtomatik)
            assertEquals("md", k.kaynakTuru)
            assertEquals(r.sayfaSayisi, k.sayfaSayisi)
            assertEquals(2, v.tek("SELECT count(*) FROM toc WHERE book_id=?", r.id) { it.int(0) })
            val bloklar = v.tek("SELECT blocks FROM page WHERE book_id=? AND idx=0", r.id) { it.metin(0) }!!
            assertTrue(SayfaMetni.cikar(bloklar).contains("Uydurma paragraf."))
            assertEquals("uydurma.md", v.tek("SELECT source_name FROM book") { it.metin(0) })
        }
    }

    @Test fun pdfSayfaEtiketiSayfaBasligiOlarakYazilir() {
        vt().use { v ->
            val ic = BelgeMetni.pdf(BelgeMetni.PdfGirdisi(
                listOf(listOf(BelgeMetni.PdfSatiri("Uydurma birinci sayfa.")), listOf(BelgeMetni.PdfSatiri("Uydurma ikinci sayfa."))),
                etiketler = listOf("vii", "1"),
            )).icerik
            val r = BelgeYazici(v, saat = { 5L }).yaz(kitap().copy(kaynakTuru = "pdf", icerik = ic), ozet)
            assertEquals(listOf("s. vii", "s. 1"), v.sorgu("SELECT title FROM page WHERE book_id=? ORDER BY idx", r.id) { it.metin(0) })
        }
    }

    @Test fun eskiPdfYerindeYenilenirKullaniciVerisiKalir() {
        vt().use { v ->
            fun pdf(metin: String, surum: Int) = kitap().copy(
                kaynakTuru = "pdf", metinSurumu = surum,
                icerik = BelgeMetni.pdf(BelgeMetni.PdfGirdisi((1..3).map { listOf(BelgeMetni.PdfSatiri("$metin sayfa $it.")) })).icerik,
            )
            val ilk = BelgeYazici(v, saat = { 5L }).yaz(pdf("Bozuk eski", 1), ozet)
            assertEquals(KitapSonucu.Durum.EKLENDI, ilk.durum)
            // Kullanıcı kitabın adını değiştirmiş, yer imi ve vurgu eklemiş, arama dizini kurulmuş.
            v.calistir("UPDATE book SET title='Kullanıcının adı' WHERE id=?", ilk.id)
            v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('y1',?,2,1)", ilk.id)
            v.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,end,color,quote,text_revision,created_at) VALUES('v1',?,1,0,0,5,1,'Bozuk',1,1)", ilk.id)
            v.calistir("INSERT INTO page_fts(rowid,text) SELECT id, 'eski dizin' FROM page WHERE book_id=?", ilk.id)
            v.calistir("INSERT INTO search_index(book_id,text_revision,norm_version,total_pages,done,updated_at) VALUES(?,1,1,3,1,1)", ilk.id)

            val r = BelgeYazici(v, saat = { 9L }).yaz(pdf("Düzgün yeni", BelgeMetni.PDF_METIN_SURUMU), ozet)
            assertEquals(KitapSonucu.Durum.YENILENDI, r.durum)
            assertEquals(ilk.id, r.id)
            assertEquals("Kullanıcının adı", r.baslik)
            assertEquals(1, v.tek("SELECT count(*) FROM book") { it.int(0) })
            assertEquals(BelgeMetni.PDF_METIN_SURUMU, v.tek("SELECT text_revision FROM book WHERE id=?", r.id) { it.int(0) })
            val bloklar = v.tek("SELECT blocks FROM page WHERE book_id=? AND idx=0", r.id) { it.metin(0) }!!
            assertTrue(SayfaMetni.cikar(bloklar).contains("Düzgün yeni sayfa 1."))
            assertEquals(3, v.tek("SELECT count(*) FROM page WHERE book_id=?", r.id) { it.int(0) })
            assertEquals(1, v.tek("SELECT count(*) FROM bookmark") { it.int(0) })
            assertEquals(1, v.tek("SELECT count(*) FROM highlight") { it.int(0) })
            // Eski dizin artığı kalmaz; dizin yeni sürümle baştan kurulur.
            assertEquals(0, v.tek("SELECT count(*) FROM page_fts") { it.int(0) })
            assertEquals(0, v.tek("SELECT count(*) FROM search_index") { it.int(0) })
            // Aynı sürümle bir daha eklenirse yenilenmez.
            assertEquals(KitapSonucu.Durum.ZATEN_VAR, BelgeYazici(v).yaz(pdf("Düzgün yeni", BelgeMetni.PDF_METIN_SURUMU), ozet).durum)
        }
    }

    @Test fun ayniDosyaIkinciKezEklenmez() {
        vt().use { v ->
            BelgeYazici(v).yaz(kitap(), ozet)
            val ikinci = BelgeYazici(v).yaz(kitap().copy(baslik = "Başka ad"), ozet)
            assertEquals(KitapSonucu.Durum.ZATEN_VAR, ikinci.durum)
            assertEquals(1, v.tek("SELECT count(*) FROM book") { it.int(0) })
        }
    }

    @Test fun iptaldeHicbirSeyKalmaz() {
        vt().use { v ->
            var sayac = 0
            try {
                BelgeYazici(v).yaz(kitap(), ozet, iptalMi = { ++sayac > 1 })
                fail("iptal edilmeliydi")
            } catch (e: IptalEdildi) {
                // beklenen
            }
            assertEquals(0, v.tek("SELECT count(*) FROM book") { it.int(0) })
            assertEquals(0, v.tek("SELECT count(*) FROM page") { it.int(0) })
        }
    }

    @Test fun kullaniciKaydedinceOtomatikIsaretKalkar() {
        vt().use { v ->
            val r = BelgeYazici(v).yaz(kitap(), ozet)
            val kl = Kitaplik(v)
            kl.bilgiGuncelle(r.id, KitapBilgisi("Uydurma Tefsir", null, "cat-02-01", null))
            assertEquals(false, kl.kitap(r.id)!!.dalOtomatik)
        }
    }

    @Test fun dalYoksaOtomatikIsaretiYok() {
        vt().use { v ->
            val r = BelgeYazici(v).yaz(kitap(dal = null, oto = true), ozet)
            assertEquals(false, Kitaplik(v).kitap(r.id)!!.dalOtomatik)
        }
    }

    @Test fun bosBelgeReddedilir() {
        vt().use { v ->
            try {
                BelgeYazici(v).yaz(kitap().copy(icerik = BelgeIcerigi(emptyList(), emptyList())), ozet)
                fail("reddedilmeliydi")
            } catch (e: KitapDosyasiHatasi) {
                assertEquals(0, v.tek("SELECT count(*) FROM book") { it.int(0) })
            }
        }
    }
}
