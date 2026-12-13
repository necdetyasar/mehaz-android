package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.mim.SabitCevap.Konu

class SabitCevapTest {
    private fun k(s: String) = SabitCevap.konu(s)

    @Test fun kimlikVeGelistiren() {
        listOf("sen kimsin", "Kimsin sen?", "kimsin", "adın ne", "Senin ismin nedir?", "kendini tanıt", "sen nesin", "tanışalım")
            .forEach { assertEquals(it, Konu.KIMLIK, k(it)) }
        listOf(
            "seni kim geliştirdi", "Seni kim yaptı?", "seni kim programladı", "kim tarafından geliştirildin",
            "yapımcın kim", "sahibin kim", "kime aitsin", "Mim'i kim yaptı", "seni hangi şirket geliştirdi",
        ).forEach { assertEquals(it, Konu.GELISTIREN, k(it)) }
    }

    @Test fun amacNeOlduguGizlilik() {
        listOf("ne işe yararsın", "amacın ne", "görevin nedir", "neler yapabilirsin", "sana ne sorabilirim", "nasıl yardımcı olursun")
            .forEach { assertEquals(it, Konu.AMAC, k(it)) }
        listOf(
            "yapay zeka mısın", "Yapay zekâ mısın?", "robot musun", "insan mısın", "ChatGPT misin", "Google musun",
            "gemini misin", "hangi modelsin", "hangi yapay zekayı kullanıyorsun",
        ).forEach { assertEquals(it, Konu.NE_OLDUGU, k(it)) }
        listOf("internete bağlı mısın", "verilerim nereye gidiyor", "konuşmalarım kaydediliyor mu", "güvenli misin", "beni dinliyor musun")
            .forEach { assertEquals(it, Konu.GIZLILIK, k(it)) }
    }

    @Test fun selamlar() {
        listOf("selamünaleyküm", "Selamün aleyküm", "sa", "SA", "selamun aleykum hocam")
            .forEach { assertEquals(it, Konu.ALEYKUM_SELAM, k(it)) }
        listOf("merhaba", "Merhaba!", "selam", "slm", "günaydın", "iyi akşamlar", "iyi geceler", "hayırlı günler", "merhaba Mim")
            .forEach { assertEquals(it, Konu.SELAM, k(it)) }
        listOf("nasılsın", "naber", "merhaba nasılsın", "selam ne haber")
            .forEach { assertEquals(it, Konu.NASILSIN, k(it)) }
    }

    @Test fun konuSorulariModeleGider() {
        listOf(
            "Hz. Ömer kimdir?", "mürabaha ne demektir", "merhaba, abdestin farzları nelerdir?", "selam kelimesinin kökü ne",
            "İmam Gazali kimdir ve eserleri nelerdir", "Google hakkında ne düşünüyorsun bana uzun uzun anlat lütfen hemen şimdi",
            "namaz kılmayanın hükmü nedir", "",
        ).forEach { assertNull(it, k(it)) }
    }

    @Test fun uzunMesajYakalanmaz() {
        assertNull(k("sen kimsin bir de bana namazın farzlarını ayrıntılı olarak anlatır mısın lütfen"))
    }

    @Test fun cevaplar() {
        assertTrue(SabitCevap.bul("sen kimsin", null)!!.contains("Necdet Yaşar"))
        val m = SabitCevap.bul("yapay zeka mısın", "Gemma 4 E4B")!!
        assertTrue(m.contains("(şu an: Gemma 4 E4B)"))
        assertFalse(SabitCevap.bul("yapay zeka mısın", null)!!.contains("şu an"))
        assertTrue(SabitCevap.bul("sa", null)!!.startsWith("Aleyküm selam"))
        assertTrue(SabitCevap.bul("merhaba", null)!!.startsWith("Merhaba! Ben Mim"))
        assertTrue(SabitCevap.bul("amacın ne", null)!!.contains("**Tahkik:**"))
        assertFalse(SabitCevap.bul("seni kim geliştirdi", null)!!.contains("Google"))
    }
}
