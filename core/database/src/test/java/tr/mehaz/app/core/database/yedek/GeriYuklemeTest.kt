package tr.mehaz.app.core.database.yedek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.GecisYoneticisi
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaDizini
import tr.mehaz.app.core.database.kitap.Defter
import java.io.File

class GeriYuklemeTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun kitaplar(v: Veritabani, vararg kimlikler: String) {
        for (k in kimlikler) {
            v.calistir("INSERT INTO book(id,title,author,lang,source_sha256,added_at) VALUES(?,?,?,?,?,?)", k, "Kitap $k", "Müellif", "tr", "00", 1L)
            v.islem {
                for (i in 1..20) v.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES(?,?,?,?)", k, i - 1, i, """[["p","$k sayfa $i abdest namaz oruç"]]""")
            }
            v.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES(?,0,1,'Giriş',1)", k)
        }
    }

    private fun yeniVt(ad: String): Pair<File, Veritabani> {
        val f = File(klasor.root, "$ad/library.db")
        return f to KutuphaneSemasi.ac(f, File(klasor.root, "$ad-gecis"))
    }

    private fun kisisel(v: Veritabani) {
        v.calistir("UPDATE book SET category='cat-04', volume='1. cilt', archived_at=77 WHERE id='k1'")
        v.calistir("INSERT INTO position(book_id,page_no,updated_at) VALUES('k1',12,5),('k2',3,5)")
        v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b1','k1',4,5)")
        v.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h1','k1',2,0,0,5,2,'Kitap','not 1',1,5),('h2','k2',1,0,0,4,1,'k2 s','',1,6)")
        v.calistir("INSERT INTO pref(key,value) VALUES('fsTr','22')")
        Defter(v).pasajKaydet("k1", 7, "… abdest namaz …", listOf(2..7), listOf("abdest"), 9)
    }

    /** Yedek alır, açar (doğrular) ve hazırlar; uygulanacak veritabanı kopyası döner. */
    private fun yedekle(kaynak: File, kapsam: YedekKapsami, ad: String): Yedek.AcilmisYedek {
        val zip = File(klasor.root, "zip/$ad.zip")
        zip.parentFile.mkdirs()
        zip.outputStream().use { Yedek.yaz(kaynak, kapsam, """{"gorunum":{"tema":"koyu","cam":true}}""", "0.13.0", File(klasor.root, "calisma"), it) }
        return zip.inputStream().use { Yedek.ac(it, File(klasor.root, "acik-$ad")) }
    }

    private fun anlik(v: Veritabani): List<String> = listOf("book", "position", "bookmark", "highlight", "saved_passage", "pref").flatMap { t ->
        v.sorgu("SELECT * FROM $t ORDER BY 1, 2") { s -> "$t:" + (0 until 6).joinToString("|") { runCatching { s.metin(it) }.getOrDefault("") ?: "" } }
    }

    @Test fun tamYedekCihaziAynenGeriGetirir() {
        val (dosya, v) = yeniVt("cihaz")
        v.use {
            kitaplar(v, "k1", "k2")
            kisisel(v)
            AramaDizini(v).calis()
            val once = anlik(v)
            val sayfaOnce = v.tek("SELECT count(*) FROM page") { it.int(0) }
            val acik = yedekle(dosya, YedekKapsami.TAM, "tam")
            // Yedekten sonra değişiklikler: yeni kitap, silinen vurgu, değişen konum ve not.
            kitaplar(v, "k3")
            v.calistir("DELETE FROM highlight WHERE id='h2'")
            v.calistir("UPDATE position SET page_no=19 WHERE book_id='k1'")
            v.calistir("UPDATE highlight SET note='değişti' WHERE id='h1'")
            v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b9','k3',2,7)")

            val g = GeriYukleme(v)
            g.hazirla(acik.vt)
            val p = g.plan(acik.vt, YedekKapsami.TAM)
            assertEquals(listOf("Kitap k3"), p.gidecekKitaplar)
            assertEquals(GeriYukleme.Degisim(0, 0, 1), p.kitap)
            assertEquals(GeriYukleme.Degisim(1, 1, 0), p.vurgu)
            assertEquals(GeriYukleme.Degisim(0, 1, 0), p.konum)
            assertEquals(GeriYukleme.Degisim(0, 0, 1), p.yerImi)
            assertFalse(p.degisiklikYok)

            val onceki = File(klasor.root, "onceki/geri-yukleme-oncesi.db")
            val sonra = g.uygula(acik.vt, YedekKapsami.TAM, onceki)
            assertEquals(once, anlik(v))
            assertEquals(sayfaOnce, v.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(2, sonra.kitap)
            // Arama dizini yedekte yoktur, yeniden kurulur: tam ifade araması çalışır, dizin bütün.
            assertEquals(AramaDizini.Sonuc.HAZIR, AramaDizini(v).calis())
            assertEquals(40, v.tek("SELECT count(*) FROM page_fts WHERE page_fts MATCH ?", "\"abdest\"") { it.int(0) })
            assertTrue(AramaDizini(v).butunlukDenetle())
            assertTrue(AramaDizini(v).durum().hazir)
            // Değişmeden önceki hâlin kopyası alındı (k3 orada).
            Veritabani.ac(onceki, salt = true).use { o -> assertEquals(3, o.tek("SELECT count(*) FROM book") { it.int(0) }) }
            // Aynı yedeği yeniden uygulamak bir şey değiştirmez.
            assertTrue(g.plan(acik.vt, YedekKapsami.TAM).degisiklikYok)
        }
    }

    /** 4.2.0 (v22): eski sorular; cevaplı olan cevapsızın, yenisi eskinin yerine geçer. Aynı eser bağı kitap bilgisiyle gelir. */
    @Test fun eskiSorularBirlestirilir() {
        fun soru(v: Veritabani, k: String, body: String, z: Long) = v.calistir("INSERT INTO asked(key,scope,question,body,created_at) VALUES(?,'',?,?,?)", k, k, body, z)
        for (kapsam in YedekKapsami.entries) {
            val (dosyaA, a) = yeniVt("ea$kapsam")
            val acik = a.use {
                kitaplar(a, "k1", "k2")
                a.calistir("UPDATE book SET same_work='k2' WHERE id='k1'")
                soru(a, "yalnız yedekte", "[1]", 5); soru(a, "yedekte yeni", "[2]", 9); soru(a, "yedekte eski", "[3]", 1); soru(a, "yedekte cevapsız", "", 9); soru(a, "burada cevapsız", "[4]", 1)
                yedekle(dosyaA, kapsam, "eski$kapsam")
            }
            val (_, c) = yeniVt("ec$kapsam")
            c.use {
                kitaplar(c, "k1", "k2")
                soru(c, "yalnız burada", "[x]", 5); soru(c, "yedekte yeni", "[x]", 5); soru(c, "yedekte eski", "[x]", 5); soru(c, "yedekte cevapsız", "[x]", 5); soru(c, "burada cevapsız", "", 5)
                val g = GeriYukleme(c)
                g.hazirla(acik.vt)
                assertEquals(if (kapsam == YedekKapsami.TAM) GeriYukleme.Degisim(1, 4, 1) else GeriYukleme.Degisim(1, 2, 0), g.plan(acik.vt, kapsam).soru)
                g.uygula(acik.vt, kapsam, File(klasor.root, "onceki/e$kapsam.db"))
                val l = c.sorgu("SELECT key,body FROM asked ORDER BY key") { it.metin(0) to it.metin(1) }.toMap()
                if (kapsam == YedekKapsami.TAM) assertEquals(mapOf("yalnız yedekte" to "[1]", "yedekte yeni" to "[2]", "yedekte eski" to "[3]", "yedekte cevapsız" to "", "burada cevapsız" to "[4]"), l)
                else assertEquals(mapOf("yalnız burada" to "[x]", "yalnız yedekte" to "[1]", "yedekte yeni" to "[2]", "yedekte eski" to "[x]", "yedekte cevapsız" to "[x]", "burada cevapsız" to "[4]"), l)
                assertEquals("k2", c.tek("SELECT same_work FROM book WHERE id='k1'") { it.metin(0) })
                assertTrue(g.plan(acik.vt, kapsam).soru.let { it.eklenecek == 0 && it.degisecek == 0 })
            }
        }
    }

    @Test fun kisiselYedekBirlestirilir() {
        val (dosyaA, a) = yeniVt("a")
        val acik = a.use {
            kitaplar(a, "k1", "k2")
            kisisel(a)
            yedekle(dosyaA, YedekKapsami.KISISEL, "kisisel")
        }
        // Yeni cihaz: yalnız k1 eklenmiş, kendi vurgusu ve aynı yerde başka kimlikli yer imi var.
        val (_, c) = yeniVt("c")
        c.use {
            kitaplar(c, "k1")
            c.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h9','k1',3,0,0,5,3,'yerel','yerel not',1,8)")
            c.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b7','k1',4,8)")
            c.calistir("INSERT INTO pref(key,value) VALUES('fsTr','18')")
            val g = GeriYukleme(c)
            g.hazirla(acik.vt)
            val p = g.plan(acik.vt, YedekKapsami.KISISEL)
            assertEquals(GeriYukleme.Degisim(0, 1, 0), p.kitap) // ilim dalı, cilt ve arşiv
            assertEquals(GeriYukleme.Degisim(1, 0, 0), p.konum) // k2 kütüphanede yok, atlanır
            assertEquals(GeriYukleme.Degisim(0, 0, 0), p.yerImi) // aynı sayfada zaten var
            assertEquals(GeriYukleme.Degisim(2, 0, 0), p.vurgu)
            assertEquals(GeriYukleme.Degisim(1, 0, 0), p.pasaj)
            assertEquals(GeriYukleme.Degisim(0, 1, 0), p.ayar)
            assertEquals(listOf("Kitap k2"), p.eksikKitaplar)
            assertTrue(p.gidecekKitaplar.isEmpty())

            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/c.db"))
            assertEquals("cat-04", c.tek("SELECT category FROM book WHERE id='k1'") { it.metin(0) })
            assertEquals("1. cilt", c.tek("SELECT volume FROM book WHERE id='k1'") { it.metin(0) })
            assertEquals(77L, c.tek("SELECT archived_at FROM book WHERE id='k1'") { it.long(0) }) // arşiv durumu da gelir (Görev 4.5)
            assertEquals(listOf("h1", "h2", "h9"), c.sorgu("SELECT id FROM highlight ORDER BY id") { it.metin(0) })
            assertEquals("yerel not", c.tek("SELECT note FROM highlight WHERE id='h9'") { it.metin(0) }) // cihazdaki kaldı
            assertEquals(listOf("b7"), c.sorgu("SELECT id FROM bookmark") { it.metin(0) })
            assertEquals(listOf("k1" to 12), c.sorgu("SELECT book_id, page_no FROM position") { (it.metin(0) ?: "") to it.int(1) })
            assertEquals("22", c.tek("SELECT value FROM pref WHERE key='fsTr'") { it.metin(0) })
            assertEquals(20, c.tek("SELECT count(*) FROM page") { it.int(0) }) // kitap sayfalarına dokunulmadı
            assertEquals(1, Defter(c).pasajlar().size)
            // Cihazdaki not yedektekinden yeniyse eski yedek üzerine yazmaz; eskiyse yedekteki gelir (4.3.0, K106).
            c.calistir("UPDATE highlight SET note='cihazda', updated_at=50 WHERE id='h1'")
            assertEquals(GeriYukleme.Degisim(0, 0, 0), g.plan(acik.vt, YedekKapsami.KISISEL).vurgu)
            Veritabani.ac(acik.vt).use { y -> y.calistir("UPDATE highlight SET note='yedekte yeni', updated_at=60 WHERE id='h1'") }
            assertEquals(GeriYukleme.Degisim(0, 1, 0), g.plan(acik.vt, YedekKapsami.KISISEL).vurgu)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/c2.db"))
            assertEquals("yedekte yeni", c.tek("SELECT note FROM highlight WHERE id='h1'") { it.metin(0) })
            assertTrue(g.plan(acik.vt, YedekKapsami.KISISEL).degisiklikYok)
        }
    }

    /** 4.3.0 (K106): telefonda daha yeni olan son sayfa ve kitap bilgisi eski yedekle geri alınmaz. */
    @Test fun eskiYedekYeniKaydinUstuneYazilmaz() {
        val (dosyaA, a) = yeniVt("ya")
        val acik = a.use { kitaplar(a, "k1", "k2"); kisisel(a); yedekle(dosyaA, YedekKapsami.KISISEL, "yeni") }
        val (_, c) = yeniVt("yc")
        c.use {
            kitaplar(c, "k1", "k2")
            c.calistir("INSERT INTO position(book_id,page_no,updated_at) VALUES('k1',18,9),('k2',1,2)")
            tr.mehaz.app.core.database.kitap.Kitaplik(c).bilgiGuncelle("k1", tr.mehaz.app.core.database.kitap.KitapBilgisi("Yeni ad", "Müellif", "cat-02", null, dil = "ku"))
            val g = GeriYukleme(c)
            g.hazirla(acik.vt)
            val p = g.plan(acik.vt, YedekKapsami.KISISEL)
            assertEquals(GeriYukleme.Degisim(0, 0, 0), p.kitap)
            assertEquals(GeriYukleme.Degisim(0, 1, 0), p.konum)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/y.db"), p)
            assertEquals(listOf("k1" to 18, "k2" to 3), c.sorgu("SELECT book_id, page_no FROM position ORDER BY 1") { it.metin(0) to it.int(1) })
            assertEquals("Yeni ad", c.tek("SELECT title FROM book WHERE id='k1' AND kurdish=1 AND category='cat-02'") { it.metin(0) })
        }
    }

    /** 4.3.0 (K106): telefon değişince kitabın bilgisi, son sayfası ve başlıkları kitap eklenene kadar bekler, sonra yerine konur. */
    @Test fun telefondaOlmayanKitabinBilgisiBekler() {
        val sha = "c".repeat(64)
        val id = tr.mehaz.app.core.database.kitap.BelgeYazici.kimlik(sha)
        val icerik = tr.mehaz.app.core.database.kitap.BelgeMetni.md((1..5).joinToString("\n\n") { "# Bölüm $it\n\nuydurma metin $it" })
        val belge = tr.mehaz.app.core.database.kitap.BelgeKitabi("Dosya adı", null, "tr", null, false, "md", "Şamile 12", icerik, depoYolu = "Kitaplarim/Fıkıh/a.md")
        fun ekle(v: Veritabani) = tr.mehaz.app.core.database.kitap.BelgeYazici(v).yaz(belge, sha)
        val (dosyaA, a) = yeniVt("ta")
        val acik = a.use {
            assertEquals(tr.mehaz.app.core.database.kitap.KitapSonucu.Durum.EKLENDI, ekle(a).durum)
            val k = tr.mehaz.app.core.database.kitap.Kitaplik(a)
            k.bilgiGuncelle(id, tr.mehaz.app.core.database.kitap.KitapBilgisi("Benim adım", "Müellif", "cat-04", "2. cilt", dil = "ku"))
            assertTrue(k.konumKaydet(id, 1))
            a.calistir("INSERT INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) VALUES('u1',?,1,'Fasıl',1,0,1)", id)
            a.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b1',?,1,1)", id)
            yedekle(dosyaA, YedekKapsami.KISISEL, "bekleyen")
        }
        val (dosyaC, c) = yeniVt("tc")
        val ikinci = c.use {
            val g = GeriYukleme(c)
            g.hazirla(acik.vt)
            val p = g.plan(acik.vt, YedekKapsami.KISISEL)
            assertEquals(1, p.bekleyecek)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/t.db"), p)
            assertTrue(g.plan(acik.vt, YedekKapsami.KISISEL).degisiklikYok)
            val bekleyen = tr.mehaz.app.core.database.kitap.BekleyenKitaplar(c).liste().single()
            assertEquals(listOf("Benim adım", 12, "Kitaplarim/Fıkıh/a.md"), listOf(bekleyen.baslik, bekleyen.samile, bekleyen.depoYolu))
            // Kitap daha eklenmeden alınan yedekte de bekler.
            yedekle(dosyaC, YedekKapsami.KISISEL, "bekleyen2")
        }
        val (_, d) = yeniVt("td")
        d.use {
            val g = GeriYukleme(d)
            g.hazirla(ikinci.vt)
            g.uygula(ikinci.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/t2.db"))
            assertEquals("Benim adım", ekle(d).baslik)
            val k = tr.mehaz.app.core.database.kitap.Kitaplik(d).kitap(id)!!
            assertEquals(listOf("Benim adım", "Müellif", "cat-04", "2. cilt", "ku", 1), listOf(k.baslik, k.muellif, k.dal, k.cilt, k.dilKodu, k.konum))
            assertEquals("Fasıl", d.tek("SELECT title FROM toc_user WHERE book_id=?", id) { it.metin(0) })
            assertTrue(tr.mehaz.app.core.database.kitap.BekleyenKitaplar(d).liste().isEmpty())
            assertEquals(0, d.tek("SELECT count(*) FROM toc_wait") { it.int(0) })
        }
    }

    /** 3.0.0 (K76, denetçi): kullanıcının İçindekiler başlıkları deneme gösteriminde sayılır, kişiselde eklenir, tamda aynen gelir. */
    @Test fun etiketlerYedektenDoner() {
        val (dosyaA, a) = yeniVt("ea")
        val (acikK, acikT) = a.use {
            kitaplar(a, "k1", "k2")
            kisisel(a)
            Defter(a).etiketle(Defter.Tur.VURGU, "h1", listOf("namaz", "ders"), 1)
            Defter(a).etiketle(Defter.Tur.YER_IMI, "b1", listOf("namaz"), 1)
            yedekle(dosyaA, YedekKapsami.KISISEL, "ek") to yedekle(dosyaA, YedekKapsami.TAM, "et")
        }
        val (_, c) = yeniVt("ec")
        c.use {
            kitaplar(c, "k1")
            // Aynı sayfada cihazın kendi yer imi var: yedekteki yer imi ve etiketi gelmez. Cihazdaki etiket kalır.
            c.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b7','k1',4,8)")
            Defter(c).etiketle(Defter.Tur.YER_IMI, "b7", listOf("kendi"), 1)
            val g = GeriYukleme(c)
            g.hazirla(acikK.vt)
            val p = g.plan(acikK.vt, YedekKapsami.KISISEL)
            assertEquals(GeriYukleme.Degisim(2, 0, 0), p.etiket)
            g.uygula(acikK.vt, YedekKapsami.KISISEL, File(klasor.root, "e1.db"), p)
            assertEquals(listOf("namaz", "ders"), Defter(c).vurgular().first { it.id == "h1" }.etiketler)
            assertEquals(listOf("kendi"), Defter(c).yerImleri().single().etiketler)
            assertEquals(3, c.tek("SELECT count(*) FROM tag") { it.int(0) })
            assertTrue(g.plan(acikK.vt, YedekKapsami.KISISEL).etiket.bos)

            g.hazirla(acikT.vt)
            val t = g.plan(acikT.vt, YedekKapsami.TAM)
            assertEquals(GeriYukleme.Degisim(1, 0, 1), t.etiket)
            g.uygula(acikT.vt, YedekKapsami.TAM, File(klasor.root, "e2.db"), t)
            assertEquals(listOf("namaz"), Defter(c).yerImleri().single().etiketler)
            assertTrue(g.plan(acikT.vt, YedekKapsami.TAM).degisiklikYok)
        }
    }

    @Test fun kullaniciBasliklariYedektenDoner() {
        val (dosyaA, a) = yeniVt("ba")
        val (acikK, acikT) = a.use {
            kitaplar(a, "k1", "k2")
            a.calistir("INSERT INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) VALUES('u1','k1',5,'Fasıl',2,0,1)")
            a.calistir("INSERT INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) VALUES('u2','k2',1,'Giriş',1,1,1)")
            yedekle(dosyaA, YedekKapsami.KISISEL, "bk") to yedekle(dosyaA, YedekKapsami.TAM, "bt")
        }
        // Kişisel: yalnız başlıkları eksik cihaz; tek fark başlık olsa da geri yükleme yapılabilir.
        val (_, c) = yeniVt("bc")
        c.use {
            kitaplar(c, "k1")
            val g = GeriYukleme(c)
            g.hazirla(acikK.vt)
            val p = g.plan(acikK.vt, YedekKapsami.KISISEL)
            assertEquals(GeriYukleme.Degisim(1, 0, 0), p.baslik) // k2 kütüphanede yok
            assertFalse(p.degisiklikYok)
            g.uygula(acikK.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/bc.db"), p)
            assertEquals(listOf("u1"), c.sorgu("SELECT id FROM toc_user") { it.metin(0) })
            assertEquals(GeriYukleme.Degisim(0, 0, 0), g.plan(acikK.vt, YedekKapsami.KISISEL).baslik)
        }
        // Tam: cihazdaki fazla başlık silinecek, değişen yedektekine döner; deneme gösterimi bunu sayar.
        val (_, d) = yeniVt("bd")
        d.use {
            kitaplar(d, "k1", "k2")
            d.calistir("INSERT INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) VALUES('u1','k1',5,'Değişti',2,0,1)")
            d.calistir("INSERT INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) VALUES('u9','k1',7,'Yerel',1,0,1)")
            val g = GeriYukleme(d)
            g.hazirla(acikT.vt)
            val p = g.plan(acikT.vt, YedekKapsami.TAM)
            assertEquals(GeriYukleme.Degisim(1, 1, 1), p.baslik)
            g.uygula(acikT.vt, YedekKapsami.TAM, File(klasor.root, "onceki/bd.db"), p)
            assertEquals(listOf("u1" to "Fasıl", "u2" to "Giriş"), d.sorgu("SELECT id, title FROM toc_user ORDER BY id") { (it.metin(0) ?: "") to (it.metin(1) ?: "") })
        }
    }

    @Test fun eskiSemadakiYedekYukseltilipUygulanir() {
        val eski = File(klasor.root, "eski/library.db")
        Veritabani.ac(eski).use { v ->
            GecisYoneticisi.uygula(v, KutuphaneSemasi.GECISLER.take(3))
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k1','Kitap k1','tr','00',1)")
            v.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h1','k1',2,0,0,5,2,'Kitap','eski not',1,5)")
        }
        val acik = yedekle(eski, YedekKapsami.KISISEL, "eski")
        assertEquals(3, acik.manifest.sema)
        val (_, c) = yeniVt("c")
        c.use {
            kitaplar(c, "k1")
            val g = GeriYukleme(c)
            // Hazırlanmamış (eski şemadaki) yedek uygulanmaz.
            try {
                g.plan(acik.vt, YedekKapsami.KISISEL)
                fail()
            } catch (e: YedekHatasi) {
                assertTrue("hazırlanmadan" in e.message!!)
            }
            g.hazirla(acik.vt)
            assertEquals(GeriYukleme.Degisim(1, 0, 0), g.plan(acik.vt, YedekKapsami.KISISEL).vurgu)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/e.db"))
            assertEquals("eski not", c.tek("SELECT note FROM highlight") { it.metin(0) })
            // Yedek bağlantısı ayrıldı: ikinci bir bağlama yapılabilir.
            // (v8 geçişindeki ALTER TABLE "temp" şemasını da açar; o sayılmaz.)
            assertEquals(listOf("main"), c.sorgu("PRAGMA database_list") { it.metin(1) }.filter { it != "temp" })
        }
    }

    /** Denetim 1.24.0: v8 kişisel yedek, cihazda sonradan girilen baskı ve şerh bağını silmez; v9 yedekteki değer uygulanır. */
    @Test fun eskiYedekBaskiVeSerhBaginiSilmez() {
        val eski = File(klasor.root, "v8/library.db")
        Veritabani.ac(eski).use { v ->
            GecisYoneticisi.uygula(v, KutuphaneSemasi.GECISLER.take(8))
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,volume) VALUES('k1','Kitap k1','tr','00',1,'2. cilt')")
        }
        val acik = yedekle(eski, YedekKapsami.KISISEL, "v8")
        assertEquals(8, acik.manifest.sema)
        val (cf, c) = yeniVt("c9")
        c.use {
            kitaplar(c, "k1", "k2")
            c.calistir("UPDATE book SET edition='Beyrut 1994', commentary_of='k2' WHERE id='k1'")
            val g = GeriYukleme(c)
            g.hazirla(acik.vt)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/v8.db"))
            assertEquals("2. cilt", c.tek("SELECT volume FROM book WHERE id='k1'") { it.metin(0) })
            assertEquals("Beyrut 1994", c.tek("SELECT edition FROM book WHERE id='k1'") { it.metin(0) })
            assertEquals("k2", c.tek("SELECT commentary_of FROM book WHERE id='k1'") { it.metin(0) })
        }
        // v9 yedek: yedekteki (boş) değer uygulanır.
        val acik9 = yedekle(cf.also { Veritabani.ac(it).use { v -> v.calistir("UPDATE book SET edition='İstanbul 1985' WHERE id='k1'") } }, YedekKapsami.KISISEL, "v9")
        val (_, d) = yeniVt("d9")
        d.use {
            kitaplar(d, "k1", "k2")
            val g = GeriYukleme(d)
            g.hazirla(acik9.vt)
            g.uygula(acik9.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/v9.db"))
            assertEquals("İstanbul 1985", d.tek("SELECT edition FROM book WHERE id='k1'") { it.metin(0) })
            assertEquals("k2", d.tek("SELECT commentary_of FROM book WHERE id='k1'") { it.metin(0) })
        }
    }

    /** 3.0.0 (11.6): v11 yedek elle seçilmiş dili ("Karma") geri almaz; v12 yedekteki dil uygulanır. */
    @Test fun eskiYedekElleSecilenDiliSilmez() {
        val eski = File(klasor.root, "v11/library.db")
        Veritabani.ac(eski).use { v ->
            GecisYoneticisi.uygula(v, KutuphaneSemasi.GECISLER.take(11))
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k1','Kitap k1','tr','00',1)")
        }
        val acik = yedekle(eski, YedekKapsami.KISISEL, "v11")
        assertEquals(11, acik.manifest.sema)
        val (cf, c) = yeniVt("c12")
        c.use {
            kitaplar(c, "k1")
            c.calistir("UPDATE book SET lang='tr', lang_mixed=1 WHERE id='k1'")
            val g = GeriYukleme(c)
            g.hazirla(acik.vt)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/v11.db"))
            assertEquals(1, c.tek("SELECT lang_mixed FROM book WHERE id='k1'") { it.int(0) })
        }
        // v12 yedek: yedekteki dil uygulanır.
        val acik12 = yedekle(cf.also { Veritabani.ac(it).use { v -> v.calistir("UPDATE book SET lang='ar', lang_mixed=0 WHERE id='k1'") } }, YedekKapsami.KISISEL, "v12")
        val (_, d) = yeniVt("d12")
        d.use {
            kitaplar(d, "k1")
            val g = GeriYukleme(d)
            g.hazirla(acik12.vt)
            g.uygula(acik12.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/v12.db"))
            assertEquals("ar", d.tek("SELECT lang FROM book WHERE id='k1'") { it.metin(0) })
            assertEquals(0, d.tek("SELECT lang_mixed FROM book WHERE id='k1'") { it.int(0) })
        }
    }

    /** K73: v9 yedek v10 cihaza; dal aynıysa cihazdaki "otomatik" işareti kalır, farklıysa yedektekinden (v9'da 0) gelir. Belge kaynağı silinmez. */
    @Test fun v9YedekOtomatikDalIsaretiniVeKaynagiKorur() {
        val eski = File(klasor.root, "v9b/library.db")
        Veritabani.ac(eski).use { v ->
            GecisYoneticisi.uygula(v, KutuphaneSemasi.GECISLER.take(9))
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,category) VALUES('k1','Kitap k1','tr','00',1,'cat-02'),('k2','Kitap k2','tr','00',1,'cat-04')")
            // Tam yedekte her kitabın sayfası olmalı.
            v.calistir("""INSERT INTO page(book_id,idx,no,blocks) VALUES('k1',0,1,'[["p","uydurma"]]'),('k2',0,1,'[["p","uydurma"]]')""")
        }
        val acik = yedekle(eski, YedekKapsami.KISISEL, "v9b")
        assertEquals(9, acik.manifest.sema)
        val (_, c) = yeniVt("c10")
        c.use {
            kitaplar(c, "k1", "k2")
            c.calistir("UPDATE book SET category='cat-02', category_auto=1, source_kind='pdf', source_name='k1.pdf' WHERE id='k1'")
            c.calistir("UPDATE book SET category='cat-03', category_auto=1, source_kind='txt', source_name='k2.txt' WHERE id='k2'")
            val g = GeriYukleme(c)
            g.hazirla(acik.vt)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki/v9b.db"))
            assertEquals(listOf("cat-02" to 1, "cat-04" to 0), c.sorgu("SELECT category, category_auto FROM book ORDER BY id") { (it.metin(0) ?: "") to it.int(1) })
            assertEquals(listOf("pdf", "txt"), c.sorgu("SELECT source_kind FROM book ORDER BY id") { it.metin(0) ?: "" })
        }
        // Tam geri yükleme: v9 yedek yükseltilip aynen gelir; kaynak boş, işaret 0.
        val tamAcik = yedekle(eski, YedekKapsami.TAM, "v9tam")
        val (_, d) = yeniVt("d10")
        d.use {
            kitaplar(d, "k9")
            val g = GeriYukleme(d)
            g.hazirla(tamAcik.vt)
            g.uygula(tamAcik.vt, YedekKapsami.TAM, File(klasor.root, "onceki/v9tam.db"))
            assertEquals(listOf("k1", "k2"), d.sorgu("SELECT id FROM book ORDER BY id") { it.metin(0) ?: "" })
            assertEquals(2, d.tek("SELECT count(*) FROM book WHERE source_kind IS NULL AND category_auto=0") { it.int(0) })
        }
    }

    @Test fun kopyaAlinamazsaHicbirSeyDegismez() {
        val (dosya, v) = yeniVt("cihaz")
        v.use {
            kitaplar(v, "k1", "k2")
            kisisel(v)
            val acik = yedekle(dosya, YedekKapsami.TAM, "tam")
            v.calistir("DELETE FROM highlight")
            val g = GeriYukleme(v)
            g.hazirla(acik.vt)
            val onceki = File(klasor.root, "onceki/var.db").apply { parentFile.mkdirs(); writeText("eski kopya") }
            try {
                g.uygula(acik.vt, YedekKapsami.TAM, onceki)
                fail()
            } catch (e: YedekHatasi) {
                // kopya dosyası zaten var
            }
            assertEquals(0, v.tek("SELECT count(*) FROM highlight") { it.int(0) })
            assertEquals("eski kopya", onceki.readText())
        }
    }

    @Test fun tamUygulamaYaridaHataVerirseHicbirSeyDegismez() {
        val (dosya, v) = yeniVt("cihaz")
        v.use {
            kitaplar(v, "k1", "k2")
            kisisel(v)
            val a = yedekle(dosya, YedekKapsami.TAM, "fk")
            val g = GeriYukleme(v)
            g.hazirla(a.vt)
            // Yedek kopyasında kitabı olmayan bir son sayfa (yabancı anahtar ihlali).
            Veritabani.ac(a.vt).use { y ->
                y.calistir("PRAGMA foreign_keys=OFF")
                y.calistir("INSERT INTO position VALUES('yok',3,3)")
            }
            v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b2','k2',1,1)")
            val once = anlik(v)
            try {
                g.uygula(a.vt, YedekKapsami.TAM, File(klasor.root, "onceki/x.db"))
                fail("hata bekleniyordu")
            } catch (e: Exception) {
                // Yabancı anahtar hatası (SQLite) veya son denetim (YedekHatasi): ikisinde de işlem geri alınır.
                assertTrue(e is tr.mehaz.app.core.database.SqliteHatasi || e is YedekHatasi)
            }
            assertEquals(once, anlik(v))
            assertEquals(40, v.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(listOf("main"), v.sorgu("PRAGMA database_list") { it.metin(1) }.filter { it != "temp" })
            assertFalse(v.islemde)
        }
    }

    @Test fun denemeGosteriminden_sonraVeriDegisirseUygulanmaz() {
        val (dosya, v) = yeniVt("cihaz")
        v.use {
            kitaplar(v, "k1", "k2")
            kisisel(v)
            val a = yedekle(dosya, YedekKapsami.TAM, "degisti")
            val g = GeriYukleme(v)
            g.hazirla(a.vt)
            val gosterilen = g.plan(a.vt, YedekKapsami.TAM)
            assertTrue(gosterilen.degisiklikYok)
            // Kullanıcı deneme gösterimi açıkken okuyucuda yer imi ekledi.
            v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b9','k2',9,1)")
            val once = anlik(v)
            val onceki = File(klasor.root, "onceki/d.db")
            try {
                g.uygula(a.vt, YedekKapsami.TAM, onceki, onaylanan = gosterilen)
                fail("PlanDegisti bekleniyordu")
            } catch (e: GeriYukleme.PlanDegisti) {
                assertEquals(1, e.yeni.yerImi.silinecek)
            }
            assertEquals(once, anlik(v))
            assertFalse(onceki.exists())
            // Yeni planla onaylanınca uygulanır.
            val yeni = g.plan(a.vt, YedekKapsami.TAM)
            g.uygula(a.vt, YedekKapsami.TAM, onceki, onaylanan = yeni)
            assertEquals(0, v.tek("SELECT count(*) FROM bookmark WHERE id='b9'") { it.int(0) })
            assertTrue(onceki.exists())
        }
    }

    /** 3.0.3 (v13): düzeltilen ve kontrol edilen sayfalar Kişisel yedeğe girer; kitap varsa sayfaya ve aramaya işlenir, yoksa bekler. */
    @Test fun kisiselYedekSayfaDuzeltmesiniTasir() {
        val (dosya, v) = yeniVt("duzeltme")
        val acik = v.use {
            kitaplar(v, "k1", "k2")
            v.calistir("UPDATE page SET ocr=1, ocr_conf=60 WHERE no<=3")
            val d = tr.mehaz.app.core.database.kitap.SayfaDuzeltme(v) { 100 }
            d.kaydet("k1", 2, "misvak düzeltilmiş metin", kontrolEdildi = true)
            d.kaydet("k2", 3, null, kontrolEdildi = true)
            yedekle(dosya, YedekKapsami.KISISEL, "duzeltme")
        }
        assertEquals(2, acik.manifest.sayilar.duzeltme)
        val (_, h) = yeniVt("duzeltme-hedef")
        h.use {
            kitaplar(h, "k1")
            h.calistir("UPDATE page SET ocr=1 WHERE no<=3")
            AramaDizini(h).calis()
            val g = GeriYukleme(h)
            g.hazirla(acik.vt)
            val p = g.plan(acik.vt, YedekKapsami.KISISEL)
            assertEquals(GeriYukleme.Degisim(2, 0, 0), p.duzeltme)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki-d.db"), p)
            val d = tr.mehaz.app.core.database.kitap.SayfaDuzeltme(h)
            assertEquals("misvak düzeltilmiş metin", d.oku("k1", 2)!!.metin)
            assertEquals(2, d.oku("k1", 2)!!.ocr)
            assertEquals(1, h.tek("SELECT count(*) FROM page_fts WHERE page_fts MATCH '\"misvak\"'") { it.int(0) })
            // k2 kütüphanede yok: düzeltmesi saklanır.
            assertEquals(1, h.tek("SELECT count(*) FROM page_edit WHERE book_id='k2'") { it.int(0) })
            assertTrue(g.plan(acik.vt, YedekKapsami.KISISEL).duzeltme.bos)
            // Cihazdaki daha yeni düzeltmeyi eski yedek geri almaz.
            tr.mehaz.app.core.database.kitap.SayfaDuzeltme(h) { 200 }.kaydet("k1", 2, "daha yeni", kontrolEdildi = true)
            assertTrue(g.plan(acik.vt, YedekKapsami.KISISEL).duzeltme.bos)
            g.uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki-d2.db"))
            assertEquals("daha yeni", d.oku("k1", 2)!!.metin)
        }
    }
}
