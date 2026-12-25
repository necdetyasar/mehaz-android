package tr.mehaz.app.okuyucu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.MiniJson

class KopruTest {
    @Test
    fun parsesEveryKnownRequest() {
        assertEquals(KopruIstegi.Baslat(1), Kopru.cozumle("""{"t":"init","id":1}"""))
        assertEquals(KopruIstegi.Sayfa(7, "ornektr", 2), Kopru.cozumle("""{"t":"page","bk":"ornektr","pi":2,"id":7}"""))
        assertEquals(KopruIstegi.Geri, Kopru.cozumle("""{"t":"back"}"""))
        assertEquals(KopruIstegi.GeriAlindi, Kopru.cozumle("""{"t":"ack"}"""))
        assertEquals("navBack", (MiniJson.oku(Kopru.GERI_TUSU) as Map<*, *>)["t"])
        assertEquals(KopruIstegi.KitaptaAra("ornekar"), Kopru.cozumle("""{"t":"search","bk":"ornekar"}"""))
        assertEquals(KopruIstegi.Kopyala("metin\n— Kitap, s. 3"), Kopru.cozumle("""{"t":"copy","text":"metin\n— Kitap, s. 3"}"""))
        assertEquals(KopruIstegi.Paylas("metin\n— Kitap, s. 3"), Kopru.cozumle("""{"t":"share","text":"metin\n— Kitap, s. 3"}"""))
        assertEquals(KopruIstegi.SifirlamaOnayi, Kopru.cozumle("""{"t":"confirmReset"}"""))
        assertEquals(KopruIstegi.EkranAcik(true), Kopru.cozumle("""{"t":"wake","on":true}"""))
        assertEquals(KopruIstegi.Tema(false, "sepia"), Kopru.cozumle("""{"t":"theme","dark":false,"name":"sepia"}"""))
        assertEquals(KopruIstegi.Tema(false), Kopru.cozumle("""{"t":"theme","dark":false}"""))
        assertEquals(KopruIstegi.Panel(true), Kopru.cozumle("""{"t":"sheet","open":true}"""))
        assertEquals(KopruIstegi.Hata("x is not defined"), Kopru.cozumle("""{"t":"error","msg":"x is not defined"}"""))
        assertEquals(KopruIstegi.OzgunSayfa("ornektr", 4, false), Kopru.cozumle("""{"t":"orig","bk":"ornektr","n":4}"""))
        assertEquals(KopruIstegi.IkinciKitapSec, Kopru.cozumle("""{"t":"second"}"""))
        assertEquals(KopruIstegi.AyniBahis, Kopru.cozumle("""{"t":"same"}"""))
        assertEquals(KopruIstegi.OzgunSayfa("ornektr", 4, true), Kopru.cozumle("""{"t":"fix","bk":"ornektr","n":4}"""))
    }

    /** İki kitap birlikte (3.8.0, K95): alttaki okuyucu dinleme ve ayar taşımaz; ayar üsttekinden gelir. */
    @Test
    fun ikinciOkuyucu() {
        val m = MiniJson.oku(Kopru.baslatYaniti(1, "[]", null, "a", 5, 0, 16, true, ikinci = true)) as Map<*, *>
        assertEquals(mapOf("search" to true, "orig" to false, "origNone" to false, "listen" to false, "second" to true), m["features"])
        assertEquals(mapOf("t" to "goto", "n" to 7.0), MiniJson.oku(Kopru.sayfayaGit(7)))
        assertEquals(mapOf("t" to "prefs", "prefs" to mapOf("theme" to "night")), MiniJson.oku(Kopru.ayarlar("""{"prefs":{"theme":"night"},"marks":[]}""")!!))
        assertNull(Kopru.ayarlar("""{"marks":[]}"""))
    }

    @Test
    fun ikinciAdaylariBagliKitapOnce() {
        fun k(id: String, ad: String, serh: String? = null) = tr.mehaz.app.core.database.kitap.KitapKaydi(id, ad, null, null, "ar", null, null, null, 1, 1, 1, 0, null, null, null, serhEttigi = serh)
        val metin = k("m", "Metin")
        val l = listOf(k("z", "Zeyl"), metin, k("s", "Şerh", "m"), k("a", "Ahlak"), k("m2", "Metin"))
        assertEquals(listOf("s", "m2", "a", "z"), ikinciAdaylari(metin, l, null).map { it.id })
        assertEquals("z", ikinciAdaylari(metin, l, "z").first().id)
        // Şerhten bakınca metin öndedir.
        assertEquals("m", ikinciAdaylari(l[2], l, null).first().id)
    }

