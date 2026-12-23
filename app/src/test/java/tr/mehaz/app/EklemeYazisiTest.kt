package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** Kütüphane'nin üstündeki ekleme satırı (3.3.1, K86). */
class EklemeYazisiTest {
    @Test fun sayfa_ve_sure() {
        assertEquals("120 / 1.300 sayfa · 3 dk", eklemeYazisi("OCR · metin", "120/1.300 · 3 dk"))
        assertEquals("2 / 5 fotoğraf", eklemeYazisi("OCR ile okunuyor", "2/5 fotoğraf"))
    }

    @Test fun sayi_yoksa_adimin_adi() {
        assertEquals("Dosya kopyalanıyor", eklemeYazisi("Dosya kopyalanıyor", null))
        assertEquals("Yazılıyor", eklemeYazisi("Yazılıyor", "Başlıyor…"))
        assertEquals("Ekleniyor", eklemeYazisi(null, null))
    }
}
