package tr.mehaz.app.yz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import tr.mehaz.app.yz.SohbetBicimi.Sonuc
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/** Sağlayıcılar arası kendiliğinden geçiş (K102). */
class YapayZekaTest {
    private fun b(ad: String, vararg m: String) = Baglanti(SaglayiciTarifi(ad, ad, "https://$ad"), "https://$ad", "k", m.toList())
    private val bir = b("bir", "a", "b")
    private val iki = b("iki", "x:free", "y:free", "z")
    private val denenen = CopyOnWriteArrayList<String>()
    private fun sor(vararg l: Baglanti, cevap: (String) -> Sonuc) = YapayZeka.sirayla(l.toList(), null) { _, m -> denenen += m; cevap(m) }.first
    private fun sebep(is_: () -> Unit) = (runCatching(is_).exceptionOrNull() as YapayZeka.Durdu).sebep

    @Before fun temizle() = YapayZeka.ayarDegisti()

    @Test fun hakBitinceOtekiSaglayiciyaGecerVeBitenYenidenDenenmez() {
        val cevap = { m: String -> if (m in "ab") Sonuc.Gecici(bugunluk = true) else Sonuc.Metin("tamam") }
        assertEquals("x:free", sor(bir, iki, cevap = cevap))
        assertEquals("x:free", sor(bir, iki, cevap = cevap))
        assertEquals(listOf("a", "b", "x:free", "x:free"), denenen)
    }

    @Test fun ucretsizModellerinGunlukHakkiOrtaktir() {
        assertEquals("z", sor(iki) { if (it == "z") Sonuc.Metin("tamam") else Sonuc.Gecici(bugunluk = true) })
        assertEquals(listOf("x:free", "z"), denenen)
    }

    @Test fun gecersizAnahtarOtekiniDurdurmaz() {
        assertEquals("x:free", sor(bir, iki) { if (it in "ab") Sonuc.AnahtarGecersiz else Sonuc.Metin("tamam") })
        assertEquals(listOf("a", "x:free"), denenen)
        assertEquals(YapayZeka.Sebep.ANAHTAR, sebep { sor(bir) { Sonuc.AnahtarGecersiz } })
    }

    @Test fun sebepler() {
        assertEquals(YapayZeka.Sebep.ANAHTAR, sebep { sor { Sonuc.AgYok(true) } })
        assertEquals(YapayZeka.Sebep.AG, sebep { sor(bir) { Sonuc.AgYok(true) } })
        assertEquals(YapayZeka.Sebep.HAK, sebep { sor(bir, iki) { Sonuc.Gecici(bugunluk = true) } })
        YapayZeka.ayarDegisti()
        assertEquals(YapayZeka.Sebep.YOGUN, sebep { sor(bir, iki) { Sonuc.Gecici(bugunluk = it == "a") } })
    }

    /** 4.1.1'de kopan tek bağlantı "İnternet yok" deyip öteki sağlayıcıyı denemiyordu. */
    @Test fun ulasilamayanSaglayicidanOtekineGecer() {
        assertEquals("x:free", sor(bir, iki) { if (it in "ab") Sonuc.AgYok(false) else Sonuc.Metin("tamam") })
        assertEquals(listOf("a", "x:free"), denenen)
        fun yazi(internetYok: (String) -> Boolean) = runCatching { sor(bir, iki) { Sonuc.AgYok(internetYok(it)) } }.exceptionOrNull()!!.message
        assertEquals("İnternet yok.", yazi { true })
        assertEquals("Bağlantı kurulamadı.", yazi { it == "a" })
        // Kopan bağlantı modeli dinlendirmez; hemen yeniden denenir.
        assertEquals("a", sor(bir) { Sonuc.Metin("tamam") })
    }

    @Test fun bakiyesiBitenSaglayiciBirSureSorulmaz() {
        assertEquals("x:free", sor(bir, iki) { if (it in "ab") Sonuc.BakiyeYok else Sonuc.Metin("tamam") })
        assertEquals("x:free", sor(bir, iki) { Sonuc.Metin("tamam") })
        assertEquals(listOf("a", "x:free", "x:free"), denenen)
        YapayZeka.ayarDegisti()
        assertEquals("Yapay zekâ hesabında bakiye yok.", runCatching { sor(bir) { Sonuc.BakiyeYok } }.exceptionOrNull()!!.message)
    }

    private val tarifler = SaglayiciTarifi.oku(File("src/main/assets/model/saglayicilar.json").readText()).associateBy { it.kimlik }
    private fun l(vararg ad: String) = ad.map { SunulanModel(it) }

