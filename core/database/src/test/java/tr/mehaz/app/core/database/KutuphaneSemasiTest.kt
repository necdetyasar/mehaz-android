package tr.mehaz.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class KutuphaneSemasiTest {
    @get:Rule val klasor = TemporaryFolder()

    @Test fun semaBelgeyleBirebirAyni() {
        val belge = File(System.getProperty("mehaz.semalar"), "v1-reader.sql").readText()
        assertEquals(belge, KutuphaneSemasi.V1)
        val belge2 = File(System.getProperty("mehaz.semalar"), "v2-kitap-bilgisi.sql").readText()
        assertEquals(belge2, KutuphaneSemasi.V2)
        val belge3 = File(System.getProperty("mehaz.semalar"), "v3-arama-dizini.sql").readText()
        assertEquals(belge3, KutuphaneSemasi.V3)
        val belge4 = File(System.getProperty("mehaz.semalar"), "v4-pasaj.sql").readText()
        assertEquals(belge4, KutuphaneSemasi.V4)
        val belge5 = File(System.getProperty("mehaz.semalar"), "v5-arsiv.sql").readText()
        assertEquals(belge5, KutuphaneSemasi.V5)
        val belge6 = File(System.getProperty("mehaz.semalar"), "v6-anlam-dizini.sql").readText()
        assertEquals(belge6, KutuphaneSemasi.V6)
        val belge7 = File(System.getProperty("mehaz.semalar"), "v7-sohbet.sql").readText()
        assertEquals(belge7, KutuphaneSemasi.V7)
        val belge8 = File(System.getProperty("mehaz.semalar"), "v8-sohbet-ayn.sql").readText()
        assertEquals(belge8, KutuphaneSemasi.V8)
        val belge9 = File(System.getProperty("mehaz.semalar"), "v9-kunye-serh.sql").readText()
        assertEquals(belge9, KutuphaneSemasi.V9)
        val belge10 = File(System.getProperty("mehaz.semalar"), "v10-belge-kaynagi.sql").readText()
        assertEquals(belge10, KutuphaneSemasi.V10)
        val belge11 = File(System.getProperty("mehaz.semalar"), "v11-ocr.sql").readText()
        assertEquals(belge11, KutuphaneSemasi.V11)
        val belge12 = File(System.getProperty("mehaz.semalar"), "v12-kullanici-basligi.sql").readText()
        assertEquals(belge12, KutuphaneSemasi.V12)
        val belge13 = File(System.getProperty("mehaz.semalar"), "v13-sayfa-duzeltmesi.sql").readText()
        assertEquals(belge13, KutuphaneSemasi.V13)
        val belge14 = File(System.getProperty("mehaz.semalar"), "v14-anlam-dili.sql").readText()
        assertEquals(belge14, KutuphaneSemasi.V14)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v15-hafiza.sql").readText(), KutuphaneSemasi.V15)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v16-ezber.sql").readText(), KutuphaneSemasi.V16)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v17-hatirlama-ders.sql").readText(), KutuphaneSemasi.V17)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v18-etiket.sql").readText(), KutuphaneSemasi.V18)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v19-buyuk-kutuphane.sql").readText(), KutuphaneSemasi.V19)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v20-uc-kip.sql").readText(), KutuphaneSemasi.V20)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v21-hazirlik.sql").readText(), KutuphaneSemasi.V21)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v22-eski-sorular.sql").readText(), KutuphaneSemasi.V22)
        assertEquals(File(System.getProperty("mehaz.semalar"), "v23-kurtce-bekleyenler.sql").readText(), KutuphaneSemasi.V23)
    }

    /** 4.0.1 veritabanı (v20): önce yedek; kitap, not ve kırık mana kalır, anlam dizini ve akıcı tercüme gider. */
    @Test fun v20denV21eAnlamGiderHazirlikGelir() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(20))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            vt.calistir("INSERT INTO page(id,book_id,idx,no,blocks,searchable) VALUES(7,'k',0,1,'[[\"p\",\"su\"]]',1)")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('v','k',1,0,0,2,1,'su','not',1,1)")
            vt.calistir("INSERT INTO sem_gen(id,model_sha256,dim,norm_version,chunk_version,state,created_at) VALUES(1,?,2,1,5,'active',1)", "a".repeat(64))
            vt.calistir("INSERT INTO sem_chunk(gen,page_id,ord,start,\"end\",text_sha256,embedding,lang) VALUES(1,7,0,0,2,'x',?,'tr')", ByteArray(2))
            for (g in listOf("akici", "kirik")) vt.calistir("INSERT INTO page_tr VALUES('k',1,?,?,'m','[]',1)", g, "b".repeat(64))
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(1, vt.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals("not", vt.tek("SELECT note FROM highlight") { it.metin(0) })
            assertEquals(listOf("kirik"), vt.sorgu("SELECT view FROM page_tr") { it.metin(0) })
            assertEquals(0, vt.tek("SELECT count(*) FROM sqlite_master WHERE name LIKE 'sem%'") { it.int(0) })
            assertEquals(listOf("ok"), vt.sorgu("PRAGMA integrity_check") { it.metin(0) })
            vt.calistir("DELETE FROM book")
            assertEquals(0, vt.tek("SELECT count(*) FROM word_todo") { it.int(0) })
        }
        assertEquals(1, File(klasor.root, "yedek").listFiles().orEmpty().size)
    }

    /** 3.6.0 veritabanı (v18): önce yedek; kitap ve notlar kalır, eski anlam dizini gider, bütün sayfaların kökü sıraya girer. */
    @Test fun v18denV19aDizinYenilenirVeriKalir() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(18))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            for (i in 0..2) vt.calistir("INSERT INTO page(book_id,idx,no,blocks,searchable) VALUES('k',?,?,'[[\"p\",\"su\"]]',1)", i, i + 1)
            vt.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b','k',1,1)")
            vt.calistir("INSERT INTO sem_gen(model_sha256,dim,norm_version,chunk_version,state,created_at) VALUES(?,4,1,4,'active',1)", "a".repeat(64))
            vt.calistir("INSERT INTO sem_chunk(gen,page_id,ord,start,\"end\",text_sha256,embedding,lang) SELECT 1,id,0,0,2,'00',x'01020304','tr' FROM page")
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals(3, vt.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM bookmark") { it.int(0) })
            assertEquals(3, vt.tek("SELECT count(*) FROM word_todo") { it.int(0) })
        }
        assertEquals(1, File(klasor.root, "yedek").listFiles().orEmpty().size)
    }

    /** 3.5.0 veritabanı (v17): v18'e yükseltmeden önce yedek; Defterim kalır, etiket boş başlar. */
    @Test fun v17denV18eEtiketEklenirVeriKalir() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(17))
            vt.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b','k',1,1)")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','k',1,0,0,5,1,'a','n',1,1)")
            vt.calistir("INSERT INTO saved_passage(id,book_id,page_no,quote,marks,terms,text_revision,created_at) VALUES('p','k',1,'q','','q',1,1)")
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            for (t in listOf("bookmark", "highlight", "saved_passage")) assertEquals(1, vt.tek("SELECT count(*) FROM $t") { it.int(0) })
            assertEquals(0, vt.tek("SELECT count(*) FROM tag") { it.int(0) })
        }
        assertEquals(1, File(klasor.root, "yedek").listFiles().orEmpty().size)
    }

    /** 3.8.0 veritabanı (v19): v20'ye yükseltmeden önce yedek; Mim'in tabloları kalkar, kitap ve Defterim kalır (K96). */
    @Test fun v19danV20yeMimKalkarDefterimKalir() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(19))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks,searchable) VALUES('k',0,1,'[[\"p\",\"su\"]]',1)")
            vt.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b','k',1,1)")
            vt.calistir("INSERT INTO memory(id,kind,text,quote,state,created_at,updated_at) VALUES('m','goal','h','h','active',1,1)")
            vt.calistir("INSERT INTO chat_thread(id,title,kip,created_at,updated_at) VALUES('s','S','sohbet',1,1)")
            vt.calistir("INSERT INTO chat_message(id,thread_id,ord,role,kip,text,created_at) VALUES('m','s',0,'user','sohbet','selam',1)")
            vt.calistir("INSERT INTO hifz(id,title,created_at,due_day) VALUES('e','Mülk',1,1)")
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            for (t in listOf("book", "page", "bookmark")) assertEquals(1, vt.tek("SELECT count(*) FROM $t") { it.int(0) })
            val tablolar = vt.sorgu("SELECT name FROM sqlite_master") { it.metin(0)!! }.toSet()
            for (t in listOf("memory", "chat_thread", "chat_message", "hifz", "hifz_log", "recall", "lesson", "lesson_miss")) assertEquals(t, false, t in tablolar)
            assertEquals(listOf("ok"), vt.sorgu("PRAGMA integrity_check") { it.metin(0) })
        }
        val y = File(klasor.root, "yedek").listFiles().orEmpty().single()
        Veritabani.ac(y).use { assertEquals(1, it.tek("SELECT count(*) FROM chat_message") { r -> r.int(0) }) }
    }

    /** 3.0.3 veritabanı (v13): v14'e yükseltmeden önce yedek; yalnız eski anlam verisi silinir, kitap ve notlar kalır. */
    @Test fun v13tenV14eEskiAnlamVerisiGiderKitaplarKalir() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(13))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            vt.calistir("INSERT INTO page(id,book_id,idx,no,blocks) VALUES(7,'k',0,1,'[]')")
            vt.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b','k',1,1)")
            vt.calistir("INSERT INTO sem_gen(id,model_sha256,dim,norm_version,chunk_version,state,created_at) VALUES(1,?,2,1,3,'active',1)", "a".repeat(64))
            vt.calistir("INSERT INTO sem_chunk(gen,page_id,ord,start,\"end\",text_sha256,embedding) VALUES(1,7,0,0,5,'x',?)", ByteArray(8))
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals(1, vt.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM bookmark") { it.int(0) })
        }
        assertEquals(1, File(klasor.root, "yedek").listFiles().orEmpty().size)
    }

    /** 3.0.2 veritabanı (v12): v13'e yükseltmeden önce yedek; düzeltilmiş ve kontrol edilmiş sayfalar ayrıca saklanır. */
    @Test fun v12denV13eDuzeltmelerSaklanir() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(12))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks,ocr,ocr_conf,edited_at) VALUES('k',0,1,'[1]',0,NULL,NULL),('k',1,2,'[2]',1,80,NULL),('k',2,3,'[3]',1,70,55),('k',3,4,'[4]',2,90,NULL)")
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals(listOf("3|[3]|1|55", "4|[4]|2|null"), vt.sorgu("SELECT page_no,blocks,ocr,edited_at FROM page_edit ORDER BY page_no") { "${it.int(0)}|${it.metin(1)}|${it.int(2)}|${it.metin(3)}" })
            assertEquals(4, vt.tek("SELECT count(*) FROM page") { it.int(0) })
        }
        assertEquals(1, File(klasor.root, "yedek").listFiles().orEmpty().size)
    }

    /** 2.6.x veritabanı (v11): v12'ye yükseltmeden önce yedek; kitap, İçindekiler ve notlar kalır; kullanıcı başlığı eklenir, kitapla silinir. */
    @Test fun v11denV12yeYedekliGecisVeKullaniciBasligi() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(11))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','ar','00',1)")
            vt.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('k',0,1,'باب',3)")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','k',1,0,0,3,1,'abc','not',1,1)")
            assertEquals(11, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals("باب", vt.tek("SELECT title FROM toc") { it.metin(0) })
            assertEquals("not", vt.tek("SELECT note FROM highlight") { it.metin(0) })
            vt.calistir("INSERT INTO toc_user(id,book_id,page_no,title,level,hidden,created_at) VALUES('u','k',5,'فصل',2,0,1)")
            for (sql in listOf(
                "INSERT INTO toc_user(id,book_id,page_no,title,created_at) VALUES('x','k',0,'a',1)",
                "INSERT INTO toc_user(id,book_id,page_no,title,created_at) VALUES('x','k',1,'',1)",
                "INSERT INTO toc_user(id,book_id,page_no,title,level,created_at) VALUES('x','k',1,'a',4,1)",
                "INSERT INTO toc_user(id,book_id,page_no,title,created_at) VALUES('x','yok',1,'a',1)",
            )) {
                try {
                    vt.calistir(sql)
                    fail("kabul edilmemeliydi: $sql")
                } catch (e: SqliteHatasi) {
                    assertEquals(19, e.birincilKod)
                }
            }
            // 11.6: kitap dili "Karma" sütunu; eski kitaplarda 0, yalnız 0/1.
            assertEquals(0, vt.tek("SELECT lang_mixed FROM book WHERE id='k'") { it.int(0) })
            vt.calistir("UPDATE book SET lang='tr', lang_mixed=1 WHERE id='k'")
            try {
                vt.calistir("UPDATE book SET lang_mixed=2 WHERE id='k'")
                fail("lang_mixed=2 kabul edilmemeliydi")
            } catch (e: SqliteHatasi) {
                assertEquals(19, e.birincilKod)
            }
            vt.calistir("DELETE FROM book WHERE id='k'")
            assertEquals(0, vt.tek("SELECT count(*) FROM toc_user") { it.int(0) })
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(11, y.semaSurumu) }
    }

    /** 2.5.x veritabanı (v10): v11'e yükseltmeden önce yedek; kitap, sayfa ve notlar aynen kalır; sayfalar dijital. */
    @Test fun v10danV11eYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(10))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,source_kind) VALUES('k','K','tr','00',1,'pdf')")
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES('k',0,1,'[[\"p\",\"abc\"]]')")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','k',1,0,0,3,1,'abc','not',1,1)")
            assertEquals(10, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals("[[\"p\",\"abc\"]]", vt.tek("SELECT blocks FROM page") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT ocr=0 AND ocr_conf IS NULL FROM page") { it.int(0) })
            assertEquals("not", vt.tek("SELECT note FROM highlight") { it.metin(0) })
            vt.calistir("UPDATE page SET ocr=1, ocr_conf=87")
            vt.calistir("UPDATE page SET ocr=2")
            for (sql in listOf("UPDATE page SET ocr=3", "UPDATE page SET ocr_conf=101", "UPDATE page SET ocr_conf=-1")) {
                try {
                    vt.calistir(sql)
                    fail("kabul edilmemeliydi: $sql")
                } catch (e: SqliteHatasi) {
                    assertEquals(19, e.birincilKod)
                }
            }
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(10, y.semaSurumu) }
    }

    /** 2.3.x veritabanı (v9): v10'a yükseltmeden önce yedek; kitap ve notlar aynen kalır; kaynak boş, dal otomatik değil. */
    @Test fun v9danV10aYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(9))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,category,edition) VALUES('k','K','tr','00',1,'cat-03','Baskı')")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','k',1,0,0,3,1,'abc','not',1,1)")
            assertEquals(9, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals("cat-03", vt.tek("SELECT category FROM book") { it.metin(0) })
            assertEquals("Baskı", vt.tek("SELECT edition FROM book") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT source_kind IS NULL AND source_name IS NULL AND category_auto=0 FROM book") { it.int(0) })
            assertEquals("not", vt.tek("SELECT note FROM highlight") { it.metin(0) })
            vt.calistir("UPDATE book SET source_kind='pdf', source_name='a.pdf', category_auto=1 WHERE id='k'")
            for (sql in listOf(
                "UPDATE book SET source_kind='doc' WHERE id='k'",
                "UPDATE book SET source_name='' WHERE id='k'",
                "UPDATE book SET category_auto=2 WHERE id='k'",
            )) {
                try {
                    vt.calistir(sql)
                    fail("kabul edilmemeliydi: $sql")
                } catch (e: SqliteHatasi) {
                    assertEquals(19, e.birincilKod)
                }
            }
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(9, y.semaSurumu) }
    }

    /** 1.23.x veritabanı (v8): v9'a yükseltmeden önce yedek; kitap, not ve pasaj aynen kalır; baskı ve şerh boş. */
    @Test fun v8denV9aYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(8))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,category,volume) VALUES('k','K','ar','00',1,'cat-04','2. cilt')")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','k',1,0,0,3,1,'abc','not',1,1)")
            vt.calistir("INSERT INTO saved_passage(id,book_id,page_no,quote,terms,text_revision,created_at) VALUES('p','k',1,'abc','abc',1,1)")
            assertEquals(8, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals("2. cilt", vt.tek("SELECT volume FROM book") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT edition IS NULL AND commentary_of IS NULL FROM book") { it.int(0) })
            assertEquals("not", vt.tek("SELECT note FROM highlight") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM saved_passage") { it.int(0) })
            vt.calistir("UPDATE book SET edition='Beyrut 1994', commentary_of='metin' WHERE id='k'")
            for (sql in listOf(
                "UPDATE book SET edition='' WHERE id='k'",
                "UPDATE book SET edition='${"x".repeat(121)}' WHERE id='k'",
                "UPDATE book SET commentary_of='${"x".repeat(65)}' WHERE id='k'",
            )) {
                try {
                    vt.calistir(sql)
                    fail("kabul edilmemeliydi: $sql")
                } catch (e: SqliteHatasi) {
                    assertEquals(19, e.birincilKod)
                }
            }
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(8, y.semaSurumu) }
    }

    /** 0.18.x veritabanı (v4, kitap, not, pasaj ve dizinle): v5'e yükseltmeden önce yedek, veri aynen kalır, kitap rafta. */
    @Test fun v4tenV5eYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(4))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,category) VALUES('k','K','tr','00',1,'cat-04')")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','k',1,0,0,3,1,'abc','not',1,1)")
            vt.calistir("INSERT INTO saved_passage(id,book_id,page_no,quote,terms,text_revision,created_at) VALUES('p','k',1,'abc','abc',1,1)")
            assertEquals(4, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals("not", vt.tek("SELECT note FROM highlight") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM saved_passage") { it.int(0) })
            assertEquals(1, vt.tek("SELECT archived_at IS NULL FROM book") { it.int(0) })
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(4, y.semaSurumu) }
    }

    /** 1.8.x veritabanı (v5): v6'ya yükseltmeden önce yedek, veri aynen kalır, anlam dizini boş. */
    @Test fun v5tenV6yaYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(5))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,archived_at) VALUES('k','K','tr','00',1,7)")
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES('k',0,1,'[]')")
            vt.calistir("INSERT INTO saved_passage(id,book_id,page_no,quote,terms,text_revision,created_at) VALUES('p','k',1,'abc','abc',1,1)")
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals(7L, vt.tek("SELECT archived_at FROM book") { it.long(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM saved_passage") { it.int(0) })
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(5, y.semaSurumu) }
    }

    /** 1.13.x veritabanı (v6): v7'ye yükseltmeden önce yedek, veri aynen kalır, pasaj kalır. */
    @Test fun v6danV7yeYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(6))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            vt.calistir("INSERT INTO saved_passage(id,book_id,page_no,quote,terms,text_revision,created_at) VALUES('p','k',1,'abc','abc',1,1)")
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals(1, vt.tek("SELECT count(*) FROM saved_passage") { it.int(0) })
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(6, y.semaSurumu) }
    }

    @Test fun arsivKisiti() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            vt.calistir("UPDATE book SET archived_at=5 WHERE id='k'")
            for (z in listOf(0L, -1L)) {
                try {
                    vt.calistir("UPDATE book SET archived_at=? WHERE id='k'", z)
                    fail("kabul edilmemeliydi: $z")
                } catch (e: SqliteHatasi) {
                    assertEquals(19, e.birincilKod)
                }
            }
            assertEquals(5L, vt.tek("SELECT archived_at FROM book") { it.long(0) })
        }
    }

    /** 0.11.x veritabanı (v3, kitap, vurgu ve arama dizini durumuyla): v4'e yükseltmeden önce yedek, veri aynen kalır. */
    @Test fun v3tenV4eYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(3))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,category) VALUES('k','K','tr','00',1,'cat-04')")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','k',1,0,0,3,1,'abc','not',1,1)")
            vt.calistir("INSERT INTO search_index(book_id,text_revision,norm_version,total_pages,updated_at) VALUES('k',1,1,5,1)")
            assertEquals(3, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals("not", vt.tek("SELECT note FROM highlight") { it.metin(0) })
            // v20 dizini yeniden kurdurur.
            assertEquals(0, vt.tek("SELECT count(*) FROM search_index") { it.int(0) })
            assertEquals(0, vt.tek("SELECT count(*) FROM saved_passage") { it.int(0) })
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(3, y.semaSurumu) }
    }

    @Test fun pasajKisitlari() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            val ekle = "INSERT INTO saved_passage(id,book_id,page_no,quote,marks,terms,text_revision,created_at) VALUES(?,?,?,?,?,?,?,?)"
            vt.calistir(ekle, "p1", "yok", 3, "metin", "0-3", "met", 1, 1L) // kitap yoksa da kaydedilir (kişisel veri)
            for ((id, alinti) in listOf("p2" to "metin", "p3" to "", "p4" to "x".repeat(2001))) {
                try {
                    vt.calistir(ekle, id, "yok", 3, alinti, "", "met", 1, 1L)
                    fail("kabul edilmemeliydi: $id")
                } catch (e: SqliteHatasi) {
                    assertEquals(19, e.birincilKod)
                }
            }
            assertEquals(1, vt.tek("SELECT count(*) FROM saved_passage") { it.int(0) })
        }
    }

    /** 0.9.x veritabanı (v2, kitap ve işaretlerle): v3'e yükseltmeden önce yedek, veri aynen kalır. */
    @Test fun v2denV3eYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(2))
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at,category) VALUES('k','K','tr','00',1,'cat-04')")
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES('k',0,1,'[]')")
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','k',1,0,0,3,1,'abc','not',1,1)")
            assertEquals(2, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals("cat-04", vt.tek("SELECT category FROM book") { it.metin(0) })
            assertEquals("not", vt.tek("SELECT note FROM highlight") { it.metin(0) })
            assertEquals(0, vt.tek("SELECT count(*) FROM search_index") { it.int(0) })
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y -> assertEquals(2, y.semaSurumu) }
    }

    /** Görev 2.2'de kurulmuş (v1) ve kitap eklenmiş veritabanı: yükseltmeden önce yedek, veri aynen kalır. */
    @Test fun v1denV2yeYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(1))
            vt.calistir(
                "INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)",
                "ornek", "Örnek Kitap", "tr", "00", 1L,
            )
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES(?,?,?,?)", "ornek", 0, 1, "[]")
            vt.calistir("INSERT INTO position(book_id,page_no,updated_at) VALUES(?,?,?)", "ornek", 1, 5L)
            assertEquals(1, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            assertEquals("Örnek Kitap", vt.tek("SELECT title FROM book WHERE id='ornek'") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(1, vt.tek("SELECT page_no FROM position") { it.int(0) })
            assertEquals(true, vt.tek("SELECT category IS NULL AND volume IS NULL FROM book") { it.int(0) == 1 })
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y ->
            assertEquals(1, y.semaSurumu)
            assertEquals(1, y.tek("SELECT count(*) FROM book") { it.int(0) })
        }
    }

    @Test fun dalVeCiltKisitlari() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            vt.calistir(
                "INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)",
                "k", "K", "tr", "00", 1L,
            )
            vt.calistir("UPDATE book SET category=?, volume=? WHERE id='k'", "cat-04", "3. cilt")
            vt.calistir("UPDATE book SET category=? WHERE id='k'", "cat-04-02")
            for ((dal, cilt) in listOf("fıkıh" to null, "cat-4" to null, "cat-04-02; DROP" to null, null to "", null to "x".repeat(41))) {
                try {
                    vt.calistir("UPDATE book SET category=?, volume=? WHERE id='k'", dal, cilt)
                    fail("kabul edilmemeliydi: $dal / $cilt")
                } catch (e: SqliteHatasi) {
                    assertEquals(19, e.birincilKod)
                }
            }
            assertEquals("cat-04-02", vt.tek("SELECT category FROM book") { it.metin(0) })
        }
    }

    @Test fun kurulumTablolariOlusturur() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            assertEquals(KutuphaneSemasi.GECISLER.size, vt.semaSurumu)
            val tablolar = vt.sorgu("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'page_fts%' AND name NOT LIKE 'page_word%' AND name NOT GLOB 'ask_*' ORDER BY name") { it.metin(0) }
            assertEquals(listOf("asked", "book", "book_stat", "book_wait", "bookmark", "highlight", "page", "page_ask", "page_edit", "page_tr", "position", "pref", "saved_passage", "search_index", "tag", "toc", "toc_user", "toc_wait", "word_todo"), tablolar)
            assertEquals(1, vt.tek("SELECT count(*) FROM sqlite_master WHERE name='page_fts'") { it.int(0) })
        }
        // İkinci açılış: şema güncel, yedek gerekmez.
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { assertEquals(KutuphaneSemasi.GECISLER.size, it.semaSurumu) }
        assertEquals(false, File(klasor.root, "yedek").exists())
    }

    @Test fun kitapSilininceSayfalarGiderKisiselVeriKalir() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            vt.calistir(
                "INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)",
                "ornek", "Örnek Kitap", "tr", "00", 1L,
            )
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES(?,?,?,?)", "ornek", 0, 1, "[]")
            vt.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES(?,?,?,?)", "b1", "ornek", 1, 1L)
            vt.calistir("DELETE FROM book WHERE id=?", "ornek")
            assertEquals(0, vt.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM bookmark") { it.int(0) })
        }
    }

    @Test fun kisitlarCalisir() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            try {
                vt.calistir(
                    "INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)",
                    "x", "X", "fr", "00", 1L,
                )
                fail()
            } catch (e: SqliteHatasi) {
                assertEquals(19, e.birincilKod)
            }
            try {
                vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES(?,?,?,?)", "yok", 0, 1, "[]")
                fail()
            } catch (e: SqliteHatasi) {
                assertEquals(19, e.birincilKod) // yabancı anahtar
            }
        }
    }
}
