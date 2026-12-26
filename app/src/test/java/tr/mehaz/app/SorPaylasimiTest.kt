package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.Pasaj
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.sor.SorSonucu
import tr.mehaz.app.sor.SorYeri

class SorPaylasimiTest {
    private val kitap = KitapKaydi(
        id = "a", baslik = "Uydurma Eser", arapcaBaslik = null, muellif = "Uydurma Müellif", dil = "tr", birim = null, dal = null, cilt = "2. cilt",
        sayfaSayisi = 1, ilkSayfa = 1, sonSayfa = 1, eklenme = 0, konum = null, konumSirasi = null, konumZamani = null,
    )
    private fun yer(vararg c: String) = SorYeri(LafizArama.Bulgu("a", 0, 42, null, Pasaj("metin", emptyList(), false, false, 0)), emptyList(), c.toList())

    @Test fun cumleninKitabiVeSayfasiYazar() {
        val m = SorPaylasimi.metin(SorSonucu("Sabır nedir?", listOf(yer("Birinci.", "İkinci."), yer())), listOf(kitap))!!
        assertEquals("Sabır nedir?\n\nBirinci. İkinci.\n(Uydurma Eser, Uydurma Müellif, 2. cilt, s. 42)\n\nMe'haz · Yapay zekâ yazdı, yanılabilir.", m.replace("\u2068", "").replace("\u2069", ""))
    }

    @Test fun cumlesizCevapPaylasilmaz() = assertNull(SorPaylasimi.metin(SorSonucu("Sabır nedir?", listOf(yer())), listOf(kitap)))
}