    @Test
    fun rejectsInvalidRequests() {
        val gecersizler = listOf(
            null, "", "değil json", "[]", """{"t":"bilinmeyen"}""",
            """{"t":"page","bk":"ornektr","pi":-1,"id":1}""",
            """{"t":"page","bk":"ornektr","pi":1.5,"id":1}""",
            """{"t":"page","bk":"../etc","pi":1,"id":1}""",
            """{"t":"page","bk":"ornektr","pi":"1","id":1}""",
            """{"t":"init"}""",
            """{"t":"wake","on":"evet"}""",
            """{"t":"copy","text":""}""",
            """{"t":"share","text":" "}""",
            """{"t":"save","state":{"prefs":{},"kod":"x"}}""",
            """{"t":"save","state":{"pos":{"a":"1"}}}""",
            """{"t":"save","state":{"marks":[1]}}""",
            """{"t":"save","state":[]}""",
        )
        for (g in gecersizler) assertNull("kabul edilmemeliydi: $g", Kopru.cozumle(g))
        assertNull(Kopru.cozumle("""{"t":"copy","text":"${"a".repeat(Kopru.EN_BUYUK_KOPYA + 1)}"}"""))
    }

    @Test
    fun savedStateIsValidatedAndRewritten() {
        val istek = Kopru.cozumle(
            """{"t":"save","state":{"prefs":{"theme":"sepia","fsTr":20},"pos":{"ornektr":2},"last":"ornektr","marks":[{"id":1,"bk":"ornektr","n":2}],"hls":[]}}""",
        ) as KopruIstegi.Kaydet
        assertEquals(
            """{"prefs":{"theme":"sepia","fsTr":20},"pos":{"ornektr":2},"last":"ornektr","marks":[{"id":1,"bk":"ornektr","n":2}],"hls":[]}""",
            istek.durumJson,
        )
        assertEquals(istek.durumJson, Kopru.kayitliDurum(istek.durumJson))
        assertNull(Kopru.kayitliDurum("bozuk"))
        assertNull(Kopru.kayitliDurum("""{"bilinmeyen":1}"""))
    }

    @Test
    fun initReplyIsValidJsonWithEscapedBookId() {
        val yanit = Kopru.baslatYaniti(3, """[{"id":"a"}]""", null, "a", null, 24, 16, false)
        val m = MiniJson.oku(yanit) as Map<*, *>
        assertEquals(3.0, m["id"])
        assertEquals(true, m["ok"])
        assertEquals(mapOf("bk" to "a", "n" to null), m["open"])
        assertEquals(mapOf("top" to 24.0, "bottom" to 16.0), m["sa"])
        assertEquals(mapOf("search" to false, "orig" to false, "origNone" to false, "listen" to true, "second" to false), m["features"])
        assertNull(m["state"])
        // Paket B (K75): özgün PDF cihazdaysa okuyucu "Özgün sayfa" düğmesini gösterir.
        val o = MiniJson.oku(Kopru.baslatYaniti(1, "[]", null, "a", null, 0, 0, false, ozgunSayfa = true)) as Map<*, *>
        assertEquals(mapOf("search" to false, "orig" to true, "origNone" to false, "listen" to true, "second" to false), o["features"])
    }

    /** Görev 3.2: Araştır sonucundan açılış; terimler okuyucuya gider, uygun olmayan terim atılır. */
    @Test
    fun initReplyCarriesSearchTermsOnlyWithPage() {
        val m = MiniJson.oku(Kopru.baslatYaniti(1, "[]", null, "a", 12, 0, 0, true, listOf("kuran i kerim", "الصلاه"))) as Map<*, *>
        assertEquals(mapOf("bk" to "a", "n" to 12.0, "q" to listOf("kuran i kerim", "الصلاه")), m["open"])
        assertEquals(mapOf("search" to true, "orig" to false, "origNone" to false, "listen" to true, "second" to false), m["features"])
        // Sayfa yoksa terim gönderilmez.
        val m2 = MiniJson.oku(Kopru.baslatYaniti(1, "[]", null, "a", null, 0, 0, true, listOf("kuran"))) as Map<*, *>
        assertEquals(mapOf("bk" to "a", "n" to null), m2["open"])
        assertEquals(listOf("namaz"), Kopru.aramaTerimleri(listOf("namaz", "", "a\"b", "<script>", " x", "a  b", "x".repeat(201))))
        assertNull(Kopru.aramaTerimleri(listOf("\"); alert(1); //")))
    }

