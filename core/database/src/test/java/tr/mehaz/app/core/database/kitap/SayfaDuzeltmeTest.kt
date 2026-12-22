package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaDizini
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.SayfaMetni
import java.io.File

/** OCR sayfasının kontrolü ve düzeltilmesi (Paket B, K75). Yalnız uydurma metin. */
class SayfaDuzeltmeTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun vt(): Veritabani = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))

    private val ozet = "b".repeat(64)

    /** Üç sayfalık PDF kitabı: 1. sayfa dijital, 2. ve 3. sayfa OCR. */
    private fun kitap(surum: Int = BelgeMetni.PDF_METIN_SURUMU, ek: String = "") = BelgeKitabi(
        baslik = "Uydurma Taranmış", muellif = null, dil = "tr", dal = null, dalOtomatik = false,
        kaynakTuru = "pdf", kaynakAdi = "uydurma.pdf", metinSurumu = surum,
        icerik = BelgeMetni.pdf(BelgeMetni.PdfGirdisi(
            listOf(
                listOf(BelgeMetni.PdfSatiri("Dijital birinci sayfa metni$ek.")),
                listOf(BelgeMetni.PdfSatiri("Ocr ikinci sayfa yanlıs okundu$ek.")),
                listOf(BelgeMetni.PdfSatiri("Ocr üçüncü sayfa metni$ek.")),
            ),
            ocrGuveni = listOf(null, 71, 88),
        )).icerik,
    )

    @Test fun ocrSayfasiIsaretliYazilir() {
        vt().use { v ->
            val r = BelgeYazici(v).yaz(kitap(), ozet)
            assertEquals(listOf(0, 1, 1), v.sorgu("SELECT ocr FROM page WHERE book_id=? ORDER BY idx", r.id) { it.int(0) })
            assertEquals(listOf(null, 71, 88), v.sorgu("SELECT ocr_conf FROM page WHERE book_id=? ORDER BY idx", r.id) { it.intVeyaBos(0) })
            val d = SayfaDuzeltme(v)
            assertNull(d.oku(r.id, 1))
            val s = d.oku(r.id, 2)!!
            assertEquals("Ocr ikinci sayfa yanlıs okundu.", s.metin)
            assertEquals(1, s.ocr)
            assertEquals(71, s.guven)
        }
    }

    @Test fun kontrolEdildiMetinDegismedenYazilir() {
        vt().use { v ->
            val r = BelgeYazici(v).yaz(kitap(), ozet)
            val d = SayfaDuzeltme(v)
            assertEquals(SayfaDuzeltme.Sonuc.KAYDEDILDI, d.kaydet(r.id, 3, null, kontrolEdildi = true))
            assertEquals(2, d.oku(r.id, 3)!!.ocr)
            // Metin sürümü değişmez.
            assertEquals(BelgeMetni.PDF_METIN_SURUMU, v.tek("SELECT text_revision FROM book") { it.int(0) })
            assertEquals(SayfaDuzeltme.Sonuc.DEGISMEDI, d.kaydet(r.id, 3, "Ocr üçüncü sayfa metni.", kontrolEdildi = true))
            // Dijital sayfa düzeltilemez.
            assertEquals(SayfaDuzeltme.Sonuc.SAYFA_YOK, d.kaydet(r.id, 1, "x", false))
        }
    }

    @Test fun duzeltmeYeniSurumVeHedefliDizin() {
        vt().use { v ->
            val r = BelgeYazici(v).yaz(kitap(), ozet)
            assertEquals(AramaDizini.Sonuc.HAZIR, AramaDizini(v).calis())
            v.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,end,color,quote,text_revision,created_at) VALUES('h2',?,2,0,0,3,1,'Ocr',?,1)", r.id, BelgeMetni.PDF_METIN_SURUMU)
            v.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,end,color,quote,text_revision,created_at) VALUES('h3',?,3,0,0,3,1,'Ocr',?,1)", r.id, BelgeMetni.PDF_METIN_SURUMU)
            val d = SayfaDuzeltme(v, saat = { 77L })
            // Önce kontrol edilmiş olsun; düzeltme onayı kaldırır.
            d.kaydet(r.id, 2, null, true)
            assertEquals(SayfaDuzeltme.Sonuc.KAYDEDILDI, d.kaydet(r.id, 2, "## Başlık\n\nOcr ikinci sayfa doğru okundu.\nikinci satır", kontrolEdildi = false))
            val surum = BelgeMetni.PDF_METIN_SURUMU
            // Kitabın metin (dönüştürücü) sürümü değişmez.
            assertEquals(surum, v.tek("SELECT text_revision FROM book") { it.int(0) })
            val s = d.oku(r.id, 2)!!
            assertEquals(1, s.ocr)
            assertTrue(s.duzeltildi)
            assertEquals("## Başlık\n\nOcr ikinci sayfa doğru okundu. ikinci satır", s.metin)
            assertEquals(77L, v.tek("SELECT edited_at FROM page WHERE book_id=? AND no=2", r.id) { it.long(0) })
            // Düzeltilen sayfanın vurgusu bir önceki sürüme düşer ("metin değişti"); öbür sayfanınki aynen kalır.
            assertEquals(surum - 1, v.tek("SELECT text_revision FROM highlight WHERE id='h2'") { it.int(0) })
            assertEquals(surum, v.tek("SELECT text_revision FROM highlight WHERE id='h3'") { it.int(0) })
            // Dizin yeniden kurulmaz: aynı sürümle geçerli, yalnız bu sayfa güncel.
            assertEquals(surum, v.tek("SELECT text_revision FROM search_index") { it.int(0) })
            assertEquals(1, v.tek("SELECT done FROM search_index") { it.int(0) })
            val fts = v.tek("SELECT text FROM page_fts WHERE rowid=(SELECT id FROM page WHERE book_id=? AND no=2)", r.id) { it.metin(0) }!!
            assertTrue(fts, fts.contains("dogru") || fts.contains("doğru"))
            assertEquals(3, v.tek("SELECT count(*) FROM page_fts") { it.int(0) })
            assertTrue(AramaDizini(v).durum().hazir)
            // Arama sonucu OCR durumunu taşır (ekranda "OCR – kontrol edilmedi"); dijital sayfada 0.
            val q = tr.mehaz.app.core.database.arama.LafizSorgusu.olustur("sayfa", AramaNormu.Kip.TUM_KELIMELER)!!
            val bulgular = tr.mehaz.app.core.database.arama.LafizArama(v).bulgular(q, r.id, -1, 10)
            assertEquals(listOf(1 to 0, 2 to 1, 3 to 1), bulgular.map { it.sayfaNo to it.ocr })
            // Boş metin kaydedilmez.
            assertEquals(SayfaDuzeltme.Sonuc.BOS_METIN, d.kaydet(r.id, 2, "  \n\n ", false))
        }
    }

    @Test fun yenilemeDuzeltilenVeKontrolEdilenSayfayiKorur() {
        vt().use { v ->
            val r = BelgeYazici(v).yaz(kitap(surum = 2), ozet)
            val d = SayfaDuzeltme(v, saat = { 5L })
            d.kaydet(r.id, 2, "Kullanıcının düzelttiği metin.", false)
            d.kaydet(r.id, 3, null, true)
            val y = BelgeYazici(v).yaz(kitap(surum = BelgeMetni.PDF_METIN_SURUMU, ek = " yeni"), ozet)
            assertEquals(KitapSonucu.Durum.YENILENDI, y.durum)
            fun metin(no: Int) = SayfaMetni.cikar(v.tek("SELECT blocks FROM page WHERE book_id=? AND no=?", r.id, no) { it.metin(0) }!!)
            assertEquals("Dijital birinci sayfa metni yeni.", metin(1))
            assertEquals("Kullanıcının düzelttiği metin.", metin(2))
            assertEquals("Ocr üçüncü sayfa metni.", metin(3))
            assertEquals(listOf(0, 1, 2), v.sorgu("SELECT ocr FROM page WHERE book_id=? ORDER BY idx", r.id) { it.int(0) })
            assertEquals(5L, v.tek("SELECT edited_at FROM page WHERE book_id=? AND no=2", r.id) { it.long(0) })
        }
    }

    @Test fun metinBlokDonusumu() {
        val b = SayfaDuzeltme.bloklar("# Bir\n\nParagraf satırı\ndevamı\n\n\n### Üç\n\n[okunamayan yazı · OCR bekliyor] sonra")
        assertEquals(listOf(listOf("h1", "Bir"), listOf("p", "Paragraf satırı devamı"), listOf("h3", "Üç"), listOf("p", BelgeMetni.OKUNAMADI_ISARETI + " sonra")), b)
        val geri = SayfaDuzeltme.duzeltmeMetni(tr.mehaz.app.core.database.MiniJson.yaz(b))
        assertEquals("# Bir\n\nParagraf satırı devamı\n\n### Üç\n\n[okunamayan yazı · OCR bekliyor] sonra", geri)
    }

    /** 3.0.3: kitap silinip aynı dosyadan yeniden eklenince düzeltme ve kontrol geri gelir; istenirse onlar da silinir. */
    @Test fun duzeltmeKitapSilinipEklenincGeriGelir() {
        vt().use { v ->
            val id = BelgeYazici(v).yaz(kitap(), ozet).id
            val d = SayfaDuzeltme(v)
            d.kaydet(id, 2, "Ocr ikinci sayfa düzeltildi.", kontrolEdildi = true)
            assertEquals(1, KitapSilme(v).ozet(id)!!.duzeltme)
            KitapSilme(v).sil(id, kisiselDeSil = false)
            BelgeYazici(v).yaz(kitap(), ozet)
            assertEquals("Ocr ikinci sayfa düzeltildi.", d.oku(id, 2)!!.metin)
            assertEquals(2, d.oku(id, 2)!!.ocr)
            assertEquals(1, d.oku(id, 3)!!.ocr)
            KitapSilme(v).sil(id, kisiselDeSil = true)
            BelgeYazici(v).yaz(kitap(), ozet)
            assertEquals("Ocr ikinci sayfa yanlıs okundu.", d.oku(id, 2)!!.metin)
        }
    }

    @Test fun kontrolIlerlemesiVeSiradaki() {
        vt().use { v ->
            val id = BelgeYazici(v).yaz(kitap(), ozet).id
            val d = SayfaDuzeltme(v)
            assertEquals(SayfaDuzeltme.Ilerleme(2, 0), d.ilerleme(id))
            assertEquals(2, d.siradakiKontrolsuz(id, 3, SayfaDuzeltme.Sira.GUVEN))
            assertEquals(2, d.siradakiKontrolsuz(id, 3, SayfaDuzeltme.Sira.SAYFA)) // sona gelince baştan
            assertEquals(3, d.siradakiKontrolsuz(id, 2, SayfaDuzeltme.Sira.SAYFA))
            d.kaydet(id, 2, null, kontrolEdildi = true)
            assertEquals(SayfaDuzeltme.Ilerleme(2, 1), d.ilerleme(id))
            assertNull(d.siradakiKontrolsuz(id, 3, SayfaDuzeltme.Sira.GUVEN))
            val k = Kitaplik(v).kitap(id)!!
            assertEquals(2 to 1, k.ocrSayfa to k.kontrolSayfa)
            // İşaret kaldırılınca saklanan kayıt da kalkar.
            d.kaydet(id, 2, null, kontrolEdildi = false)
            assertEquals(0, v.tek("SELECT count(*) FROM page_edit") { it.int(0) })
        }
    }

    /** 3.0.3: "Atla" ile en şüpheliden başlayan sırada bütün sayfalar gezilir, iki sayfa arasında kalınmaz. */
    @Test fun guvenSirasiButunSayfalariGezer() {
        vt().use { v ->
            val id = BelgeYazici(v).yaz(kitap(), ozet).id
            v.calistir("INSERT INTO page(book_id,idx,no,blocks,ocr,ocr_conf) VALUES(?,3,4,'[]',1,NULL),(?,4,5,'[]',1,71)", id, id)
            val d = SayfaDuzeltme(v)
            var no = -5
            val gezilen = (1..5).map { no = d.siradakiKontrolsuz(id, no, SayfaDuzeltme.Sira.GUVEN)!!; no }
            assertEquals(listOf(4, 2, 5, 3, 4), gezilen)
        }
    }

    @Test fun metinOlarakDisaAktarma() {
        vt().use { v ->
            val id = BelgeYazici(v).yaz(kitap(), ozet).id
            SayfaDuzeltme(v).kaydet(id, 2, "Düzeltilmiş ikinci sayfa.", kontrolEdildi = true)
            val sb = StringBuilder()
            assertEquals(3, KitapMetni.yaz(v, id, sb))
            assertEquals(
                "Uydurma Taranmış\n1 sayfa OCR ile okundu ve özgün sayfayla kontrol edilmedi; bu sayfalarda yazıyor.\n" +
                    "\n[s. 1]\n\nDijital birinci sayfa metni.\n\n[s. 2]\n\nDüzeltilmiş ikinci sayfa.\n\n[s. 3 · OCR – kontrol edilmedi]\n\nOcr üçüncü sayfa metni.\n",
                sb.toString(),
            )
            assertNull(KitapMetni.yaz(v, "yok", StringBuilder()))
        }
    }
}
