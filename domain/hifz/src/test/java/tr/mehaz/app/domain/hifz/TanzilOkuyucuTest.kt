package tr.mehaz.app.domain.hifz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TanzilOkuyucuTest {

    private fun reddedilir(baytlar: ByteArray, icerir: String) {
        try {
            TanzilOkuyucu.oku(baytlar)
            fail("kabul edilmemeliydi")
        } catch (e: TanzilHatasi) {
            assertTrue("mesaj: ${e.message}", e.message!!.contains(icerir))
        }
    }

    @Test fun numaraliBicim() {
        val baytlar = UydurmaTanzil.numarali()
        val p = TanzilOkuyucu.oku(baytlar)
        assertEquals(6236, p.ayetler.size)
        assertEquals(UydurmaTanzil.ayetler(), p.ayetler)
        assertEquals("uthmani", p.tur)
        assertEquals("Tanzil Quran Text (Uthmani, Version 1.1)", p.baslik)
        assertTrue(p.lisansBildirimi.contains("License: Creative Commons Attribution 3.0"))
        assertEquals(TanzilOkuyucu.ozet(baytlar), p.sha256)
        assertEquals(64, p.sha256.length)
    }

    @Test fun crlfVeBomKabul() {
        val baytlar = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + UydurmaTanzil.numarali(satirSonu = "\r\n")
        val p = TanzilOkuyucu.oku(baytlar)
        assertEquals(UydurmaTanzil.ayetler(), p.ayetler)
    }

    @Test fun duzBicim() {
        val p = TanzilOkuyucu.oku(UydurmaTanzil.duz())
        assertEquals(UydurmaTanzil.ayetler(), p.ayetler)
        assertEquals("simple", p.tur)
    }

    @Test fun xmlBicim() {
        val p = TanzilOkuyucu.oku(UydurmaTanzil.xml())
        assertEquals(6236, p.ayetler.size)
        assertEquals(UydurmaTanzil.BESMELE, p.ayetler[0].metin)
        // XML'de besmele ayrı nitelik; ayet metni besmelesizdir ve öyle saklanır
        assertEquals(UydurmaTanzil.metin(2, 1).removePrefix(UydurmaTanzil.BESMELE + " "), p.ayetler[7].metin)
        assertEquals(UydurmaTanzil.metin(114, 6), p.ayetler.last().metin)
        assertTrue(p.lisansBildirimi.contains("Tanzil Project"))
    }

    @Test fun eksikFazlaTekrarReddedilir() {
        val a = UydurmaTanzil.ayetler()
        reddedilir(UydurmaTanzil.numarali(a.filterNot { it.sure == 2 && it.ayet == 255 }), "ilk eksik: 2:255")
        reddedilir(UydurmaTanzil.numarali(a + TanzilAyet(2, 287, "نص")), "2:287 geçersiz")
        reddedilir(UydurmaTanzil.numarali(a + a[5]), "1:6 iki kez")
        reddedilir(UydurmaTanzil.numarali(a + TanzilAyet(115, 1, "نص")), "115. sure yok")
    }

    @Test fun metinDenetimi() {
        val a = UydurmaTanzil.ayetler().toMutableList()
        a[10] = a[10].copy(metin = "In the name")
        reddedilir(UydurmaTanzil.numarali(a), "Arapça değil")
        a[10] = a[10].copy(metin = "نص abc")
        reddedilir(UydurmaTanzil.numarali(a), "Latin harf")
        a[10] = a[10].copy(metin = "   ")
        reddedilir(UydurmaTanzil.numarali(a), "boş")
    }

    @Test fun bildirimsizVeBozukDosyaReddedilir() {
        reddedilir(UydurmaTanzil.numarali(bildirim = null), "lisans bildirimi")
        reddedilir(byteArrayOf(), "boş")
        reddedilir(byteArrayOf(0xC3.toByte(), 0x28, 0x41), "UTF-8")
        reddedilir("merhaba dünya\n".toByteArray(), "1 satır")
        reddedilir("1|1|نص\nنص\n".toByteArray(), "karışık")
        reddedilir("<html><body>x</body></html>".toByteArray(), "XML'de ayet yok")
        reddedilir(ByteArray(TanzilOkuyucu.EN_BUYUK_BAYT + 1) { 0x20 }, "çok büyük")
    }
}