    @Test fun defterdenAcilis() {
        fun ac(sayfa: Int?, hl: String?, q: List<String>? = null) =
            (MiniJson.oku(Kopru.baslatYaniti(1, "[]", null, "a", sayfa, 0, 0, true, q, defterden = true, vurguId = hl)) as Map<*, *>)["open"]
        assertEquals(mapOf("bk" to "a", "n" to 4.0, "df" to true, "hl" to "h1796975721558"), ac(4, "h1796975721558"))
        // Pasaj: terimlerle boyanır ve Defterim'e döner.
        assertEquals(mapOf("bk" to "a", "n" to 4.0, "q" to listOf("abdest"), "df" to true), ac(4, null, listOf("abdest")))
        // Geçersiz kimlik gönderilmez; sayfa yoksa Defterim bayrağı da yok.
        assertEquals(mapOf("bk" to "a", "n" to 4.0, "df" to true), ac(4, "x\"><script>"))
        assertEquals(mapOf("bk" to "a", "n" to null), ac(null, "h1"))
        assertNull(Kopru.aramaTerimleri(null))
        assertEquals(20, Kopru.aramaTerimleri(List(30) { "k$it" })!!.size)
    }

    @Test
    fun readerStateMergesFileAndDatabasePosition() {
        // Kayıtlı dosyadaki eski konumlar (örnek kitaplar) okuyucuya gitmez; yalnız veritabanındaki konum.
        val dosya = """{"prefs":{"fsTr":20},"pos":{"eski":5},"last":"eski","marks":[],"hls":[]}"""
        val d = MiniJson.oku(Kopru.okuyucuDurumu(dosya, "kitap", 560)!!) as Map<*, *>
        assertEquals(mapOf("fsTr" to 20.0), d["prefs"])
        assertEquals(mapOf("kitap" to 560.0), d["pos"])
        assertEquals("kitap", d["last"])
        assertEquals(emptyList<Any>(), d["marks"])
        // Kayıtlı yer yoksa pos boş: okuyucu kitabı kapakla açar (K28).
        val bos = MiniJson.oku(Kopru.okuyucuDurumu(dosya, "kitap", null)!!) as Map<*, *>
        assertEquals(emptyMap<String, Any>(), bos["pos"])
        assertNull(bos["last"])
        assertNull(Kopru.okuyucuDurumu(null, "kitap", null))
        assertEquals("""{"pos":{"kitap":3},"last":"kitap"}""", Kopru.okuyucuDurumu(null, "kitap", 3))
        // Üretilen durum okuyucu denetiminden geçer.
        assertEquals(Kopru.okuyucuDurumu(dosya, "kitap", 560), Kopru.kayitliDurum(Kopru.okuyucuDurumu(dosya, "kitap", 560)))
    }

    @Test
    fun savedStateSplitsPositionFromRest() {
        val istek = Kopru.cozumle(
            """{"t":"save","state":{"prefs":{"theme":"sepia"},"pos":{"kitap":567,"baska":2},"last":"kitap","marks":[],"hls":[]}}""",
        ) as KopruIstegi.Kaydet
        val a = Kopru.kaydiAyir(istek.durumJson, "kitap")
        assertEquals(567, a.konum)
        assertEquals("""{"prefs":{"theme":"sepia"},"marks":[],"hls":[]}""", a.durumJson)
        assertEquals(a.durumJson, Kopru.kayitliDurum(a.durumJson))
        assertNull(Kopru.kaydiAyir(istek.durumJson, "yok").konum)
        val kesirli = Kopru.cozumle("""{"t":"save","state":{"pos":{"kitap":1.5}}}""") as KopruIstegi.Kaydet
        assertNull(Kopru.kaydiAyir(kesirli.durumJson, "kitap").konum)
    }

    @Test
    fun kitaptaBulDenetlenir() {
        assertEquals(KopruIstegi.KitaptaBul(3, "ornektr", "namaz", false, -1), Kopru.cozumle("""{"t":"find","id":3,"bk":"ornektr","q":"namaz","kip":"tam","after":-1}"""))
        assertEquals(KopruIstegi.KitaptaBul(4, "ornektr", "iki kelime", true, 29), Kopru.cozumle("""{"t":"find","id":4,"bk":"ornektr","q":"iki kelime","kip":"tum","after":29}"""))
        // Boş, çok uzun sorgu, bilinmeyen kip, geçersiz imleç, bozuk kimlik reddedilir.
        assertNull(Kopru.cozumle("""{"t":"find","id":3,"bk":"ornektr","q":"  ","kip":"tam","after":-1}"""))
        assertNull(Kopru.cozumle("""{"t":"find","id":3,"bk":"ornektr","q":"${"a".repeat(201)}","kip":"tam","after":-1}"""))
        assertNull(Kopru.cozumle("""{"t":"find","id":3,"bk":"ornektr","q":"x","kip":"regex","after":-1}"""))
        assertNull(Kopru.cozumle("""{"t":"find","id":3,"bk":"ornektr","q":"x","kip":"tam","after":-2}"""))
        assertNull(Kopru.cozumle("""{"t":"find","id":3,"bk":"../x","q":"x","kip":"tam","after":-1}"""))
    }

