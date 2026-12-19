package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Künye ve ilim dalı tahmini (K73): yalnız başlık, dosya adı, içindekiler ve yerel sözlük; uydurma yok. */
class KunyeTahminiTest {

    private fun dal(ad: String) = KunyeTahmini.tahmin(ad, null, emptyList()).dal

    @Test fun basliktakiKelimeyleDalSecilir() {
        assertEquals("cat-02", dal("Kur'an_Tefsiri.pdf"))
        assertEquals("cat-03", dal("Hadis Tarihi.pdf"))
        assertEquals("cat-06-04", dal("Peygamberler Tarihi.txt"))
        assertEquals("cat-07-03", dal("Osmanlı Tarihi.txt"))
        assertEquals("cat-04-08", dal("Fıkıh Usulü.md"))
        assertEquals("cat-04-07", dal("Büyük İslam İlmihali.pdf"))
        assertEquals("cat-01-02", dal("Kur'an-ı Kerim Meali.pdf"))
        assertEquals("cat-03-04", dal("Riyazü's-Salihin (1).pdf"))
        assertEquals("cat-09-01", dal("Emsile ve Bina.pdf"))
        assertEquals("cat-02", dal("تفسير ابن كثير.pdf"))
        assertEquals("cat-10-02", dal("Osmanlıca Sözlük.pdf"))
        assertEquals("cat-04-08", dal("أصول الفقه.txt"))
    }

    @Test fun zayifIpucundaDalBosOneriVar() {
        val k = KunyeTahmini.tahmin("Tarih.pdf", null, emptyList())
        assertNull(k.dal)
        assertEquals("cat-07", k.dalOnerisi)
        val bos = KunyeTahmini.tahmin("Notlarım.txt", null, emptyList())
        assertNull(bos.dal)
        assertNull(bos.dalOnerisi)
        // "tez" tam kelime: "tezkire" Diğer › Makale ve Tez sayılmaz.
        assertEquals("cat-11-02", dal("Tezkire.pdf"))
    }

    @Test fun icindekilerZayifIsaret() {
        val k = KunyeTahmini.tahmin("kitap.pdf", null, listOf("BİRİNCİ BÖLÜM: NAMAZ", "ABDEST", "ORUÇ"))
        assertNull(k.dal)
        assertEquals("cat-04", k.dalOnerisi)
        val g = KunyeTahmini.tahmin("Şerh.pdf", null, listOf("Hadis usulü", "Mustalah"))
        assertNull(g.dal)
        assertEquals("cat-03", g.dalOnerisi)
    }

    @Test fun dosyaAdindanMuellifVeEserAdi() {
        val a = KunyeTahmini.tahmin("Elmalılı Hamdi Yazır - Hak Dini Kur'an Dili.pdf", null, emptyList())
        assertEquals("Hak Dini Kur'an Dili", a.baslik)
        assertEquals("Elmalılı Hamdi Yazır", a.muellif)
        assertEquals("cat-02", a.dal)
        val b = KunyeTahmini.tahmin("Uydurma Müellif Adı - Büyük İlmihal.pdf", null, emptyList())
        assertEquals("Büyük İlmihal", b.baslik)
        assertEquals("Uydurma Müellif Adı", b.muellif)
        // Cilt, ders notu ya da rakam içeren taraf müellif sayılmaz.
        for (ad in listOf("Kur'an Tefsiri - Cilt 1.pdf", "Fıkıh Usulü - Ders Notları.pdf", "Büyük İlmihal - yeni baskı.pdf")) {
            val k = KunyeTahmini.tahmin(ad, null, emptyList())
            assertNull(ad, k.muellif)
            assertEquals(KunyeTahmini.dosyaAdindanBaslik(ad), k.baslik)
        }
        // İki taraf da belirsizse dosya adı olduğu gibi başlık olur, müellif boş kalır.
        val c = KunyeTahmini.tahmin("Birinci Kısım - İkinci Kısım.txt", null, emptyList())
        assertEquals("Birinci Kısım - İkinci Kısım", c.baslik)
        assertNull(c.muellif)
    }

    @Test fun markdownBasligiOnceGelir() {
        val k = KunyeTahmini.tahmin("not_1.md", "Akaid Dersleri", emptyList())
        assertEquals("Akaid Dersleri", k.baslik)
        assertEquals("cat-05", k.dal)
    }

    @Test fun dosyaAdiTemizligi() {
        assertEquals("Uydurma Eser", KunyeTahmini.dosyaAdindanBaslik("Uydurma_Eser (2).PDF"))
        assertEquals("Adsız belge", KunyeTahmini.dosyaAdindanBaslik(".txt"))
    }

    @Test fun katlama() {
        assertEquals("kuran i kerim", KunyeTahmini.katla("Kur’ân-ı Kerîm"))
        assertEquals("fikih usulu", KunyeTahmini.katla("FIKIH USÛLÜ"))
        assertEquals("فقه", KunyeTahmini.katla("الفِقْه"))
    }
}
