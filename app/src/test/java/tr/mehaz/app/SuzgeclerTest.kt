package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.core.database.kitap.KitapKaydi
import java.time.LocalDate
import java.time.ZoneId

/** Görev 4.4: Araştır süzgeci (müellif, eser, dil) ve Defterim süzgeci (eser, tarih, renk). Veriler uydurmadır. */
class SuzgeclerTest {
    private fun k(id: String, baslik: String, muellif: String?, dil: String, dal: String? = "cat-04-01") = KitapKaydi(
        id = id, baslik = baslik, arapcaBaslik = null, muellif = muellif, dil = dil, birim = null, dal = dal, cilt = null,
        sayfaSayisi = 10, ilkSayfa = 1, sonSayfa = 10, eklenme = 0, konum = null, konumSirasi = null, konumZamani = null,
    )

    private val kitaplar = listOf(
        k("a1", "Birinci Arapça", "Müellif A", "ar"),
        k("a2", "İkinci Arapça", "Müellif B", "ar"),
        k("t1", "Türkçe Eser", "Müellif A", "tr"),
        k("t2", "Müellifsiz", null, "tr", dal = "cat-01-02"),
    )

    @Test
    fun bosSuzgecSuzmezKapsamNull() {
        assertTrue(AramaSuzgeci().bos)
        assertNull(SonucDuzeni.kapsam(kitaplar, emptySet(), emptySet(), AramaSuzgeci()))
        assertNull(AramaSuzgeci().ozet(kitaplar))
    }

    @Test
    fun muellifSecinceYalnizOnunKitaplari() {
        val s = AramaSuzgeci(muellifler = setOf("Müellif A"))
        assertEquals(listOf("a1", "t1"), SonucDuzeni.kapsam(kitaplar, emptySet(), emptySet(), s)!!.map { it.id })
    }

    @Test
    fun dilArapcaYalnizArapcaKitaplar() {
        val s = AramaSuzgeci(diller = setOf("ar"))
        assertEquals(listOf("a1", "a2"), SonucDuzeni.kapsam(kitaplar, emptySet(), emptySet(), s)!!.map { it.id })
        assertEquals("Arapça", s.ozet(kitaplar))
    }

    @Test
    fun turlerVeAyniTurdeVeya() {
        // Müellif A veya B, ve Türkçe: yalnız t1.
        val s = AramaSuzgeci(muellifler = setOf("Müellif A", "Müellif B"), diller = setOf("tr"))
        assertEquals(listOf("t1"), s.uygula(kitaplar).map { it.id })
        // Eser + dil uyuşmazsa boş.
        assertTrue(AramaSuzgeci(eserler = setOf("a1"), diller = setOf("tr")).uygula(kitaplar).isEmpty())
        assertEquals("Türkçe · 2 müellif", s.ozet(kitaplar))
    }

    @Test
    fun dalVeSuzgecBirlikte() {
        // Dal cat-01-02 yalnız t2; süzgeç Arapça → boş kapsam.
        assertEquals(emptyList<KitapKaydi>(), SonucDuzeni.kapsam(kitaplar, emptySet(), setOf("cat-01-02"), AramaSuzgeci(diller = setOf("ar"))))
        assertEquals(listOf("t2"), SonucDuzeni.kapsam(kitaplar, emptySet(), setOf("cat-01-02"), AramaSuzgeci(diller = setOf("tr")))!!.map { it.id })
    }

    @Test
    fun muellifsizKitapAyriSecenekSonda() {
        val sec = AramaSuzgeci.muellifSecenekleri(kitaplar)
        assertEquals(listOf("Müellif A" to 2, "Müellif B" to 1, AramaSuzgeci.MUELLIFSIZ to 1), sec)
        assertEquals(listOf("t2"), AramaSuzgeci(muellifler = setOf(AramaSuzgeci.MUELLIFSIZ)).uygula(kitaplar).map { it.id })
    }

    @Test
    fun kutuphanedeOlmayanSecimTemizlenir() {
        val s = AramaSuzgeci(muellifler = setOf("Müellif A", "Silinmiş"), eserler = setOf("a1", "yok"), diller = setOf("ar"))
        val t = s.temizle(kitaplar)
        assertEquals(setOf("Müellif A"), t.muellifler)
        assertEquals(setOf("a1"), t.eserler)
        assertEquals(setOf("ar"), t.diller)
        assertEquals("Arapça · Müellif A · Birinci Arapça", t.ozet(kitaplar))
    }