    @Test
    fun bulYanitiSonucVeUyari() {
        val m = MiniJson.oku(
            Kopru.bulYaniti(
                5, toplam = 2, kismi = true, terimler = listOf("namaz", "bad term!"),
                sonuclar = listOf(Kopru.BulSonucu(12, 11, "Bölüm \"bir\"", "kısa metin", listOf(0..3, 50..60), true, false)),
                devami = false,
            ),
        ) as Map<*, *>
        assertEquals(5.0, m["id"])
        assertEquals(2.0, m["total"])
        assertEquals(true, m["partial"])
        assertEquals(listOf("namaz"), m["terms"])
        val h = (m["hits"] as List<*>)[0] as Map<*, *>
        assertEquals(12.0, h["n"])
        assertEquals("Bölüm \"bir\"", h["sec"])
        // Metnin dışına taşan vurgu atılır; bitiş hariç.
        assertEquals(listOf(listOf(0.0, 4.0)), h["mk"])
        val u = MiniJson.oku(Kopru.bulYaniti(6, uyari = "En az 2 harf")) as Map<*, *>
        assertEquals("En az 2 harf", u["warn"])
        assertNull(u["hits"])
    }

    @Test
    fun manaIstegiDenetlenir() {
        assertEquals(KopruIstegi.Mana("k1", 12, "الماء طاهر"), Kopru.cozumle("""{"t":"mana","bk":"k1","n":12,"text":" الماء طاهر "}"""))
        assertNull(Kopru.cozumle("""{"t":"mana","bk":"k1","n":12,"text":"yalnız Türkçe"}"""))
        assertNull(Kopru.cozumle("""{"t":"mana","bk":"../x","n":12,"text":"الماء"}"""))
        assertNull(Kopru.cozumle("""{"t":"mana","bk":"k1","text":"الماء"}"""))
        assertNull(Kopru.cozumle("""{"t":"mana","bk":"k1","n":1,"text":"${"ب".repeat(Kopru.EN_BUYUK_MANA + 1)}"}"""))
    }

    @Test
    fun baslatYanitiKapakBilgisi() {
        val m = MiniJson.oku(Kopru.baslatYaniti(1, "[]", null, "ornektr", null, 0, 0, true, kapakRengi = 0x5E2B33L, cilt = "2. cilt")) as Map<*, *>
        val c = m["cover"] as Map<*, *>
        assertEquals("#5E2B33", c["bg"])
        assertEquals("2. cilt", c["vol"])
        val bos = MiniJson.oku(Kopru.baslatYaniti(1, "[]", null, "ornektr", null, 0, 0, true)) as Map<*, *>
        assertNull((bos["cover"] as Map<*, *>)["bg"])
    }


    @Test
    fun sesliOkumaIstegi() {
        val d = Kopru.cozumle("""{"t":"say","bk":"a","s":3,"first":true,"last":false,"parts":[[4,0,"Bir.",2],[4,1,"İki.",0]]}""") as KopruIstegi.Dinle
        assertEquals(listOf(KopruIstegi.Dinle.Parca(4, 0, "Bir.", 2), KopruIstegi.Dinle.Parca(4, 1, "İki.", 0)), d.parcalar)
        assertTrue(d.ilk && !d.son)
        assertEquals(KopruIstegi.Sus, Kopru.cozumle("""{"t":"hush"}"""))
        for (b in listOf(
            """{"t":"say","bk":"a","s":0,"parts":[]}""", """{"t":"say","bk":"../a","s":1,"parts":[]}""",
            """{"t":"say","bk":"a","s":1,"parts":[[-1,0,"x",0]]}""", """{"t":"say","bk":"a","s":1,"parts":[[1,0,5,0]]}""", """{"t":"say","bk":"a","s":1}""",
        )) assertNull(b, Kopru.cozumle(b))
        val y = MiniJson.oku(Kopru.okunanYer(3, 4, 1, 0, 2)) as Map<*, *>
        assertEquals(mapOf("t" to "say", "s" to 3.0, "pi" to 4.0, "b" to 1.0, "c" to 0.0, "k" to 2.0), y)
        assertEquals(false, (MiniJson.oku(Kopru.okumaBitti(3, false)) as Map<*, *>)["end"])
        assertEquals(true, (MiniJson.oku(Kopru.okunacakYok(3)) as Map<*, *>)["none"])
    }
}
