package tr.mehaz.app.kutuphane

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.KutuphaneListesi
import tr.mehaz.app.core.ag.AgKoprusu
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.database.kitap.SamileListesi
import java.io.File

/** Tek kapak, doğrudan indirme adresi ve klasörden ekleme (K97). */
class BuyukKutuphaneTest {
    private fun k(id: String, baslik: String, cilt: String?, samile: Int? = null) = KitapKaydi(
        id = id, baslik = baslik, arapcaBaslik = null, muellif = "Müellif", dil = "ar", birim = null, dal = null, cilt = cilt,
        sayfaSayisi = 10, ilkSayfa = 1, sonSayfa = 10, eklenme = 0, konum = null, konumSirasi = null, konumZamani = null, samile = samile,
    )

    @Test fun ciltlerTekKapaktaSirayla() {
        val e = KutuphaneListesi.eserler(
            listOf(k("a", "Eser", "10. cilt", 5), k("x", "Tek", null), k("b", "Eser", "2. cilt", 5), k("c", "Eser", "Mukaddime", 5), k("d", "Eser", "1. cilt", 6), k("e", "Baska", "1. cilt"), k("f", "baska ", "2. cilt")),
        )
        assertEquals(listOf(listOf("c", "b", "a"), listOf("x"), listOf("d"), listOf("e", "f")), e.map { x -> x.ciltler.map { it.id } })
    }

    @Test fun herKitabinAdresiYardimcininIzinVerdigiYerde() {
        val l = File("src/main/assets/samile/liste.tsv").inputStream().use(SamileListesi::oku)
        assertTrue(l.kitaplar.size > 5000)
        for (k in l.kitaplar) assertTrue(k.yol, AgKoprusu.izinli(AgKoprusu.KITAP, SamileListesi.adres(k)))
    }

    @Test fun klasordenYalnizKitaplar() {
        for (a in listOf("a.pdf", "B.PDF", "k.epub", "x.txt")) assertTrue(a, KlasorOkuyucu.eklenir(a))
        for (a in listOf(".gizli.pdf", "resim.jpg", "uygulama.apk", "pdf")) assertFalse(a, KlasorOkuyucu.eklenir(a))
    }
}
