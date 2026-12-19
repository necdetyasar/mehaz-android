package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.mim.AramaOlcumu.Beklenen
import tr.mehaz.app.mim.AramaOlcumu.Soru
import tr.mehaz.app.mim.AramaOlcumu.Yontem

/** Uydurma kitap ve sayfalarla (gerçek kitap yok). */
class AramaOlcumuTest {
    private fun k(kitap: String, sayfa: Int, no: Int, dil: String = "tr") =
        Tahkik.Kaynak(no, kitap, sayfa, "Eser", null, null, "alıntı metni burada yazar", null, emptyList(), elendi = no == 0, kitapDili = dil)

    @Test fun sayfaYazisi() {
        assertEquals(setOf(10), AramaOlcumu.sayfalar("10"))
        assertEquals(setOf(111, 112), AramaOlcumu.sayfalar("111-112"))
        assertEquals(setOf(73, 75), AramaOlcumu.sayfalar("73, 75"))
        assertEquals(setOf(10, 11, 12), AramaOlcumu.sayfalar(" 10–12 "))
        assertNull(AramaOlcumu.sayfalar("s.10"))
        assertNull(AramaOlcumu.sayfalar("12-10"))
        assertNull(AramaOlcumu.sayfalar(""))
        assertEquals("10–12, 15", AramaOlcumu.sayfaYazisi(setOf(15, 10, 11, 12)))
    }

    @Test fun siraVeKayip() {
        val s = Soru("Mesh müddeti?", listOf(Beklenen("kitapA", setOf(12)), Beklenen("kitapB", setOf(85))))
        val sirali = listOf(k("x", 1, 1), k("kitapB", 85, 2, "ar"), k("y", 2, 3), k("kitapA", 12, 0))
        val r = AramaOlcumu.degerlendir(s, sirali, sirali)
        assertEquals(2, r.sira)
        assertTrue(r.ilkBeste)
        assertEquals(1, r.arapca)
        assertTrue(r.kayip(false).startsWith("İlk 5"))
        val geride = (1..3).map { k("z$it", it, it) } + (1..4).map { k("w$it", it, 0) } + k("kitapA", 12, 0)
        val r2 = AramaOlcumu.degerlendir(s, geride, geride)
        assertEquals(8, r2.sira)
        assertTrue(r2.kayip(false).startsWith("Adaylarda var"))
        val r3 = AramaOlcumu.degerlendir(s, listOf(k("z", 1, 1)), listOf(k("z", 1, 1)))
        assertNull(r3.sira)
        assertTrue(r3.kayip(false).startsWith("Aday listesinde yok"))
        // Kontrol sorusu: kart seçilmemeli.
        val kontrol = Soru("Kütüphanede olmayan konu", emptyList())
        assertTrue(AramaOlcumu.degerlendir(kontrol, emptyList(), emptyList()).kayip(true).contains("doğru"))
    }

    @Test fun ozetVeEnIyi() {
        val sorular = listOf(Soru("a", listOf(Beklenen("k", setOf(1)))), Soru("b", listOf(Beklenen("k", setOf(2)))), Soru("c", emptyList()))
        val eski = listOf(AramaOlcumu.Sonuc(1, 3, 0, true), AramaOlcumu.Sonuc(null, 3, 0, false), AramaOlcumu.Sonuc(null, 2, 0, false))
        val yeni = listOf(AramaOlcumu.Sonuc(1, 3, 1, true), AramaOlcumu.Sonuc(4, 3, 1, true), AramaOlcumu.Sonuc(null, 0, 0, false))
        val oe = AramaOlcumu.ozet(sorular, eski)
        val oy = AramaOlcumu.ozet(sorular, yeni)
        assertEquals(listOf(1, 2, 0, 0, 1), listOf(oe.ilkBes, oe.beklenenli, oe.arapcaGelen, oe.kontrolDogru, oe.kontrol))
        assertEquals(listOf(2, 2, 2, 1, 1), listOf(oy.ilkBes, oy.beklenenli, oy.arapcaGelen, oy.kontrolDogru, oy.kontrol))
        // MRR: (1/1 + 1/4) / 2; ilk 1'de bir, ilk 3'te bir; kontrolde yanlış kabul eskide 1.
        assertEquals(0.625, oy.mrr, 1e-9)
        assertEquals(1, oy.ilkBir)
        assertEquals(1, oy.ilkUc)
        assertEquals(1, oe.yanlisKabul)
        assertEquals(0, oy.yanlisKabul)
        assertEquals(Yontem.YENI, AramaOlcumu.enIyi(mapOf(Yontem.ESKI to oe, Yontem.YENI to oy)))
        // Eşitlikte eski yöntem (az değişiklik).
        assertEquals(Yontem.ESKI, AramaOlcumu.enIyi(mapOf(Yontem.SOZLUK to oe, Yontem.ESKI to oe)))
        assertNull(AramaOlcumu.enIyi(emptyMap()))
    }

