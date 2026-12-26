package tr.mehaz.app.yz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import tr.mehaz.app.yz.SohbetBicimi.Sonuc
import java.io.File
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList

/** Sağlayıcılar arası kendiliğinden geçiş (K102). */
class YapayZekaTest {
    private fun b(ad: String, vararg m: String) = Baglanti("https://$ad", "k", m.toList(), emptyMap(), ZoneId.of("UTC"))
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
        val l = SaglayiciTarifi.oku(File("src/main/assets/model/saglayicilar.json").readText())
        val o = l.first { it.kimlik == "openrouter" }
        assertTrue(o.modeller.isNotEmpty() && o.modeller.all { it.endsWith(":free") })
        assertTrue((o.isler.values.flatten() + o.modelEk.keys).all { it in o.modeller })
        val b = Baglanti(o.adres, "k", o.modeller, o.ek, o.gun, o.modelEk)
        assertEquals(mapOf("reasoning" to mapOf("enabled" to false)), b.ek("particle-ai/particle-1:free"))
        assertTrue("\"reasoning\":{\"enabled\":false}" in SohbetBicimi.govde("m", "s", "t", b.ek("particle-ai/particle-1:free")).replace(" ", ""))
        assertEquals(o.ek, b.ek("prime-intellect/intellect-4:free"))
    }
}