    /** Yeni sürüm çıkınca uygulama güncellenmeden ona geçilir; kalkan model denenmez (4.3.0). */
    @Test fun modelKendiligindenSecilir() {
        val g = tarifler.getValue("gemini")
        val yeni = l("gemini-3.5-flash-lite", "gemini-4.1-flash", "gemini-3.10-flash", "gemini-3.9-flash", "gemini-4.1-flash-image", "gemini-4.1-flash-preview", "gemini-3.1-flash-lite", "gemini-4.1-pro")
        assertEquals(listOf("gemini-4.1-flash", "gemini-3.10-flash", "gemini-3.9-flash", "gemini-3.5-flash-lite", "gemini-3.1-flash-lite"), g.sec(YzIsi.TERCUME, yeni))
        // Sor'un ilk modeli hazırlığınkinden ayrıdır; biri ötekinin hakkını bitirmez.
        assertEquals("gemini-3.1-flash-lite", g.sec(YzIsi.SOR, yeni).first())
        assertEquals(listOf("gemini-3.5-flash-lite"), g.sec(YzIsi.HAZIRLIK, yeni))
        // Liste okunmadıysa ya da bilinen model kalmadıysa tarifteki adlar.
        assertEquals("gemini-3.7-flash", g.sec(YzIsi.TERCUME, null).first())
        assertEquals("gemini-3.7-flash", g.sec(YzIsi.TERCUME, l("bambaska")).first())
        assertEquals(listOf("claude-sonnet-6", "claude-haiku-5-5"), tarifler.getValue("claude").sec(YzIsi.TERCUME, l("claude-sonnet-5-6", "claude-sonnet-6", "claude-haiku-4-5-20251001", "claude-haiku-5-5", "claude-opus-5-6")))
        assertEquals(listOf("gpt-6.1-terra", "gpt-6-luna"), tarifler.getValue("openai").sec(YzIsi.SOR, l("gpt-6.1-terra", "gpt-5.6-terra", "gpt-6-luna", "gpt-6-luna-healthcare", "gpt-6.2-sol")))
        // Çıkış tarihi biliniyorsa sürüm numarasına değil ona bakılır (4.20, 4.7'den eskidir).
        assertEquals(listOf("grok-4.7"), tarifler.getValue("grok").sec(YzIsi.SOR, listOf(SunulanModel("grok-4.20", 1), SunulanModel("grok-4.7", 2))))
    }

    @Test fun openRouterdaYalnizUcretsizYedekAlinir() {
        val o = tarifler.getValue("openrouter")
        val liste = listOf(SunulanModel("z-ai/glm-6:free", 5, 0.0, 0.0, 1_000_000), SunulanModel("yeni/model:free", 9, 0.0, 0.0, 200_000), SunulanModel("x/decider-1:free", 10, 0.0, 0.0, 200_000), SunulanModel("y/kisa:free", 11, 0.0, 0.0, 4096), SunulanModel("pahali/model", 12, 5.0, 9.0, 1_000_000))
        assertEquals(listOf("z-ai/glm-6:free", "yeni/model:free"), o.sec(YzIsi.TERCUME, liste))
        assertEquals(emptyList<String>(), o.sec(YzIsi.HAZIRLIK, liste))
    }

    @Test fun ucretHesabi() {
        assertEquals(0L, tarifler.getValue("gemini").ucret("gemini-4-flash", 1000, 1000, null))
        assertEquals(12_000L, tarifler.getValue("claude").ucret("claude-sonnet-9", 1000, 1000, null))
        // Fiyatı bilinmeyen model en pahalısından sayılır; sınır geç değil erken dolar.
        assertEquals(48_000L, tarifler.getValue("openai").ucret("bilinmeyen", 1000, 1000, null))
        assertEquals(14_000L, tarifler.getValue("openrouter").ucret("p", 1000, 1000, listOf(SunulanModel("p", 0, 5.0, 9.0))))
        assertEquals(listOf("3 istek", "3 istek · 1 sentten az", "3 istek · 2 sent", "3 istek · 1,25 dolar"), listOf(0L, 9L, 25_000L, 1_250_000L).map { YzKullanim.yazi(YzKullanim.Gun(3, it)) })
    }

