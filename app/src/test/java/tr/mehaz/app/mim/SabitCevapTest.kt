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
            "yapımcın kim", "sahibin kim", "kime aitsin", "kimin eserisin", "Mim'i kim yaptı", "seni hangi şirket geliştirdi",
        ).forEach { assertEquals(it, Konu.GELISTIREN, k(it)) }
    }

    @Test fun amacNeOlduguGizlilik() {
        listOf("ne işe yararsın", "amacın ne", "görevin nedir", "neler yapabilirsin", "ne yapabiliyorsun", "sana ne sorabilirim", "nasıl yardımcı olursun")
            .forEach { assertEquals(it, Konu.AMAC, k(it)) }
        listOf(
            "yapay zeka mısın", "Yapay zekâ mısın?", "robot musun", "insan mısın", "ChatGPT misin", "Google musun",
            "gemini misin", "hangi modelsin", "hangi yapay zekayı kullanıyorsun",
        ).forEach { assertEquals(it, Konu.NE_OLDUGU, k(it)) }
        listOf("internete bağlı mısın", "verilerim nereye gidiyor", "konuşmalarım kaydediliyor mu", "güvenli misin", "beni dinliyor musun")
            .forEach { assertEquals(it, Konu.GIZLILIK, k(it)) }
    }

    @Test fun selamlar() {
        listOf("selamünaleyküm", "Selamün aleyküm", "sa", "SA", "selamun aleykum hocam", "selamün aleyküm ve rahmetullah", "s.a.", "selamın aleyküm")
            .forEach { assertEquals(it, Konu.ALEYKUM_SELAM, k(it)) }
        listOf("merhaba", "Merhaba!", "selam", "slm", "günaydın", "iyi akşamlar", "hayırlı günler", "merhaba Mim")
            .forEach { assertEquals(it, Konu.SELAM, k(it)) }
        listOf("nasılsın", "naber", "merhaba nasılsın", "selam ne haber")
            .forEach { assertEquals(it, Konu.NASILSIN, k(it)) }
    }

    @Test fun konuSorulariModeleGider() {
        listOf(
            "Hz. Ömer kimdir?", "mürabaha ne demektir", "merhaba, abdestin farzları nelerdir?", "selam kelimesinin kökü ne",
            "İmam Gazali kimdir ve eserleri nelerdir", "Google hakkında ne düşünüyorsun bana uzun uzun anlat lütfen hemen şimdi",
            "namaz kılmayanın hükmü nedir", "", "iyi geceler", "kolay gelsin",
        ).forEach { assertNull(it, k(it)) }
    }

    @Test fun baskasinaYonelikSorularModeleGider() {
        // Denetim 1.14.2: Allah'a, meleklere, genel konulara dair sorular sabit cevaba düşmemeli.
        listOf(
            "Allah bizi izliyor mu", "Melekler amellerimizi kaydediyor mu", "Allah beni dinliyor mu",
            "Allah'tan başka kim sizi rızıklandırır", "Seni kim yarattı", "seni kim korur",
            "kripto para güvenli mi", "Faizsiz bankacılık güvenli mi?", "İslam'da gizlilik ilkesi nedir",
            "internet gerekli mi namaz vakitleri için", "Fıkıh hakkında neler biliyorsun",
            "İmam Şafii hakkında ne biliyorsun", "Bu işin neresi haram", "İslam ekonomisinde hangi model uygulanır",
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

    @Test fun aynKendiKimligiyleCevaplar() {
        val a = SabitCevap.AYN
        assertTrue(SabitCevap.bul("sen kimsin", null, a)!!.startsWith("Ben Ayn"))
        assertTrue(SabitCevap.bul("merhaba", null, a)!!.contains("Ben Ayn"))
        assertTrue(SabitCevap.bul("yapay zeka mısın", "X", a)!!.contains("Ayn'ım"))
        assertFalse(SabitCevap.bul("amacın ne", null, a)!!.contains("Tahkik"))
        assertEquals(Konu.GELISTIREN, SabitCevap.konu("Ayn'ı kim yaptı", a))
        assertTrue(SabitCevap.bul("selam ayn", null, a)!!.contains("Ben Ayn"))
        assertTrue(SabitCevap.bul("ayn nasılsın", null, a)!!.startsWith("İyiyim"))
        // Öbür asistanın adı hitap değildir: soru modele gider.
        assertNull(k("Ayn'ı kim yaptı"))
        assertNull(k("selam ayn"))
        assertNull(SabitCevap.konu("Mim'i kim geliştirdi", a))
        assertNull(SabitCevap.konu("selam mim", a))
        assertEquals(Konu.SELAM, k("selam mim"))
        assertNull(SabitCevap.konu("ayn harfi nedir", a))
        // "aynı" kelimesi Ayn'a hitap sayılmaz.
        assertNull(k("ikisi aynı şey mi"))
        assertTrue(SabitCevap.sabitMi(SabitCevap.AYN_ETIKETI) && SabitCevap.sabitMi(SabitCevap.ETIKET) && !SabitCevap.sabitMi("Kütüphane kaynağı değil"))
    }
}
