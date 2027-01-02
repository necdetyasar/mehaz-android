package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.core.database.yedek.GeriYukleme.Degisim
import tr.mehaz.app.core.database.yedek.GeriYukleme.Plan
import tr.mehaz.app.core.database.yedek.YedekKapsami
import tr.mehaz.app.core.database.yedek.YedekManifesti
import tr.mehaz.app.core.database.yedek.YedekSayilari

class GeriYuklemeMetniTest {
    private val s = YedekSayilari(9, 10647, 3, 2, 12, 4, 1)
    private val bos = Degisim(0, 0, 0)
    private fun plan(kapsam: YedekKapsami, vurgu: Degisim = bos, kitap: Degisim = bos, gidecek: List<String> = emptyList(), eksik: List<String> = emptyList()) =
        Plan(kapsam, s, s, kitap, bos, bos, vurgu, bos, bos, gidecek, eksik, 0)

    @Test fun tamYedek() {
        val p = plan(YedekKapsami.TAM, vurgu = Degisim(3, 1, 2), kitap = Degisim(0, 0, 1), gidecek = listOf("Fetvalar"))
        assertEquals(
            listOf(
                "Kütüphanenin tamamı yedektekiyle değiştirilecek: 9 kitap (10.647 sayfa).",
                "Kitaplar: 1 silinecek",
                "Vurgular ve notlar: 3 eklenecek, 1 yedektekiyle değişecek, 2 silinecek",
            ),
            GeriYuklemeMetni.satirlar(p, ayarDegisecek = false),
        )
        assertEquals(
            listOf("Yedekte olmayan 1 kitap silinecek: Fetvalar.", "Yedekte olmayan 2 kişisel kayıt (yer imi, vurgu, not, pasaj, İçindekiler başlığı, düzeltilen sayfa) silinecek."),
            GeriYuklemeMetni.uyarilar(p),
        )
    }

    @Test fun kisiselVeDegisiklikYok() {
        val p = plan(YedekKapsami.KISISEL, kitap = Degisim(0, 2, 0), eksik = listOf("A", "B", "C", "D"))
        assertEquals(listOf("Kitap bilgisi: 2 yedektekiyle değişecek", "Görünüm ayarları yedektekiyle değişecek."), GeriYuklemeMetni.satirlar(p, true))
        assertEquals(1, GeriYuklemeMetni.uyarilar(p).size)
        assertEquals("4 kitap kütüphanede yok (A, B, C …): kitap eklenince bilgisi, son sayfası ve notları kendiliğinden gelir.", GeriYuklemeMetni.uyarilar(p)[0])
        assertEquals(listOf("Bu yedek şimdiki verinle aynı; geri yüklemek bir şey değiştirmez."), GeriYuklemeMetni.satirlar(plan(YedekKapsami.KISISEL), false))
    }

    @Test fun baslik() {
        val m = YedekManifesti(1, YedekKapsami.KISISEL, "0.13.0", 4, 1796993100000L, s, emptyList())
        assertEquals("11 Aralık 2026 12:45 · Me'haz 0.13.0 · Kişisel veri ve katalog", GeriYuklemeMetni.baslik(m, java.util.TimeZone.getTimeZone("UTC")))
    }
}
