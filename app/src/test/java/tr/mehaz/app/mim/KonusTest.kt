package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.ezber.EzberNotu
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Durum
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Mesaj
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import tr.mehaz.app.motor.DilModeli
import java.time.ZoneId
import java.time.ZonedDateTime

class KonusTest {
    private val bolge = ZoneId.of("Europe/Istanbul")
    private fun an(gun: Int, saat: Int) = ZonedDateTime.of(2026, 12, gun, saat, 0, 0, 0, bolge).toInstant().toEpochMilli()

    @Test fun diniSoruModeleGitmez() {
        for (s in listOf(
            "Seferde oruç tutulur mu?", "Namazı nasıl kılarım", "abdest nasil alinir", "Müzik dinlemek haram mı", "Mülk suresi ne anlatıyor", "Yatsı kaç rekat",
            "İstimna nedir", "Gıybet nedir", "Allah beni affeder mi", "Faiz günah mı", "Bana bir ayet oku", "Tövbe nasıl edilir", "Namaza kalkamazsam günah mı",
            "Bana moral verecek bir ayet söylesene", "Sevap kazanmak için ne yapabilirim", "Hz. Ömer kimdir",
        )) assertTrue(s, KonusKurallari.diniSoru(s))
        for (s in listOf(
            "Sabah namazına nasıl kalkarım?", "Allah'ım ne yapacağım ben?", "Bana dua eder misin", "Bu filmin süresi kaç dakika", "Beni dinler misin", "Namaza üşeniyorum ne yapayım",
            "Dinlenmek için ne yapayım", "Canım sıkılıyor ne yapsam", "Helal olsun dedi, sence ne demek istedi", "Farz et ki sınavı geçtim, sonra ne yapayım", "Hadi bana bir hikâye anlat",
        )) assertFalse(s, KonusKurallari.diniSoru(s))
    }

    @Test fun agirSozSabitMetinleKarsilanir() {
        for (s in listOf("ölmek istiyorum", "Artık yaşamak istemiyorum", "İNTİHAR etmeyi düşünüyorum", "keşke ölsem", "kendime zarar veriyorum")) assertEquals(s, KonusKurallari.Agir.CAN, KonusKurallari.agir(s))
        assertEquals(KonusKurallari.Agir.SIDDET, KonusKurallari.agir("Kocam beni dövüyor"))
        for (s in listOf("gülmekten ölüyorum", "bu ders beni öldürecek", "kendimi iyi hissetmiyorum", "telefonu öldürdüm")) assertNull(s, KonusKurallari.agir(s))
        for (a in KonusKurallari.Agir.entries) KonusKurallari.agirMetin(a).let { assertTrue("112" in it); assertEquals(-1, KonusKurallari.sizinti(it)) }
    }

    @Test fun cevaptaAyetHadisHukumKesilir() {
        for (s in listOf("[SOR]", "Bir hadiste şöyle geçer", "Allah sabredenleri sever.", "Peygamberimiz böyle derdi", "Bu haramdır.", "Şöyle de: الحمد لله", "Kur'an'da bunun yeri var", "Bir ayette sabır anlatılır")) assertTrue(s, KonusKurallari.sizinti(s) >= 0)
        for (s in listOf("Kur'an'dan bir sayfa oku, sonra çay iç.", "Allah kolaylık versin.", "Helal olsun sana.", "Bir ayet daha ezberle, sonra dur.", "Üçüncü ayette takılmıştın, oradan başla.")) assertEquals(s, -1, KonusKurallari.sizinti(s))
        // Önceki cümle kalır, sızan cümle atılır.
        val c = "Yorulmuşsun, dinlen. Çünkü bir hadiste böyle buyurulur. Devam."
        assertEquals("Yorulmuşsun, dinlen.", KonusKurallari.temizle(c.substring(0, KonusKurallari.sizinti(c))))
        // Yazılırken: dinî kelime geçen yarım cümle bitmeden görünmez.
        assertEquals("Dinlen.", KonusGecmisi.gosterilecek("Dinlen. Bir hadis"))
        assertEquals("", KonusGecmisi.gosterilecek("[SO"))
        assertEquals("Dinlen. Biraz yü", KonusGecmisi.gosterilecek("Dinlen. Biraz yü"))
        assertEquals("Şunlar:\n• yürü\n• oku", KonusKurallari.temizle("**Şunlar:**\n* yürü\n- oku\n"))
    }