    @Test fun claudeBicimi() {
        val c = tarifler.getValue("claude")
        val g = SohbetBicimi.govde("claude-sonnet-5-6", "S", "K", c.ek, c.bicim, json = true)
        assertTrue(g.startsWith("{\"model\":\"claude-sonnet-5-6\",\"max_tokens\":") && "\"system\":\"S\"" in g && "\"effort\":\"low\"" in g && "temperature" !in g && "response_format" !in g)
        assertEquals("https://api.anthropic.com/v1/messages", SohbetBicimi.sohbetAdresi(c.adres, c.bicim))
        assertTrue(tr.mehaz.app.ag.Ag.izinli(tr.mehaz.app.ag.Ag.Is.SOHBET, SohbetBicimi.sohbetAdresi(c.adres, c.bicim)) && tr.mehaz.app.ag.Ag.izinli(tr.mehaz.app.ag.Ag.Is.MODELLER, SohbetBicimi.modellerAdresi(c.adres, c.bicim)))
        assertEquals(mapOf("x-api-key" to "k", "anthropic-version" to "2023-06-01"), SohbetBicimi.basliklar(c.bicim, "k"))
        fun cevap(sebep: String) = SohbetBicimi.coz(200, """{"content":[{"type":"thinking","thinking":""},{"type":"text","text":"Mer"},{"type":"text","text":"haba"}],"stop_reason":"$sebep","usage":{"input_tokens":12,"output_tokens":3}}""")
        assertEquals(Sonuc.Metin("Merhaba", 12, 3), cevap("end_turn"))
        assertEquals(Sonuc.Gecici(), cevap("refusal"))
        assertEquals(Sonuc.Gecici(), cevap("max_tokens"))
        assertEquals(listOf(SunulanModel("claude-sonnet-5-6", 1_780_272_000)), SohbetBicimi.modeller("""{"data":[{"type":"model","id":"claude-sonnet-5-6","created_at":"2026-06-01T00:00:00Z"}],"has_more":false}"""))
    }

    @Test fun yeniModellerSicaklikAyariniReddeder() {
        for (t in tarifler.values) if (t.kimlik != "deepseek") assertTrue("temperature" !in SohbetBicimi.govde("m", "s", "k", t.ek, t.bicim))
    }

    @Test fun bakiyeCevaplari() {
        assertEquals(Sonuc.BakiyeYok, SohbetBicimi.coz(429, """{"error":{"code":"insufficient_quota","message":"You exceeded your current quota"}}"""))
        assertEquals(Sonuc.BakiyeYok, SohbetBicimi.coz(402, ""))
        assertEquals(Sonuc.BakiyeYok, SohbetBicimi.coz(400, "Your credit balance is too low to access the Anthropic API."))
        assertEquals(Sonuc.Gecici(), SohbetBicimi.coz(429, "You exceeded your current quota, please check your plan and billing details."))
    }

    /** Yedeğe anahtar girmez. */
    @Test fun yedekteAnahtarYok() {
        val y = YzAyari.yedeklenen(mapOf("anahtar-gemini" to "gizli", "liste-gemini" to "[]", "sira" to "claude,gemini", "kapali-gemini" to true, "sinir-claude" to 50.0, "adres" to "https://a/v1"))
        assertEquals(mapOf("sira" to "claude,gemini", "kapali-gemini" to true, "sinir-claude" to 50, "adres" to "https://a/v1"), y)
    }

    @Test fun telefonModelininTarifi() {
        val t = TelefonTarifi.oku(File("src/main/assets/model/telefon.json").readText())
        assertTrue(t.bayt > 1_000_000_000 && Regex("[0-9a-f]{64}").matches(t.ozet) && t.dosya.endsWith(".gguf"))
        assertTrue(t.istem("نص", "tr").let { "Turkish" in it && it.endsWith("نص") && "{" !in it })
        assertTrue("Arabic" in t.istem("soru", "ar"))
    }

    @Test fun openRouterinHakCevaplari() {
        assertEquals(Sonuc.Gecici(bugunluk = true), SohbetBicimi.coz(429, """{"error":{"message":"Rate limit exceeded: free-models-per-day. Add 10 credits","code":429}}"""))
        assertEquals(Sonuc.Gecici(), SohbetBicimi.coz(429, """{"error":{"message":"Rate limit exceeded: free-models-per-min.","code":429}}"""))
    }

    @Test fun openRouterinHazirModelleriUcretsizdir() {
        val o = tarifler.getValue("openrouter")
        assertTrue(o.modeller.isNotEmpty() && o.modeller.all { it.endsWith(":free") })
        assertTrue(o.isler.values.flatten().all { it.endsWith(":free") } && o.modelEk.keys.all { it in o.modeller })
        val b = Baglanti(o, o.adres, "k", o.modeller)
        assertEquals(mapOf("reasoning" to mapOf("enabled" to false)), b.ek("particle-ai/particle-1:free"))
        assertTrue("\"reasoning\":{\"enabled\":false}" in SohbetBicimi.govde("m", "s", "t", b.ek("particle-ai/particle-1:free")).replace(" ", ""))
        assertEquals(o.ek, b.ek("prime-intellect/intellect-4:free"))
    }
}
