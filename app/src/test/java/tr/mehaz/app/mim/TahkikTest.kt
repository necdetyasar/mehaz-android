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
        // Dört kelimede iki eksikliler de denenir; en az iki kelime kalır.
        val d4 = Tahkik.denemeler(listOf("a", "b", "c", "d"))
        assertEquals(1 + 4 + 6, d4.size)
        assertTrue(d4.all { it.size >= 2 })
    }

    @Test fun miktarSorusundaSureKelimeleriIpucuOlur() {
        // Kullanıcının örneği (14.12.2026): yalnız süreyi söyleyen pasaj gelmeli.
        val c = Tahkik.cozumle("mestler üzerine mesh etmenin vakit kaç saattir")
        assertEquals(listOf("mest", "mesh"), c.zorunlu)
        assertTrue("gun" in c.ipucu && "gece" in c.ipucu)
        // "Namazın vakitleri" bir miktar sorusu değil: vakit aranır.
        assertEquals(listOf("namaz", "vakit"), Tahkik.cozumle("Namazın vakitleri").zorunlu)
    }

    @Test fun enIsabetlilerIlgisizVeBaslikPasajlariniAtar() {
        val c = Tahkik.cozumle("mestler üzerine mesh etmenin vakit kaç saattir")
        val adaylar = listOf(
            "Ayaklara giyilmesinden sonra bir hades halinden itibaren ab-destte, mukim olanın bir gün bir gece, misafir olanın üç gün üç gece mestler üzerine mesh etmesi caizdir." to "D. MESTLER ÜZERİNE MESH ETMEK",
            "Meshin en iyi şekli şöyledir: Her iki eli ıslattıktan sonra parmakları açık tutarak sağ eli üstten koyup çekip mesh etmektir." to "MESHİ BOZAN ŞEYLER",
            "Mestin üstünü ve altını parmaklarla çizgiler halinde çekip mesh etmek sünnettir." to "E. GUSUL VE AHKAMI",
            "MEST ÜZERİNE MESH ETMEK" to "MEST ÜZERİNE MESH ETMEK",
            "Bir kimse, ayağına bir deri sarar ve onu mest yerine kullanırsa bu mest sayılmadığından üzerine mesh etmek caiz değildir." to "MESHİN FARZI",
        )
        val s = Tahkik.enIsabetliler(adaylar, c, { it.first }, { it.second })
        assertEquals(listOf(adaylar[0]), s)
        // Başlık pasajı tek başına kalsa da kart olmaz.
        assertTrue(Tahkik.yalnizBaslik("MEST ÜZERİNE MESH ETMEK", "MEST ÜZERİNE MESH ETMEK"))
        assertTrue(Tahkik.atiflar("Bir gün [1], üç gün [1][3].") == setOf(1, 3))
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
        // K59: Tahkik ve Mütalaa Sor'da birleşti; eski kayıtlar da Sor etiketiyle görünür.
        assertEquals("Sor · 3 kaynaktan", Tahkik.etiket("tahkik", 3))
        assertEquals("Sor · 1 kaynaktan", Tahkik.etiket("mutalaa", 1))
        assertEquals("Sor · 2 kaynaktan · Mim'in özeti, doğrulanmadı", Tahkik.modelEtiketi("tahkik", 2))
        assertEquals("Sor · kaynak aranıyor", Tahkik.aramaEtiketi("tahkik"))
        assertEquals("Bkz. [1], [2] ve [?]; [?].", Tahkik.atiflariDuzelt("Bkz. [1], [2] ve [5]; [0].", 2))
    }
}
