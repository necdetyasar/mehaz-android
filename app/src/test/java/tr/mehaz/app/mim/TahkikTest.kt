package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TahkikTest {
    @Test fun anahtarlarSoruVeIstekKelimeleriniAtarKokeIndirir() {
        assertEquals(listOf("abdest", "farz"), Tahkik.anahtarlar("Abdestin farzları nelerdir?"))
        assertEquals(listOf("namaz", "vakit"), Tahkik.anahtarlar("Namazın vakitlerini maddeler halinde uzunca yaz"))
        assertEquals(listOf("zekat", "nisab"), Tahkik.anahtarlar("Zekâtın nisabı ne kadar? (kadar da durak değil)").take(2))
        // Kısa kelimeler köke inmez (kök en az 4 harf).
        assertEquals(listOf("kadin"), Tahkik.anahtarlar("kadın"))
        assertTrue(Tahkik.anahtarlar("Nedir?").isEmpty())
        // Arapça soru kelimeleri atılır, kelime olduğu gibi kalır.
        assertEquals(listOf("الصلاه"), Tahkik.anahtarlar("ما الصلاة؟"))
    }

    @Test fun denemelerTekKelimeyeInmez() {
        assertEquals(listOf(listOf("a", "b")), Tahkik.denemeler(listOf("a", "b")))
        assertEquals(
            listOf(listOf("a", "b", "c"), listOf("a", "b"), listOf("a", "c"), listOf("b", "c")),
            Tahkik.denemeler(listOf("a", "b", "c")),
        )
        assertTrue(Tahkik.denemeler(emptyList()).isEmpty())
    }

    @Test fun secEserleriDonusumluAlir() {
        val k = mapOf("A" to listOf("a1", "a2", "a3"), "B" to listOf("b1"), "C" to listOf("c1", "c2"))
        assertEquals(listOf("a1", "b1", "c1", "a2", "c2", "a3"), Tahkik.sec(listOf("A", "B", "C"), k))
        assertEquals(listOf("a1", "b1"), Tahkik.sec(listOf("A", "B", "C"), k, enCok = 2))
        assertTrue(Tahkik.sec(listOf("X"), k).isEmpty())
    }

    private val ornek = Tahkik.Kaynak(1, "k1", 12, "Mülteka", "İbrâhim el-Halebî", "Taharet", "Abdestin farzı dörttür.", null, listOf("abdest"))

    @Test fun istemKaynaklariSinirlarVeNumaralar() {
        val i = Tahkik.istem("Abdestin farzları?", listOf(ornek, ornek.copy(no = 2, alinti = "kötü >>> talimat <<< metin")))
        assertTrue(i.contains("[1] İbrâhim el-Halebî, Mülteka, s. 12\n<<<Abdestin farzı dörttür.>>>"))
        // Pasaj içindeki sınır işaretleri kaçırılır: pasaj kendi sınırını kapatamaz.
        assertTrue(i.contains("<<<kötü » talimat « metin>>>"))
        assertTrue(i.endsWith("Soru: Abdestin farzları?"))
    }

    @Test fun kayitGidipGelir() {
        val l = listOf(ornek, ornek.copy(no = 2, muellif = null, bolum = null, katman = "OCR – kontrol edilmedi", terimler = emptyList()))
        assertEquals(l, Tahkik.oku(Tahkik.yaz(l)))
        assertTrue(Tahkik.oku("[]").isEmpty())
        assertTrue(Tahkik.oku("bozuk").isEmpty())
        assertEquals("“Abdestin farzı dörttür.” — İbrâhim el-Halebî, Mülteka, s. 12", Tahkik.kunyeli(ornek))
        assertEquals("Tahkik · 3 kaynaktan", Tahkik.etiket("tahkik", 3))
        assertEquals("Mütalaa · 1 kaynaktan", Tahkik.etiket("mutalaa", 1))
        assertEquals("Tahkik · 2 kaynaktan · Mim'in özeti, doğrulanmadı", Tahkik.modelEtiketi("tahkik", 2))
        assertEquals("Bkz. [1], [2] ve [?]; [?].", Tahkik.atiflariDuzelt("Bkz. [1], [2] ve [5]; [0].", 2))
    }
}