    @Test fun kayitGidipGelir() {
        val l = listOf(Soru("Abdestin farzları?", listOf(Beklenen("k1", setOf(10)), Beklenen("k2", setOf(84, 85)))), Soru("kontrol", emptyList()))
        assertEquals(l, AramaOlcumu.oku(AramaOlcumu.yaz(l)))
        assertTrue(AramaOlcumu.oku("bozuk").isEmpty())
        assertTrue(AramaOlcumu.oku(null).isEmpty())
    }

    @Test fun kayipNoktasiKanallardan() {
        val s = Soru("Mesh müddeti?", listOf(Beklenen("ar", setOf(10))))
        val bos = emptyList<Tahkik.Kaynak>()
        fun iz(kanal: List<String> = emptyList(), esik: List<String> = emptyList(), ham: List<String> = emptyList()) =
            AramaOlcumu.Iz(mapOf(AramaOlcumu.KANAL_AR_ANLAM to kanal), emptyList(), esik, ham)
        val birlesim = AramaOlcumu.degerlendir(s, bos, bos, kanal = iz(kanal = listOf("x|1", "ar|10")))
        assertEquals(AramaOlcumu.Kayip.BIRLESIMDE, birlesim.kayipNoktasi)
        assertEquals(2, birlesim.kanalSirasi[AramaOlcumu.KANAL_AR_ANLAM])
        assertEquals(AramaOlcumu.Kayip.ESIKTE, AramaOlcumu.degerlendir(s, bos, bos, kanal = iz(esik = listOf("ar|10"))).kayipNoktasi)
        val kanitta = AramaOlcumu.degerlendir(s, bos, bos, kanal = iz(ham = listOf("a|1", "b|2", "ar|10")))
        assertEquals(AramaOlcumu.Kayip.KANITTA, kanitta.kayipNoktasi)
        assertTrue(kanitta.kayip(false).contains("ham sırası 3"))
        assertEquals(AramaOlcumu.Kayip.YOK, AramaOlcumu.degerlendir(s, bos, bos, kanal = iz()).kayipNoktasi)
        // Kitap kimliğinde "|" olsa da son "|" sayfayı ayırır.
        val s2 = Soru("x", listOf(Beklenen("a|b", setOf(3))))
        assertEquals(AramaOlcumu.Kayip.BIRLESIMDE, AramaOlcumu.degerlendir(s2, bos, bos, kanal = iz(kanal = listOf("a|b|3"))).kayipNoktasi)
    }

    @Test fun ibareVeGruplar() {
        val k = Tahkik.Kaynak(1, "ar", 10, "E", null, null, "يمسح المقيم يوما وليلة والمسافر ثلاثة أيام", null, emptyList(), kitapDili = "ar")
        val s = Soru("Mesh müddeti?", listOf(Beklenen("ar", setOf(10))), ibare = "يوما وليلة", grup = AramaOlcumu.Grup.RAPOR)
        val r = AramaOlcumu.degerlendir(s, listOf(k), listOf(k))
        assertEquals(true, r.ibareVar)
        assertTrue(r.seciliDogru)
        val o = AramaOlcumu.ozet(listOf(s), listOf(r), arapcaKitap = { it == "ar" })
        assertEquals(1, o.arapcaBeklenen)
        assertEquals(1, o.arapcaIlkBes)
        assertEquals(1, o.ibare)
        // Grup süzgeci: ayar grubunda bu soru yok.
        assertEquals(0, AramaOlcumu.ozet(listOf(s), listOf(r), grup = AramaOlcumu.Grup.AYAR).beklenenli)
        assertEquals(1, AramaOlcumu.ozet(listOf(s), listOf(r), grup = AramaOlcumu.Grup.RAPOR).beklenenli)
    }

