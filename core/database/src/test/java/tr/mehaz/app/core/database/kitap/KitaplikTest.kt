package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import java.io.File
import java.security.MessageDigest

class KitaplikTest {
    @get:Rule val klasor = TemporaryFolder()

    private val kitaplar = listOf(
        UydurmaKutuphane.Kitap(id = "bir", baslik = "Birinci", nums = (1..120).toList(), ch = 40, ns = listOf(1, 120)),
        UydurmaKutuphane.Kitap(id = "iki", baslik = "İkinci", nums = (560..574).toList(), ch = 4, lang = "ar"),
        UydurmaKutuphane.Kitap(
            id = "arsiv", baslik = "Arşiv", nums = listOf(1, 2, 3), ch = 2,
            at = listOf("Yazı bir", null, "Yazı \"üç\""),
            sayfa = { no -> listOf(listOf("p", "Sayfa $no \u0001kalın\u0002"), listOf("H", "<div class=\"a\">ş</div>")) },
        ),
    )

    private fun hazir(saat: () -> Long = { 1000L }): Pair<Veritabani, Kitaplik> {
        val f = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(kitaplar)) }
        val ozet = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        val vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))
        var t = 0L
        val r = IceAktarici(vt, saat = { ++t }).aktar(f, ozet)
        assertEquals(3, r.eklenenKitap)
        return vt to Kitaplik(vt, saat)
    }

    @Test fun listeGercekSayfaSayilariyla() {
        val (vt, k) = hazir()
        vt.use {
            val l = k.liste()
            assertEquals(listOf("bir", "iki", "arsiv"), l.map { it.id })
            assertEquals(listOf(120, 15, 3), l.map { it.sayfaSayisi })
            assertEquals(560, l[1].ilkSayfa)
            assertEquals(574, l[1].sonSayfa)
            assertEquals("ar", l[1].dil)
            assertTrue(l.all { it.konum == null && it.yuzde == null && it.dal == null && it.cilt == null })
            assertEquals("Uydurma Müellif", l[0].muellif)
        }
    }

    /** Görev 4.5: arşivlemek yalnız archived_at'i değiştirir; sayfalar, konum ve kişisel kayıtlar kalır. */
    @Test fun arsivleVeGeriAl() {
        val (vt, k) = hazir(saat = { 7777L })
        vt.use {
            assertTrue(k.konumKaydet("bir", 3))
            vt.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b','bir',3,1)")
            assertTrue(k.arsivle("bir", true))
            val a = k.kitap("bir")!!
            assertEquals(7777L, a.arsivlenme)
            assertEquals(120, a.sayfaSayisi)
            assertEquals(3, a.konum)
            assertEquals(1, vt.tek("SELECT count(*) FROM bookmark") { it.int(0) })
            assertEquals(listOf(7777L, null, null), k.liste().map { it.arsivlenme })
            assertTrue(k.arsivle("bir", false))
            assertEquals(null, k.kitap("bir")!!.arsivlenme)
            assertEquals(3, k.kitap("bir")!!.konum)
            assertFalse(k.arsivle("yok", true))
        }
    }

    @Test fun sayfaSirayaGoreVeBloklarDegismeden() {
        val (vt, k) = hazir()
        vt.use {
            assertEquals("[560,[[\"p\",\"Uydurma sayfa 560\"]]]", k.sayfa("iki", 0))
            assertEquals("[574,[[\"p\",\"Uydurma sayfa 574\"]]]", k.sayfa("iki", 14))
            assertNull(k.sayfa("iki", 15))
            assertNull(k.sayfa("iki", -1))
            assertNull(k.sayfa("yok", 0))
            val s = MiniJson.oku(k.sayfa("arsiv", 2)!!) as List<*>
            assertEquals(3.0, s[0])
            assertEquals(listOf(listOf("p", "Sayfa 3 \u0001kalın\u0002"), listOf("H", "<div class=\"a\">ş</div>")), s[1])
        }
    }

    @Test fun okuyucuMetaKaynakBicimiyleAyni() {
        val (vt, k) = hazir()
        vt.use {
            val meta = MiniJson.oku(k.okuyucuMeta("bir")!!) as List<*>
            assertEquals(1, meta.size)
            val m = meta[0] as Map<*, *>
            assertEquals("bir", m["id"])
            assertEquals("Birinci", m["title"])
            assertEquals("Uydurma Müellif", m["author"])
            assertEquals("tr", m["lang"])
            assertEquals(200.0, m["hue"])
            assertEquals((1..120).map { it.toDouble() }, m["nums"])
            assertEquals(listOf(listOf(1.0, "Başlık", 1.0)), m["toc"])
            assertEquals(listOf(1.0, 120.0), m["ns"])
            assertFalse(m.containsKey("at"))
            assertFalse(m.containsKey("unit"))

            val ar = (MiniJson.oku(k.okuyucuMeta("iki")!!) as List<*>)[0] as Map<*, *>
            assertEquals("ar", ar["lang"])
            assertEquals(560.0, (ar["nums"] as List<*>).first())

            // at: sayfa numarasıyla dizinli, boşluklar null, kaçış doğru.
            val a = (MiniJson.oku(k.okuyucuMeta("arsiv")!!) as List<*>)[0] as Map<*, *>
            assertEquals(listOf("Yazı bir", null, "Yazı \"üç\""), a["at"])

            assertNull(k.okuyucuMeta("yok"))
            // İlim dalı tonu verilirse kapak rengi onunla değişir.
            assertEquals(353.0, ((MiniJson.oku(k.okuyucuMeta("bir", 353)!!) as List<*>)[0] as Map<*, *>)["hue"])
        }
    }

    @Test fun konumKaydedilirVeYuzdeHesaplanir() {
        var simdi = 50L
        val (vt, k) = hazir { simdi }
        vt.use {
            assertNull(k.konum("iki"))
            assertTrue(k.konumKaydet("iki", 567))
            assertEquals(567, k.konum("iki"))
            val kayit = k.kitap("iki")!!
            assertEquals(7, kayit.konumSirasi)
            assertEquals(50L, kayit.konumZamani)
            assertEquals(53, kayit.yuzde) // 8/15
            simdi = 60L
            assertTrue(k.konumKaydet("iki", 574))
            assertEquals(100, k.kitap("iki")!!.yuzde)
            assertEquals(60L, k.kitap("iki")!!.konumZamani)
            // Kitapta olmayan sayfa ve olmayan kitap kaydedilmez.
            assertFalse(k.konumKaydet("iki", 1))
            assertFalse(k.konumKaydet("yok", 1))
            assertEquals(574, k.konum("iki"))
            assertEquals(1, vt.tek("SELECT count(*) FROM position") { it.int(0) })
        }
    }

    @Test fun konumUygulamaYenidenAcilincaKalir() {
        val (vt, k) = hazir()
        vt.use { k.konumKaydet("bir", 77) }
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { v2 ->
            assertEquals(77, Kitaplik(v2).konum("bir"))
        }
    }

    @Test fun bilgiDuzenlenirMetinDegismez() {
        val (vt, k) = hazir()
        vt.use {
            val once = k.sayfa("bir", 3)
            assertTrue(k.bilgiGuncelle("bir", KitapBilgisi("  Yeni Ad ", " Yeni Müellif ", "cat-04-02", " 2. cilt ")))
            val kayit = k.kitap("bir")!!
            assertEquals("Yeni Ad", kayit.baslik)
            assertEquals("Yeni Müellif", kayit.muellif)
            assertEquals("cat-04-02", kayit.dal)
            assertEquals("2. cilt", kayit.cilt)
            assertEquals(once, k.sayfa("bir", 3))
            // Okuyucu yeni adı görür.
            assertEquals("Yeni Ad", ((MiniJson.oku(k.okuyucuMeta("bir")!!) as List<*>)[0] as Map<*, *>)["title"])
            // Boş müellif ve cilt kaldırılır; dal ana dal olabilir veya kaldırılabilir.
            assertTrue(k.bilgiGuncelle("bir", KitapBilgisi("Yeni Ad", "", "cat-08", "  ")))
            assertNull(k.kitap("bir")!!.muellif)
            assertNull(k.kitap("bir")!!.cilt)
            assertEquals("cat-08", k.kitap("bir")!!.dal)
            assertTrue(k.bilgiGuncelle("bir", KitapBilgisi("Yeni Ad", null, null, null)))
            assertNull(k.kitap("bir")!!.dal)
            assertFalse(k.bilgiGuncelle("yok", KitapBilgisi("X", null, null, null)))
        }
    }

    /** 3.0.0 (11.6): kitap dili elle; Karma "tr" kalır ve işaretlenir; dil verilmezse değişmez; metin değişmez. */
    @Test fun dilElleSecilir() {
        val (vt, k) = hazir()
        vt.use {
            val once = k.sayfa("bir", 3)
            val ilkDil = k.kitap("bir")!!.dil
            assertTrue(k.bilgiGuncelle("bir", KitapBilgisi("Birinci", null, null, null)))
            assertEquals(ilkDil, k.kitap("bir")!!.dil)
            assertTrue(k.bilgiGuncelle("bir", KitapBilgisi("Birinci", null, null, null, dil = "ar")))
            assertEquals("ar", k.kitap("bir")!!.dil)
            assertFalse(k.kitap("bir")!!.karma)
            assertEquals("ar", ((MiniJson.oku(k.okuyucuMeta("bir")!!) as List<*>)[0] as Map<*, *>)["lang"])
            assertTrue(k.bilgiGuncelle("bir", KitapBilgisi("Birinci", null, null, null, dil = "tr", karma = true)))
            assertEquals("tr", k.kitap("bir")!!.dil)
            assertTrue(k.kitap("bir")!!.karma)
            assertTrue(k.bilgiGuncelle("bir", KitapBilgisi("Birinci", null, null, null, dil = "tr")))
            assertFalse(k.kitap("bir")!!.karma)
            assertEquals(once, k.sayfa("bir", 3))
        }
    }

    /** 1.24.0 (K66): baskı ve elle girilen şerh bağı; iki yönlü okunur, kitap metni değişmez, bağ kaldırılabilir. */
    @Test fun baskiVeSerhBagi() {
        val (vt, k) = hazir()
        vt.use {
            val ids = k.liste().map { it.id }
            val metin = ids[0]
            val serh = ids[1]
            assertTrue(k.bilgiGuncelle(serh, KitapBilgisi("Şerh", null, null, "1. cilt", baski = " Beyrut 1994 ", serhEttigi = metin)))
            val s = k.kitap(serh)!!
            assertEquals("Beyrut 1994", s.baski)
            assertEquals(metin, s.serhEttigi)
            assertEquals(metin, k.serhBaglari(serh).first?.id)
            assertEquals(listOf(serh), k.serhBaglari(metin).second.map { it.id })
            assertNull(k.serhBaglari(metin).first)
            // Kütüphanede olmayan kimlik görmezden gelinir.
            vt.calistir("UPDATE book SET commentary_of='yokkitap' WHERE id=?", serh)
            assertNull(k.serhBaglari(serh).first)
            assertTrue(k.bilgiGuncelle(serh, KitapBilgisi("Şerh", null, null, null)))
            assertNull(k.kitap(serh)!!.serhEttigi)
            assertNull(k.kitap(serh)!!.baski)
        }
    }

    @Test fun gecersizBilgiReddedilir() {
        val (vt, k) = hazir()
        vt.use {
            val gecersiz = listOf(
                KitapBilgisi("   ", null, null, null),
                KitapBilgisi("x".repeat(301), null, null, null),
                KitapBilgisi("Ad", null, "fıkıh", null),
                KitapBilgisi("Ad", null, "cat-04-02'; DROP TABLE book; --", null),
                KitapBilgisi("Ad", null, null, "x".repeat(41)),
                KitapBilgisi("Ad\nİkinci satır", null, null, null),
                KitapBilgisi("Ad", null, null, null, baski = "x".repeat(121)),
                KitapBilgisi("Ad", null, null, null, serhEttigi = "../iki"),
                KitapBilgisi("Ad", null, null, null, serhEttigi = "bir"),
                KitapBilgisi("Ad", null, null, null, dil = "fa"),
                KitapBilgisi("Ad", null, null, null, dil = "ar", karma = true),
                KitapBilgisi("Ad", null, null, null, karma = true),
            )
            for (b in gecersiz) {
                try {
                    k.bilgiGuncelle("bir", b)
                    fail("kabul edilmemeliydi: $b")
                } catch (e: IllegalArgumentException) {
                    assertTrue(e.message!!.isNotBlank())
                }
            }
            assertEquals("Birinci", k.kitap("bir")!!.baslik)
            assertEquals(3, vt.tek("SELECT count(*) FROM book") { it.int(0) })
        }
    }

    /** Okuyucu ayrı bağlantıdan okur: içe aktarma bir kitabı yazarken (işlem açıkken) okuma beklemez. */
    @Test fun ikinciBaglantiIslemSirasindaOkur() {
        val (vt, _) = hazir()
        vt.use {
            Veritabani.ac(File(klasor.root, "library.db")).use { okuma ->
                val k2 = Kitaplik(okuma)
                vt.islem {
                    vt.calistir("UPDATE book SET title='Değişti' WHERE id='bir'")
                    // Yazma işlemi sürerken ikinci bağlantı eski hâli okur (WAL).
                    assertEquals("Birinci", k2.kitap("bir")!!.baslik)
                    assertEquals("[1,[[\"p\",\"Uydurma sayfa 1\"]]]", k2.sayfa("bir", 0))
                }
                assertEquals("Değişti", k2.kitap("bir")!!.baslik)
            }
        }
    }
}
