package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun siralaKelimeVeAnlamiBirlestirirDillereKotaVerir() {
        // Kullanıcının 1.20.0 denemesi: doğru pasaj süreyi söyleyendir. K63: Arapça pasaj anlamla gelir (sözlük yok).
        val c = Tahkik.cozumle("Mestler üzerine meshin süresi ne kadar?")
        fun k(a: String, b: String = "Bölüm", benzerlik: Double? = null, dil: String? = null) =
            ornek.copy(alinti = a, bolum = b, benzerlik = benzerlik, kitapDili = dil)
        val adaylar = listOf(
            k("Sargının abdestsiz veya cünüp iken sarılmış olması meshe engel olmadığı gibi, belirli bir süresi de yoktur; yara iyileşinceye kadar devam eder."),
            k("Ayaklara giyilmesinden sonra mukim olanın bir gün bir gece, misafir olanın üç gün üç gece mestler üzerine mesh etmesi caizdir.", benzerlik = 0.61),
            k("Mestin üstünü parmaklarla çizgiler halinde çekip mesh etmek sünnettir.", benzerlik = 0.52),
            k("MEST ÜZERİNE MESH ETMEK", "MEST ÜZERİNE MESH ETMEK"),
            k("ويمسح المقيم يوما وليلة والمسافر ثلاثة أيام بلياليها على الخفين", benzerlik = 0.55, dil = "ar"),
            k("والمسح على الخفين جائز بالسنة عند عامة الفقهاء", benzerlik = 0.50, dil = "ar"),
        )
        val s = Tahkik.sirala(adaylar, c)
        val secilen = s.filterNot { it.elendi }
        assertEquals(Tahkik.EN_COK_KAYNAK, secilen.size)
        assertEquals(adaylar[1].alinti, secilen.first().alinti)
        // Arapça süre pasajı gelir (anlam + ipucu); başlık ve sargı pasajı gelmez.
        assertTrue(secilen.any { it.alinti == adaylar[4].alinti })
        assertTrue(secilen.none { it.alinti == adaylar[0].alinti || it.alinti == adaylar[3].alinti })
        assertEquals((1..secilen.size).toList(), secilen.map { it.no })
        assertEquals(adaylar.size, s.size)
        assertTrue(s.filter { it.elendi }.all { it.no == 0 })
    }

    @Test fun turkceKitaptakiArapcaAlintiTurkceSayilir() {
        val k = ornek.copy(alinti = "قرأ جماعة وأرجلكم بالنصب فدل على أن الأرجل مغسولة", kitapDili = "tr")
        assertTrue(!k.arapcaKaynak)
        assertTrue(ornek.copy(alinti = "قرأ جماعة وأرجلكم بالنصب").arapcaKaynak)
    }

    @Test fun ipucuYanlisPozitifVermez() {
        val c = Tahkik.cozumle("Mestler üzerine meshin süresi ne kadar?")
        // "ayak" ve "ayet" süre ipucu değildir.
        val m = "Ayakları yıkayıp mest giyen kimse mesh eder, ayet de buna delildir."
        assertEquals(Tahkik.isabet(m, c.copy(ipucu = emptyList())), Tahkik.isabet(m, c))
        // Arapçada "دليل" (ليل) ve "المشهور" (شهر) ipucu değil; "الليلة" ve "يوما" ipucu. Arapçada kelime puanı yok (K63).
        assertEquals(0, Tahkik.isabet("والمسح على الخفين دليله المشهور", c))
        assertEquals(2, Tahkik.isabet("المسح على الخفين يوما والليلة", c))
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

    @Test fun konuKapisiSeyrekKelimeyiTasimayanTurkceAdayiSecmez() {
        // 1.23.1 deneme: misvak sorusunda anlamca yakın mest pasajları misvak pasajını geçti.
        val c = Tahkik.cozumle("Misvak kullanmanın hükmü ve vakitleri nedir?")
        fun k(a: String, benzerlik: Double? = null, dil: String? = null) = ornek.copy(alinti = a, benzerlik = benzerlik, kitapDili = dil)
        val adaylar = listOf(
            k("Ben diyorum ki, mestin kenarlarını mesh etmenin hükmü, mestin altını mesh etmenin hükmü gibidir.", 0.50),
            k("Ayaklara giyilmesinden sonra mukim olanın bir gün bir gece mesh etmesi caizdir, vakit bundan ibarettir.", 0.49),
            k("Namaz için ve ağız kokusu değiştiğinde misvak kullanmak çok sevaplıdır."),
            k("والسواك سنة مؤكدة عند كل صلاة", 0.41, "ar"),
        )
        val secilen = Tahkik.sirala(adaylar, c, ayirt = setOf("misvak")).filterNot { it.elendi }
        assertEquals(adaylar[2].alinti, secilen.first { !it.arapcaKaynak }.alinti)
        assertTrue(secilen.none { it.alinti == adaylar[0].alinti || it.alinti == adaylar[1].alinti })
        assertTrue(secilen.any { it.arapcaKaynak })
        // Seyrek kelime hiçbir Türkçe adayda yoksa kapı uygulanmaz.
        assertTrue(Tahkik.sirala(adaylar.take(2), c, ayirt = setOf("misvak")).any { !it.elendi })
    }

    @Test fun cevapYokYalnizKisaRetCevabinda() {
        assertTrue(Tahkik.cevapYok("Verilen kaynak pasajlarında misvak kullanmanın hükmü ve vakitleri hakkında bilgi bulunmamaktadır. [1][2]"))
        assertTrue(Tahkik.cevapYok("Pasajlarda bu konu yer almıyor."))
        assertTrue(!Tahkik.cevapYok("Mukim bir gün bir gece, misafir üç gün üç gece mesh eder [1]. Sargının süresi ise pasajlarda yer almıyor [2]. Mest temiz olmalıdır [1]."))
        assertTrue(!Tahkik.cevapYok("Abdestte niyet farzdır [1]."))
        // Denetim 1.23.1: içerikli cümlesi olan ya da pasajdan söz etmeyen cevap "cevap yok" sayılmaz.
        assertTrue(!Tahkik.cevapYok("Misvak kullanmak sünnettir [1]. Vakitleri hakkında pasajlarda bilgi yok."))
        assertTrue(!Tahkik.cevapYok("Niyet farz değildir; bu konuda başka şart açıkça belirtilmemiştir [1]."))
        assertEquals("Bilgi bulunmamaktadır.", Tahkik.atiflariSil("Bilgi bulunmamaktadır [1][2]."))
    }

    @Test fun kartAlintisiCevabinDayandigiCumle() {
        val baglam = "Necaset açısından domuzun hükmü köpeğin hükmü gibidir. Köpeğin dokunup necis ettiği nesne, bir defası " +
            "toprakla olmak üzere yedi defa su ile yıkanmalıdır. Sütten başka bir şeyle beslenmeyen erkek çocuğun idrarı serpmekle temizlenir."
        val k = ornek.copy(no = 1, alinti = "Necaset açısından domuzun hükmü köpeğin hükmü gibidir.", baglam = baglam)
        val l = Tahkik.alintiyiCevabaGore(listOf(k), "Köpeğin dokunduğu kap, bir defası toprakla olmak üzere yedi defa yıkanır [1].")
        assertEquals("Köpeğin dokunup necis ettiği nesne, bir defası toprakla olmak üzere yedi defa su ile yıkanmalıdır.", l[0].alinti)
        assertTrue(baglam.contains(l[0].alinti))
        // Kırpılmış paragrafın "…" ile kesik baş parçası alıntı olmaz (denetim 1.23.1: "Şafiilere göre" düşmesin).
        val kesik = ornek.copy(no = 1, alinti = "Başka bir şey.", baglam = "… ise niyet farzdır ve abdestin başında kalple yapılır. Başka bir hüküm daha vardır ki uzundur…")
        assertEquals(kesik.alinti, Tahkik.alintiyiCevabaGore(listOf(kesik), "Niyet farzdır ve abdestin başında kalple yapılır [1].")[0].alinti)
        // Atıf yoksa, elenmişse ya da Arapça kaynakta değişmez.
        assertEquals(k.alinti, Tahkik.alintiyiCevabaGore(listOf(k), "Köpek yedi defa yıkanır [2].")[0].alinti)
        assertEquals(k.alinti, Tahkik.alintiyiCevabaGore(listOf(k.copy(kitapDili = "ar")), "Köpek toprakla yedi defa yıkanır [1].")[0].alinti)
    }

    @Test fun adayNotuArapcaSebebiniDogruSoyler() {
        val tr = ornek.copy(benzerlik = 0.52)
        val ar = ornek.copy(alinti = "والسواك سنة", kitapDili = "ar", benzerlik = 0.41)
        assertEquals("Bulunan aday pasaj: Türkçe 1, Arapça 1 · en yakın anlam 0,52 · en yakın Arapça 0,41.", Tahkik.adayNotu(listOf(tr, ar), true, 1, 0.41))
        assertTrue(Tahkik.adayNotu(listOf(tr), true, 1, 0.22).endsWith("(Arapça pasajlar soruya yeterince yakın değil)."))
        assertTrue(Tahkik.adayNotu(listOf(tr), true, 1, 0.35).contains("kanıt olarak alınmadı"))
        assertTrue(Tahkik.adayNotu(listOf(tr), true, 0, null).endsWith("(kapsamda Arapça kitap yok)."))
        assertTrue(Tahkik.adayNotu(listOf(tr), true, 1, null).contains("anlam dizini hazır değil"))
        assertTrue(Tahkik.adayNotu(listOf(tr), false, 1, null).contains("anlam modeli yok"))
    }

    /** 1.24.0 (K66): "Aç" alıntıyı köprünün kabul ettiği normalize ifade olarak gönderir (tam + ilk 6 kelime). */
    @Test fun acmaTerimleriAlintiyiTasir() {
        val k = ornek.copy(alinti = "… Abdestin farzı dörttür: yüzü yıkamak, kolları dirseklerle yıkamak … başı mesh etmek")
        val t = Tahkik.acmaTerimleri(k)
        assertEquals(2, t.size)
        assertTrue(t.all { tr.mehaz.app.okuyucu.Kopru.aramaTerimleri(listOf(it)) == listOf(it) })
        assertTrue(t[0].startsWith(t[1]))
        assertTrue(!t[0].contains("mesh"))
        val uzun = ornek.copy(alinti = (1..120).joinToString(" ") { "kelime$it" })
        assertTrue(Tahkik.acmaTerimleri(uzun)[0].length <= 200)
        // Tek kelimelik alıntıda aranan terimler kalır.
        assertEquals(listOf("abdest"), Tahkik.acmaTerimleri(ornek.copy(alinti = "Abdest")))
    }

    @Test fun kunyeCiltVeBaskiyla() {
        assertEquals("“Abdestin farzı dörttür.” — İbrâhim el-Halebî, Mülteka, 1. cilt, Beyrut 1994, s. 12", Tahkik.kunyeli(ornek, "1. cilt", "Beyrut 1994"))
        assertEquals("“Abdestin farzı dörttür.” — İbrâhim el-Halebî, Mülteka, s. 12", Tahkik.kunyeli(ornek, " ", null))
    }

    @Test fun kitapKitapVeIstekNotu() {
        val l = listOf(
            ornek.copy(no = 1, kitap = "a"), ornek.copy(no = 2, kitap = "b"), ornek.copy(no = 3, kitap = "a"),
            ornek.copy(no = 0, kitap = "c", elendi = true),
        )
        val k = Tahkik.kitapKitap(l)
        assertEquals(listOf("a", "a", "b", "c"), k.map { it.kitap })
        assertEquals(listOf(1, 2, 3, 0), k.map { it.no })
        assertEquals("Sor · Tahric · 3 kaynaktan", Tahkik.etiket("tahkik", 3, IstekTuru.TAHRIC))
        assertEquals("Sor · 3 kaynaktan", Tahkik.etiket("tahkik", 3))
        assertTrue(Tahkik.istekNotu(IstekTuru.TAHRIC, "bismillah", emptyList()).contains("geçmiyor"))
        assertTrue(Tahkik.istekNotu(IstekTuru.TAHRIC, "bismillah", k).contains("2 eserde 3 yerde"))
        assertTrue(Tahkik.istekNotu(IstekTuru.GORUS, "x", listOf(ornek)).contains("bulunamadı"))
        assertEquals("", Tahkik.istekNotu(IstekTuru.SORU, "x", k))
    }

    // ───────────── 1.24.1 (K67): yeni yöntem ─────────────

    private fun ka(kitap: String, sayfa: Int, alinti: String, dil: String, benzerlik: Double? = null, bolum: String? = "Bölüm", baglam: String? = null) =
        Tahkik.Kaynak(0, kitap, sayfa, "Eser $kitap", null, bolum, alinti, null, emptyList(), baglam = baglam, benzerlik = benzerlik, kitapDili = dil)

    @Test fun yeniCozumTurKelimeleriniTutar() {
        val eski = Tahkik.cozumle("Meshin müddeti ne kadardır?")
        val yeni = Tahkik.cozumle("Meshin müddeti ne kadardır?", yeni = true)
        assertTrue(eski.zorunlu.none { it.startsWith("muddet") })
        assertTrue(yeni.zorunlu.toString(), yeni.zorunlu.any { it.startsWith("muddet") })
        assertEquals(yeni.zorunlu.filter { it.startsWith("muddet") }, yeni.tur)
        assertTrue(yeni.ipucu.contains("gun") && yeni.arapIpucu.contains("يوم"))
        val h = Tahkik.cozumle("Misvakın hükmü nedir?", yeni = true)
        assertTrue(h.ipucu.contains("sunnet") && h.arapIpucu.contains("سنه"))
        // Denemelerde tür kelimesi düşürülmüş biçim de var.
        val d = Tahkik.denemeler(yeni.zorunlu, yeni.tur)
        assertTrue(d.toString(), d.any { l -> l.none { it.startsWith("muddet") } && l.isNotEmpty() })
        assertEquals(Tahkik.denemeler(listOf("a1", "b2", "c3")), Tahkik.denemeler(listOf("a1", "b2", "c3"), emptyList()))
    }

    @Test fun yeniSiralamaArapcayiDilIcindeSiralarVeEnAzBirAlir() {
        val c = Tahkik.cozumle("abdestin farzları", yeni = true)
        val tr = (1..5).map { ka("t$it", it, "Abdestin farzları şunlardır ve bu sayfada anlatılır $it.", "tr", benzerlik = 0.7 - it * 0.01) }
        // Arapça benzerlik diller arası düşük (0,3); eski yöntemde Türkçe yeri doldururdu.
        val ar = listOf(ka("a1", 10, "فروض الوضوء ستة النية وغسل الوجه", "ar", benzerlik = 0.31))
        val sonuc = Tahkik.sirala(tr + ar, c, yeni = true)
        val secilen = sonuc.filterNot { it.elendi }
        assertEquals(3, secilen.size)
        assertTrue(secilen.toString(), secilen.any { it.arapcaKaynak })
        assertTrue(secilen.count { !it.arapcaKaynak } <= Tahkik.EN_COK_TURKCE)
        assertEquals(listOf(1, 2, 3), secilen.map { it.no })
        // Hiçbir aday kaybolmaz.
        assertEquals((tr + ar).size, sonuc.size)
    }

    @Test fun yeniSiralamaAyniSayfayiBirKezSayar() {
        val c = Tahkik.cozumle("abdest farz", yeni = true)
        val a = ka("t1", 5, "Abdestin farzı dörttür bu sayfada yazar.", "tr", benzerlik = 0.6)
        val b = a.copy(alinti = "Abdestte farz olan yüzü yıkamaktır diye yazar.")
        val sonuc = Tahkik.sirala(listOf(a, b, ka("t2", 7, "Abdest farz konusunda ikinci kitap yazar.", "tr", benzerlik = 0.5)), c, yeni = true)
        val secilen = sonuc.filterNot { it.elendi }
        assertEquals(secilen.map { "${it.kitap}|${it.sayfaNo}" }.distinct().size, secilen.size)
    }

    @Test fun yeniSiralamadaSozlukVeBaslikSayilir() {
        val c = Tahkik.cozumle("mesh müddeti", yeni = true).copy(arapca = listOf(listOf("مده المسح")))
        val ilgili = ka("a1", 85, "ومده المسح للمقيم يوم وليله وللمسافر ثلاثه ايام", "ar", benzerlik = 0.28, bolum = "باب مسح الخف")
        val baska = ka("a2", 3, "والطهاره شرط لصحه الصلاه عند الجمهور كما مر", "ar", benzerlik = 0.33)
        val s = Tahkik.sirala(listOf(baska, ilgili), c, yeni = true)
        assertEquals("a1", s.first { !it.elendi && it.arapcaKaynak }.kitap)
        assertTrue(Tahkik.isabet(ilgili.alinti, c) > Tahkik.isabet(baska.alinti, c))
    }

    @Test fun eskiYontemDegismedi() {
        val c = Tahkik.cozumle("abdestin farzları")
        val tr = (1..5).map { ka("t$it", it, "Abdestin farzları şunlardır ve bu sayfada anlatılır $it.", "tr", benzerlik = 0.7 - it * 0.01) }
        val ar = listOf(ka("a1", 10, "فروض الوضوء ستة النية وغسل الوجه", "ar", benzerlik = 0.31))
        assertEquals(Tahkik.sirala(tr + ar, c), Tahkik.sirala(tr + ar, c, yeni = false))
    }

    @Test fun cevabiTasiyanCumle() {
        val c = Tahkik.cozumle("Mest üzerine meshin müddeti ne kadardır?", yeni = true)
        val baglam = "Mest üzerine mesh caizdir ve sünnetle sabittir. Mukim için müddet bir gün bir gecedir, misafir için üç gün üç gecedir. Mestin yırtığı meshe engel olabilir."
        val k = ka("t1", 12, "Mest üzerine mesh caizdir ve sünnetle sabittir.", "tr", baglam = baglam)
        val y = Tahkik.alintiyiSoruyaGore(k, c)
        assertEquals("Mukim için müddet bir gün bir gecedir, misafir için üç gün üç gecedir.", y.alinti)
        assertTrue(baglam.contains(y.alinti))
        // İpucu ve sayı zaten alıntıdaysa değişmez; ipucu yoksa (süre sorusu değil) değişmez.
        assertEquals(y, Tahkik.alintiyiSoruyaGore(y, c))
        assertEquals(k, Tahkik.alintiyiSoruyaGore(k, Tahkik.cozumle("Mest üzerine mesh", yeni = true)))
        // Kısa cümle önceki cümleyle gelir.
        val b2 = "Mestlere mesh müddeti hakkında ihtilaf edildi. Bir gün bir gecedir. Başka konu burada anlatılır ve uzar."
        val k2 = ka("t2", 3, "Başka konu burada anlatılır ve uzar.", "tr", baglam = b2)
        assertEquals("Mestlere mesh müddeti hakkında ihtilaf edildi. Bir gün bir gecedir.", Tahkik.alintiyiSoruyaGore(k2, c).alinti)
    }

    @Test fun kapsamSatiri() {
        assertTrue(Tahkik.istekNotu(IstekTuru.TAHRIC, "x", emptyList(), taranan = 12).endsWith("Taranan: 12 kitap."))
        assertTrue(!Tahkik.istekNotu(IstekTuru.GORUS, "x", emptyList(), taranan = 12).contains("Taranan"))
        assertEquals("", Tahkik.istekNotu(IstekTuru.SORU, "x", emptyList(), taranan = 3))
    }

    @Test fun cevapCumlesiYalnizMiktarSorusunda() {
        val baglam = "Misvak sünnettir ve her vakit müstehaptır. İki rekât namazdan önce misvak sünnettir ve faziletlidir. Başka bir cümle de burada."
        val k = ka("t1", 3, "Misvak sünnettir ve her vakit müstehaptır.", "tr", baglam = baglam)
        assertEquals(k, Tahkik.alintiyiSoruyaGore(k, Tahkik.cozumle("Misvakın hükmü nedir?", yeni = true)))
        // "bir" tek başına sayı sayılmaz.
        val c = Tahkik.cozumle("Mest üzerine meshin müddeti ne kadardır?", yeni = true)
        val k2 = ka("t2", 4, "Mest üzerine mesh caizdir ve sünnetle sabittir.", "tr", baglam = "Mest üzerine mesh caizdir ve sünnetle sabittir. Bir kimse gelince bu iş biter ve öyle kalır, gece olur.")
        assertEquals(k2, Tahkik.alintiyiSoruyaGore(k2, c))
        // Noktalamasız uzun Arapça paragraf alıntı olmaz.
        val uzun = "ومده المسح يوم وليله " + "والكلام في ذلك طويل ".repeat(40)
        val k3 = ka("a1", 5, "ومده المسح", "ar", baglam = uzun)
        assertTrue(Tahkik.alintiyiSoruyaGore(k3, c).alinti.length <= 480)
    }

    @Test fun cevapTuruBozanVeSart() {
        val b = Tahkik.cozumle("Abdesti ne bozar?", yeni = true)
        assertEquals(Tahkik.CevapTuru.BOZAN, b.cevapTuru)
        assertTrue(b.arapIpucu.contains("ينقض"))
        val baglam = "Abdest ibadetlerin anahtarıdır ve önemlidir. İki yoldan, yani önden ve arkadan çıkan her şey abdesti bozar ve yenilemek gerekir. Uyumak da böyledir denilmiştir."
        val k = ka("t1", 3, "Abdest ibadetlerin anahtarıdır ve önemlidir.", "tr", baglam = baglam)
        assertEquals("İki yoldan, yani önden ve arkadan çıkan her şey abdesti bozar ve yenilemek gerekir.", Tahkik.alintiyiSoruyaGore(k, b).alinti)
        val arBaglam = "الوضوء مفتاح الصلاة كما ورد في الحديث. وينقض الوضوء كل ما خرج من السبيلين من بول أو غائط والنوم مضطجعا أو متكئا."
        val ka2 = ka("a1", 4, "الوضوء مفتاح الصلاة كما ورد في الحديث.", "ar", baglam = arBaglam)
        assertEquals("وينقض الوضوء كل ما خرج من السبيلين من بول أو غائط والنوم مضطجعا أو متكئا.", Tahkik.alintiyiSoruyaGore(ka2, b).alinti)
        val sart = Tahkik.cozumle("Namazın şartları nelerdir?", yeni = true)
        assertEquals(Tahkik.CevapTuru.SART, sart.cevapTuru)
        assertEquals(Tahkik.CevapTuru.MIKTAR, Tahkik.cozumle("Meshin müddeti ne kadardır?", yeni = true).cevapTuru)
        assertEquals(null, Tahkik.cozumle("Mest üzerine mesh", yeni = true).cevapTuru)
        // Eski yöntemde tür yok (alıntı değişmez).
        assertEquals(k, Tahkik.alintiyiSoruyaGore(k, Tahkik.cozumle("Abdesti ne bozar?")))
    }

    @Test fun agirlikVeCesitlilik() {
        val c = Tahkik.cozumle("abdest farz", yeni = true)
        // t1 kelimece güçlü, anlamca zayıf; t2 tersi.
        val t1 = ka("t1", 1, "Abdest farz olan dört şeydir ve kitapta yazar.", "tr", benzerlik = 0.40)
        val t2 = ka("t2", 2, "Yüz ve kollar yıkanır, baş meshedilir, ayaklar yıkanır, abdest böyledir.", "tr", benzerlik = 0.80)
        fun ilk(a: Tahkik.SiralamaAyari) = Tahkik.sirala(listOf(t1, t2), c, yeni = true, ayar = a).first { it.no == 1 }.kitap
        assertEquals("t2", ilk(Tahkik.SiralamaAyari(lafizAgirlik = 0.7, anlamAgirlik = 1.3)))
        assertEquals("t1", ilk(Tahkik.SiralamaAyari(lafizAgirlik = 1.3, anlamAgirlik = 0.7)))
        // MMR: aynı metin arka arkaya gelmez; aday kaybolmaz.
        val l = listOf("a" to 1.0, "b" to 0.99, "c" to 0.9)
        val kume = mapOf("a" to setOf("x", "y", "z"), "b" to setOf("x", "y", "z"), "c" to setOf("q", "w"))
        assertEquals(listOf("a", "c", "b"), Tahkik.mmr(l, 0.7, { it.second }, { kume.getValue(it.first) }).map { it.first })
        assertEquals(listOf("a", "b", "c"), Tahkik.mmr(l, 1.0, { it.second }, { kume.getValue(it.first) }).map { it.first })
    }

    @Test fun yazimNormuVeYazimSirasi() {
        assertEquals("رحمة الله على", Tahkik.yazimNormu("رَحْمَةُ اللَّهِ عَلَى"))
        assertEquals("الامر", Tahkik.yazimNormu("الأمر"))
        val c = Tahkik.cozumle("rahmet", yeni = true).copy(arapca = listOf(listOf("رحمه")), arapcaOzgun = listOf("رحمة"))
        // İkisi de normalize aramada "رحمه"; yazım ayarı açıkken özgün yazımı taşıyan öne geçer.
        val zamir = ka("a1", 1, "قال رحمه الله في كتابه هذا القول", "ar", benzerlik = 0.40)
        val rahmet = ka("a2", 2, "وهذه رحمة من الله لعباده المؤمنين", "ar", benzerlik = 0.39)
        fun ilkAr(y: Boolean) = Tahkik.sirala(listOf(zamir, rahmet), c, yeni = true, ayar = Tahkik.SiralamaAyari(yazim = y)).first { it.no == 1 }.kitap
        assertEquals("a1", ilkAr(false))
        assertEquals("a2", ilkAr(true))
    }

    /** Genel ya da iki anlamlı işaretler cevap türü sayılmaz (denetim 1.25.0). */
    @Test fun turIsaretiYanlisEslesmeYok() {
        assertFalse(Tahkik.turIsareti("مكث فيها سنة كاملة", Tahkik.CevapTuru.HUKUM))
        assertFalse(Tahkik.turIsareti("Bozkırda yolculuk eden kimse", Tahkik.CevapTuru.BOZAN))
        assertTrue(Tahkik.turIsareti("Kan çıkması abdesti bozar", Tahkik.CevapTuru.BOZAN))
        assertFalse(Tahkik.turIsareti("Ancak bu konuda ihtilaf vardır", Tahkik.CevapTuru.SART))
        assertTrue(Tahkik.turIsareti("ويشترط فيه النية", Tahkik.CevapTuru.SART))
    }
}