    @Test fun tsvGidipGelir() {
        val l = listOf(
            Soru("Abdestin farzları kaçtır?", listOf(Beklenen("k1", setOf(10, 11, 12)), Beklenen("k:2", setOf(84))), "dört", AramaOlcumu.Grup.RAPOR),
            Soru("Kontrol\tsorusu", emptyList()),
        )
        val t = AramaOlcumu.tsvYaz(l) { if (it == "k1") "Kitap Bir" else null }
        assertTrue(t.contains("k1:10–12 | k:2:84"))
        val (geri, atlanan) = AramaOlcumu.tsvOku(t)
        assertEquals(0, atlanan)
        assertEquals(l[0], geri[0])
        assertEquals("Kontrol sorusu", geri[1].soru)
        assertTrue(geri[1].kontrol)
        val (_, bozuk) = AramaOlcumu.tsvOku("soru\tAyar\t\tk1:abc\n\tAyar\n")
        assertEquals(2, bozuk)
        val csv = AramaOlcumu.csvYaz(l, mapOf(Yontem.YENI to listOf(AramaOlcumu.Sonuc(2, 3, 1, true), null)), "Model; A")
        assertTrue(csv.lines()[1].startsWith("Abdestin farzları kaçtır?;Rapor;Yeni sıralama;2;"))
        assertTrue(csv.contains("\"Model; A\""))
    }

    @Test fun gecmisGidipGelir() {
        val g = listOf(AramaOlcumu.Gecmis("2026-12-19", "1.25.0", "EmbeddingGemma", "YENI", 9, 6, 8, 0.55, 1, 1))
        assertEquals(g, AramaOlcumu.gecmisOku(AramaOlcumu.gecmisYaz(g)))
        assertTrue(AramaOlcumu.gecmisOku("bozuk").isEmpty())
    }

    /** 1.24.1 kayıtları 1.25.0'da okunur (denetim 1.25.0): ayar anahtarları ve soru JSON'u. */
    @Test fun eskiKayitlarOkunur() {
        assertEquals(AramaOlcumu.Yontem.SOZLUK, AramaOlcumu.Yontem.ayardan(null, eskiYeni = true, eskiSozluk = true))
        assertEquals(AramaOlcumu.Yontem.YENI, AramaOlcumu.Yontem.ayardan(null, eskiYeni = true, eskiSozluk = false))
        assertEquals(AramaOlcumu.Yontem.ESKI, AramaOlcumu.Yontem.ayardan(null, eskiYeni = false, eskiSozluk = true))
        assertEquals(AramaOlcumu.Yontem.CESIT, AramaOlcumu.Yontem.ayardan("CESIT", eskiYeni = false, eskiSozluk = false))
        assertEquals(AramaOlcumu.Yontem.ESKI, AramaOlcumu.Yontem.ayardan("YOK_BOYLE", eskiYeni = false, eskiSozluk = false))
        val eski = """[{"soru":"Meshin müddeti nedir?","beklenen":[{"kitap":"k1","sayfalar":[85.0,86.0]}]},{"soru":"Kontrol?","beklenen":[]}]"""
        val l = AramaOlcumu.oku(eski)
        assertEquals(2, l.size)
        assertEquals(AramaOlcumu.Grup.AYAR, l[0].grup)
        assertEquals("", l[0].ibare)
        assertEquals(setOf(85, 86), l[0].beklenen.single().sayfalar)
        assertTrue(l[1].kontrol)
        val yeni = l.map { it.copy(ibare = "يوما وليلة", grup = AramaOlcumu.Grup.RAPOR) }
        assertEquals(yeni, AramaOlcumu.oku(AramaOlcumu.yaz(yeni)))
    }
}