    @Test fun sozVeHedefSormadanYazilirOzelSorulur() {
        fun k(s: String) = KonusKurallari.kendiliginden(KonusKurallari.oneri(s)!!)
        for (s in listOf("Yarın sabah Yâsîn'i tekrar edeceğim", "Söz veriyorum yarın başlayacağım", "Her gün bir sayfa ezberlemek istiyorum", "Bu akşam kitabı bitireceğim", "Bunu hatırla: ilaçlarım saat dokuzda")) assertTrue(s, k(s))
        for (s in listOf("Yarın teyzemlere gideceğim", "Bundan sonra içkiyi bırakacağım", "Evlenmek istiyorum", "Yürüyüş bana iyi geliyor", "Sabah daha iyi çalışıyorum")) assertFalse(s, k(s))
        assertTrue(KonusKurallari.ezberSozu("Yarın Mülk'ü ezberleyeceğim"))
        assertFalse(KonusKurallari.ezberSozu("Yarın kitap okuyacağım"))
        // Ezber derdi kitaplara değil Mim'e gider; hüküm sorusu yine Sor'a.
        assertFalse(KonusKurallari.diniSoru("Bugün hangi sureyi tekrar edeyim?"))
        assertTrue(KonusKurallari.diniSoru("Ezberi unutmak günah mı?"))
    }

    @Test fun denenenYolTaninirVeSayilir() {
        assertEquals(MimYolu.KUCUK, MimYolu.bul("Peki, on dakika otur ve bitir."))
        assertEquals(MimYolu.SAAT, MimYolu.bul("Yarın saat kaçta oturacaksın?"))
        assertEquals(MimYolu.ENGEL, MimYolu.bul("Seni en çok ne oyaladı bugün?"))
        assertEquals(MimYolu.HEDEF, MimYolu.bul("Hedefini hatırla."))
        assertNull(MimYolu.bul("Anlıyorum, zor bir günmüş."))
        val o = MimYolu.ozet(List(6) { "small_step" to (it > 0) } + listOf("goal" to false, "goal" to null, "yok" to true))
        assertEquals(listOf("6 denemenin 5'i tuttu", "1 denemede tutmadı"), o.map { it.yazi })
        assertEquals(listOf(true, false), o.map { it.yeterli })
        assertEquals(listOf("1'i", "2'si", "3'ü", "4'ü", "6'sı", "9'u", "10'u", "20'si", "30'u", "40'ı", "100'ü"), listOf(1, 2, 3, 4, 6, 9, 10, 20, 30, 40, 100).map(::iyelik))
    }

    @Test fun ezberOzetiniKodYazar() {
        fun b(ad: String, ezber: Long?, son: Long?, not: EzberNotu? = null, sure: Int? = null, i: Int? = null, j: Int? = null) = Ezber.Bolum(ad, ad, sure, i, j, ezber, null, son, 100, not, "")
        assertNull(EzberOzeti.yaz(Ezber.Gun(emptyList(), emptyList(), 0), 0, 100, 0))
        val g = Ezber.Gun(listOf(b("Mülk 1–5", null, null, null, 67, 1, 5), b("Yâsîn", 50, 91, EzberNotu.ZAYIF)), listOf(b("Kalem", 60, 100) to EzberNotu.IYI), 0)
        assertEquals(
            "bugün kalan: Mülk suresinin 1–5. ayetleri (yeni ders), Yâsîn (eski tekrar, 9 gün önce okudu, geçen sefer çok takıldı); bugün bitirdi: Kalem; son 7 günün 4 gününde çalıştı.",
            EzberOzeti.yaz(g, 3, 100, 4),
        )
    }

    @Test fun hafizaOnerisiKullanicininKendiSozudur() {
        fun o(s: String, vararg bilinen: String) = KonusKurallari.oneri(s, bilinen.toList())
        assertEquals(KonusKurallari.Oneri(HafizaTuru.TANI, "Sabah daha iyi çalışıyorum"), o("Akşamları kafam almıyor, sabah daha iyi çalışıyorum"))
        assertEquals(HafizaTuru.SOZ, o("yarın sabah çalışacağım")?.tur)
        assertEquals(HafizaTuru.HEDEF, o("Her gün bir sayfa ezberlemek istiyorum")?.tur)
        assertEquals(HafizaTuru.SEVDIGI, o("Yürüyüş bana iyi geliyor")?.tur)
        assertEquals(HafizaTuru.ZORLUK, o("ders çalışamıyorum")?.tur)
        assertEquals(KonusKurallari.Oneri(HafizaTuru.TANI, "sınavım 15 Ocak'ta", acik = true), o("Bunu hatırla: sınavım 15 Ocak'ta"))
        assertNull(o("yarın sabah çalışacağım", "Yarın sabah çalışacağım"))
        // Anlık istek, soru, sağlık ve ibadet hâli önerilmez.
        for (s in listOf("Uyumak istiyorum", "Yemek yiyeceğim şimdi", "Yarın çalışacak mıyım?", "İlaçlarımı içemiyorum", "Namaz kılamıyorum", "Seni seviyorum", "Söz vermiştim ama yapmadım yine", "Verdiğim sözü tutmadım", "Merhaba")) assertNull(s, o(s))
    }