    // --- Defterim ---

    private val bolge: ZoneId = ZoneId.of("Europe/Istanbul")
    private fun gun(y: Int, a: Int, g: Int, saat: Int = 12): Long = LocalDate.of(y, a, g).atTime(saat, 0).atZone(bolge).toInstant().toEpochMilli()
    private val simdi = gun(2026, 12, 11, 15)

    private fun v(id: String, kitap: String, renk: Int, zaman: Long, not: String = "") = Defter.Kayit(
        Defter.Tur.VURGU, id, kitap, "Kitap $kitap", null, null, 1, null, renk, "alıntı $id", not, zaman,
    )

    private val vurgular = listOf(
        v("1", "x", 2, gun(2026, 12, 11, 0)), // bugün gece yarısından hemen sonra
        v("2", "x", 1, gun(2026, 12, 5)), // 6 gün önce
        v("3", "y", 2, gun(2026, 12, 4, 23)), // 7 gün önce
        v("4", "x", 2, gun(2026, 1, 1)),
        v("5", "y", 3, gun(2025, 6, 1)),
    )

    @Test
    fun eserVeYesilSayisiDogru() {
        val s = DefterSuzgeci(eserler = setOf("x"), renkler = setOf(2))
        assertEquals(listOf("1", "4"), s.uygula(vurgular, renkli = true, simdi = simdi, bolge = bolge).map { it.id })
        // Renksiz bölümde (yer imi, pasaj) renk süzmez.
        assertEquals(listOf("1", "2", "4"), s.uygula(vurgular, renkli = false, simdi = simdi, bolge = bolge).map { it.id })
        assertFalse(DefterSuzgeci(renkler = setOf(2)).etkin(renkli = false))
    }

    @Test
    fun tarihHazirSecimleriGunSinirli() {
        fun ids(t: TarihSecimi) = DefterSuzgeci(tarih = t).uygula(vurgular, true, simdi, bolge).map { it.id }
        assertEquals(listOf("1"), ids(TarihSecimi.BUGUN))
        assertEquals(listOf("1", "2"), ids(TarihSecimi.SON_7))
        assertEquals(listOf("1", "2", "3"), ids(TarihSecimi.SON_30))
        assertEquals(listOf("1", "2", "3", "4"), ids(TarihSecimi.SON_365))
        assertEquals(5, ids(TarihSecimi.TUMU).size)
    }

    @Test
    fun tarihAraligiIkiUcDahil() {
        val s = DefterSuzgeci(tarih = TarihSecimi.ARALIK, aralikBas = LocalDate.of(2026, 12, 4), aralikSon = LocalDate.of(2026, 12, 5))
        assertEquals(listOf("2", "3"), s.uygula(vurgular, true, simdi, bolge).map { it.id })
        val tek = DefterSuzgeci(tarih = TarihSecimi.ARALIK, aralikBas = LocalDate.of(2025, 6, 1), aralikSon = LocalDate.of(2025, 6, 1))
        assertEquals(listOf("5"), tek.uygula(vurgular, true, simdi, bolge).map { it.id })
        assertEquals("1 Haz 2025", tek.tarihOzeti())
    }

    @Test
    fun aramaVeSuzgecBirlikteDisaAktarmaSuzulmusuAlir() {
        val s = DefterSuzgeci(eserler = setOf("y"))
        val gorunen = s.uygula(DefterListesi.ara(vurgular, "alıntı 5"), true, simdi, bolge)
        assertEquals(listOf("5"), gorunen.map { it.id })
        val metin = DefterAktarimi.yaz(listOf(DefterAktarimi.Bolum("Vurgular", gorunen)), DefterAktarimi.Bicim.MARKDOWN, simdi)
        assertTrue("alıntı 5" in metin)
        assertFalse("alıntı 3" in metin)
    }

    @Test
    fun eserSecenekleriKayitSayisiyla() {
        assertEquals(listOf(Triple("x", "Kitap x", 3), Triple("y", "Kitap y", 2)), DefterSuzgeci.eserSecenekleri(vurgular))
        assertEquals("Kitap x · Yeşil · Son 7 gün", DefterSuzgeci(setOf("x"), TarihSecimi.SON_7, renkler = setOf(2)).ozet(true) { "Kitap $it" })
    }
}
