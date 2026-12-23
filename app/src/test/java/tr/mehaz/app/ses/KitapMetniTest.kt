package tr.mehaz.app.ses

import org.junit.Assert.assertEquals
import org.junit.Test

/** Örnek cümleler uydurmadır. */
class KitapMetniTest {
    private fun oku(vararg beklenen: String, metin: String) = assertEquals(beklenen.toList(), KitapMetni.cumleler(metin))

    @Test fun arapcaAtlanirTurkceOkunur() {
        oku("Namazın başı niyettir.", "Sonra tekbir alınır.", metin = "Namazın başı نية niyettir. Sonra tekbir alınır.")
        oku("Şöyle buyurulur: Örnek 12", metin = "Şöyle buyurulur: ﴿كلمة أخرى هنا﴾ (Örnek, 12)".replace(",", ""))
        // Yalnız Arapça ya da Arapçanın yanında tek tük kısaltma: okunmaz.
        oku(metin = "كلمة أخرى هنا")
        oku(metin = "كلمة أخرى هنا كلمة (Örnek 183)")
        oku(metin = "كَلِمَة ۝ ١٢")
        oku(metin = "— 12 —")
        oku(metin = "")
    }

    @Test fun kisaltmalarAcilirCumleBolunmez() {
        oku("Hazreti Örnek sallallahu aleyhi ve sellem geldi.", "Oturdu.", metin = "Hz. Örnek (s.a.v.) geldi. Oturdu.")
        oku("Örnek radıyallahu anh dedi.", metin = "Örnek (r.a.) dedi.")
        oku("Örnek radıyallahu anha dedi.", metin = "Örnek (r.anhâ) dedi.")
        oku("Su, toprak ve benzeri.", "Bunlar temizdir.", metin = "Su, toprak vb. Bunlar temizdir.")
        oku("Su ve benzeri şeyler temizdir.", metin = "Su vb. şeyler temizdir.")
        oku("bakınız cilt 2, sayfa 15.", metin = "bkz. c. 2, s. 15.")
        // Kısaltmaya benzeyen kelime olduğu gibi kalır.
        oku("Kasa ve masa.", metin = "Kasa ve masa.")
    }

    @Test fun satirSonuVeIsaretler() {
        oku("Bu kitap güzeldir.", metin = "Bu ki- tap güzeldir.")
        oku("a- Farz olan", metin = "a- Farz olan")
        oku("Birincisi, ikincisi.", metin = "Birincisi, كلمة, ikincisi.")
    }
}