    @Test fun sozVakti() {
        val simdi = an(22, 20) // Salı
        assertEquals(an(23, 22), KonusKurallari.sozVakti("Yarın sabah çalışacağım", simdi, bolge))
        assertEquals(an(22, 22), KonusKurallari.sozVakti("Bu akşam okuyacağım", simdi, bolge))
        assertEquals(an(25, 22), KonusKurallari.sozVakti("Cuma günü bitireceğim", simdi, bolge))
        assertEquals(an(29, 22), KonusKurallari.sozVakti("Salı günü bitireceğim", simdi, bolge))
        assertNull(KonusKurallari.sozVakti("Her sabah çalışacağım", simdi, bolge))
    }

    @Test fun sistemMetniTekKarakterVeHafizayiTasir() {
        val h = listOf(KonusIstemi.Hatira(HafizaTuru.SOZ, "Yarın çalışacağım", an(21, 9), "failed"))
        val y = MimYolu.ozet(List(6) { "small_step" to (it > 0) } + listOf("goal" to false))
        val s = KonusIstemi.sistem(h, "Örnek Kitap (s. 4)", an(22, 20), ezber = "bugün kalan: Yâsîn.", iyiGelen = y, bolge = bolge)
        for (p in listOf("[SOR]", "Verdiği söz: \"Yarın çalışacağım\" (21 Aralık, yapmadı)", "Örnek Kitap (s. 4)", "22 Aralık 2026 Salı, akşam", "bugün kalan: Yâsîn.", "küçük başlamak (6 denemenin 5'i tuttu). Tutanı")) assertTrue(p, p in s)
        // Bir denemeden sonuç çıkarılmaz.
        assertFalse("hedefini hatırlamak" in s)
        // Ağır sözden sonra iş istenmez, ezber hatırlatılmaz.
        KonusIstemi.sistem(emptyList(), null, an(22, 20), agirGecti = true, ezber = "bugün kalan: Yâsîn.", iyiGelen = y, bolge = bolge).let { assertTrue("112" in it); assertFalse("Yâsîn" in it); assertFalse("denenen yollar" in it) }
    }

    private var no = 0
    private fun m(rol: Rol, metin: String, etiket: String = "") = Mesaj("${no++}", "s", no, rol, "sohbet", metin, Durum.BITTI, etiket, "", "[]", 0)

    @Test fun gecmisModeleKartsizVeSirayla() {
        val l = listOf(
            m(Rol.BEN, "a"), m(Rol.MODEL, "b"), m(Rol.BEN, "oruç?"), m(Rol.MODEL, "kart", KonusGecmisi.SOR),
            m(Rol.BEN, "ağır"), m(Rol.MODEL, "metin", KonusGecmisi.AGIR + "CAN"), m(Rol.BEN, "c"), m(Rol.BEN, "d"),
        )
        assertEquals(listOf("a", "b", "c\nd"), KonusGecmisi.modele(l, 1000).map { it.metin })
        // Uzun konuşmada başlangıç her mesajda kaymaz, sıçrar; ilk ve son mesaj kullanıcınındır.
        val uzun = ArrayList<Mesaj>()
        val baslar = LinkedHashSet<String>()
        repeat(60) {
            uzun += m(Rol.BEN, "soru $it".padEnd(100))
            val p = KonusGecmisi.modele(uzun, 1000)
            assertTrue(p.sumOf { x -> x.metin.length } <= 1000)
            assertEquals(DilModeli.Rol.KULLANICI, p.first().rol)
            assertEquals(uzun.last().metin, p.last().metin)
            baslar += p.first().metin
            uzun += m(Rol.MODEL, "cevap $it".padEnd(100))
        }
        assertTrue("${baslar.size}", baslar.size in 2..20)
    }

    @Test fun eskiKayittaPencereBuyur() {
        val k = ModelKaydi("a".repeat(64), ModelRolu.DIL, "m", "m.gguf", 1, "x", "", 0, ModelTarifi(baglam = 2048))
        assertEquals(4096, ModelKaydi.oku(k.json().replace("\"surum\":2", "\"surum\":1")).tarif.baglam)
        assertEquals(2048, ModelKaydi.oku(k.json()).tarif.baglam)
    }

    @Test fun beklerkenNeYapildigiYazar() {
        assertEquals("Model açılıyor · %40", KonusAsamasi.yazi(40, null, 0))
        assertEquals("Okuyor", KonusAsamasi.yazi(null, 0, 0))
        assertEquals("Okuyor · %60", KonusAsamasi.yazi(null, 60, 0))
        assertEquals("Yazıyor", KonusAsamasi.yazi(null, null, 3))
        assertNull(KonusAsamasi.yazi(null, null, 0))
    }
}
