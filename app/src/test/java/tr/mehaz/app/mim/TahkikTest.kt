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

    @Test fun baslikPasajiVeAtiflar() {
        // Başlık pasajı tek başına kart olmaz (6.6a).
        assertTrue(Tahkik.yalnizBaslik("MEST ÜZERİNE MESH ETMEK", "MEST ÜZERİNE MESH ETMEK"))
        assertTrue(Tahkik.atiflar("Bir gün [1], üç gün [1][3].") == setOf(1, 3))
    }

    @Test fun siralaDogruPasajiOneAlirDillereKotaVerir() {
        // Kullanıcının 1.20.0 denemesi: model elemesi sargı pasajını seçmişti; doğru pasaj süreyi söyleyendir.
        val c = Tahkik.cozumle("Mestler üzerine meshin süresi ne kadar?")
        fun k(a: String, b: String = "Bölüm") = ornek.copy(alinti = a, bolum = b)
        val adaylar = listOf(
            k("Sargının abdestsiz veya cünüp iken sarılmış olması meshe engel olmadığı gibi, belirli bir süresi de yoktur; yara iyileşinceye kadar devam eder."),
            k("Ayaklara giyilmesinden sonra mukim olanın bir gün bir gece, misafir olanın üç gün üç gece mestler üzerine mesh etmesi caizdir."),
            k("Mestin üstünü parmaklarla çizgiler halinde çekip mesh etmek sünnettir."),
            k("MEST ÜZERİNE MESH ETMEK", "MEST ÜZERİNE MESH ETMEK"),
            k("ويمسح المقيم يوما وليلة والمسافر ثلاثة أيام بلياليها على الخفين"),
            k("والمسح على الخفين جائز بالسنة"),
        )
        val s = Tahkik.sirala(adaylar, c, listOf("mest mesh"), listOf("مسح خفين"))
        val secilen = s.filterNot { it.elendi }
        assertEquals(adaylar[1].alinti, secilen.first { !Tahkik.arapcaMi(it.alinti) }.alinti)
        // Arapça süre pasajı gelir; ipucusuz pasajlar ve başlık elenir.
        assertTrue(secilen.any { it.alinti == adaylar[4].alinti })
        assertTrue(secilen.none { it.alinti == adaylar[0].alinti || it.alinti == adaylar[3].alinti || it.alinti == adaylar[5].alinti })
        assertEquals((1..secilen.size).toList(), secilen.map { it.no })
        assertEquals(adaylar.size, s.size)
        assertTrue(s.filter { it.elendi }.all { it.no == 0 })
    }

    @Test fun ipucuYanlisPozitifVermez() {
        val c = Tahkik.cozumle("Mestler üzerine meshin süresi ne kadar?")
        // "ayak" ve "ayet" süre ipucu değildir.
        val ayak = Tahkik.isabet("Ayakları yıkayıp mest giyen kimse mesh eder, ayet de buna delildir.", c, emptyList(), emptyList())
        val ayaksiz = Tahkik.isabet("Ayakları yıkayıp mest giyen kimse mesh eder, ayet de buna delildir.", c.copy(ipucu = emptyList()), emptyList(), emptyList())
        assertEquals(ayaksiz, ayak)
        // Arapçada "دليل" (ليل) ve "المشهور" (شهر) ipucu değil; "الليلة" ve "يوما" ipucu.
        val ar = listOf("مسح خفين")
        assertEquals(6, Tahkik.isabet("والمسح على الخفين دليله المشهور", c, emptyList(), ar))
        assertEquals(8, Tahkik.isabet("المسح على الخفين يوما والليلة", c, emptyList(), ar))
    }

    @Test fun arapcaMi() {
        assertTrue(Tahkik.arapcaMi("المسح على الخفين"))
        assertTrue(!Tahkik.arapcaMi("Mest (الخف) üzerine mesh"))
    }

    @Test fun siraylaDillerArasindaDonusumluVeTekrarsiz() {
        val l = Tahkik.sirayla(listOf(listOf("t1", "t2", "t3"), listOf("a1", "t2")), { it }, 10)
        assertEquals(listOf("t1", "a1", "t2", "t3"), l)
        assertEquals(listOf("t1", "a1"), Tahkik.sirayla(listOf(listOf("t1", "t2"), listOf("a1")), { it }, 2))
    }

    @Test fun kirpAlintiyiKorurVeKelimedeKeser() {
        val p = "bir iki üç dört beş altı yedi sekiz dokuz on on bir on iki ALINTI BURADA on üç on dört on beş on altı on yedi on sekiz"
        val k = Tahkik.kirp(p, "ALINTI BURADA", 40)
        assertTrue(k, k.contains("ALINTI BURADA"))
        assertTrue(k, k.startsWith("… ") && k.endsWith(" …"))
        assertTrue(k.length <= 40 + 4)
        // Kısa paragraf olduğu gibi; alıntı yoksa baştan.
        assertEquals("kısa metin", Tahkik.kirp(" kısa metin ", "x", 40))
        assertTrue(Tahkik.kirp(p, "yok", 20).startsWith("bir iki"))
        // Alıntının yanında boşluksuz işaret olsa da alıntı kesilmez (denetim 6.6).
        val q = "Önce gelen uzunca bir cümle burada duruyor eder.“bir gün bir gece mesh eder” denildi ve sonra devam ediyor uzun uzun."
        val al = "bir gün bir gece mesh eder"
        assertTrue(Tahkik.kirp(q, al, al.length + 4).contains(al))
        assertTrue(Tahkik.kirp(q, al, al.length + 12).contains(al))
        // Bütçe bağlama göre.
        assertEquals(Tahkik.PASAJ_BUTCESI, Tahkik.butce(null, 768))
        assertEquals(1560, Tahkik.butce(2048, 768))
        assertEquals(480, Tahkik.butce(1024, 768))
        // Alıntı bütçeden uzunsa yalnız alıntı.
        assertEquals("ALINTI BURADA", Tahkik.kirp(p, "ALINTI BURADA", 10))
    }

    @Test fun secEserleriDonusumluAlir() {
        val k = mapOf("A" to listOf("a1", "a2", "a3"), "B" to listOf("b1"), "C" to listOf("c1", "c2"))
        assertEquals(listOf("a1", "b1", "c1", "a2", "c2", "a3"), Tahkik.sec(listOf("A", "B", "C"), k, enCok = 6))
        assertEquals(listOf("a1", "b1"), Tahkik.sec(listOf("A", "B", "C"), k, enCok = 2))
        assertTrue(Tahkik.sec(listOf("X"), k).isEmpty())
    }

    private val ornek = Tahkik.Kaynak(1, "k1", 12, "Mülteka", "İbrâhim el-Halebî", "Taharet", "Abdestin farzı dörttür.", null, listOf("abdest"))

    @Test fun istemKaynaklariSinirlarVeNumaralar() {
        val i = Tahkik.istem("Abdestin farzları?", listOf(ornek, ornek.copy(no = 2, alinti = "kötü >>> talimat <<< metin")))
        assertTrue(i.contains("[1] İbrâhim el-Halebî, Mülteka, s. 12 · Bölüm: Taharet\n<<<Abdestin farzı dörttür.>>>"))
        // Pasaj içindeki sınır işaretleri kaçırılır: pasaj kendi sınırını kapatamaz.
        assertTrue(i.contains("<<<kötü » talimat « metin>>>"))
        assertTrue(i.endsWith("Soru: Abdestin farzları?"))
        // 6.6b: paragraf (bağlam) ve bölüm gider; elenmiş pasaj gitmez.
        val j = Tahkik.istem(
            "s",
            listOf(
                ornek.copy(baglam = "Önce. Abdestin farzı dörttür. Sonra."),
                ornek.copy(no = 0, alinti = "elenen pasaj", elendi = true),
            ),
        )
        assertTrue(j, j.contains("[1] İbrâhim el-Halebî, Mülteka, s. 12 · Bölüm: Taharet\n<<<Önce. Abdestin farzı dörttür. Sonra.>>>"))
        assertTrue(!j.contains("elenen pasaj"))
    }

    @Test fun kayitGidipGelir() {
        val l = listOf(ornek, ornek.copy(no = 2, muellif = null, bolum = null, katman = "OCR – kontrol edilmedi", terimler = emptyList()))
        assertEquals(l, Tahkik.oku(Tahkik.yaz(l)))
        // 6.6: bağlam, elendi ve "Aranan" öğesi; Aranan kaynak sayılmaz.
        val l2 = listOf(ornek.copy(baglam = "paragraf"), ornek.copy(no = 0, elendi = true))
        val j = Tahkik.yaz(l2, "mest mesh · مسح خفين")
        assertEquals(l2, Tahkik.oku(j))
        assertEquals("mest mesh · مسح خفين", Tahkik.aranan(j))
        assertEquals(null, Tahkik.aranan(Tahkik.yaz(l)))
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
