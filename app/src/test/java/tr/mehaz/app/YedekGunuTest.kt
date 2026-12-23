package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.kutuphane.YedekHatirlatma
import java.util.TimeZone

/** Ayarlar › Yedekleme satırındaki değer (3.3.1, K86): takvim gününe göre. */
class YedekGunuTest {
    private val b = TimeZone.getTimeZone("Europe/Istanbul")
    private val saat = 3_600_000L
    // 23 Aralık 2026 00.30 (İstanbul)
    private val simdi = 1_797_975_000_000L

    @Test fun gun_sayisi_takvime_gore() {
        assertEquals("Bugün", YedekHatirlatma.gunOnce(simdi, simdi, b))
        assertEquals("Dün", YedekHatirlatma.gunOnce(simdi - saat, simdi, b))
        assertEquals("12 gün önce", YedekHatirlatma.gunOnce(simdi - 12 * 24 * saat, simdi, b))
        assertEquals("Bugün", YedekHatirlatma.gunOnce(simdi + saat, simdi, b))
    }
}
