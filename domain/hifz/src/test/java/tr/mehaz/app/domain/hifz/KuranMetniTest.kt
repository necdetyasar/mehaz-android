package tr.mehaz.app.domain.hifz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.Veritabani
import java.io.File

class KuranMetniTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun ac(): Veritabani = HifzSemasi.ac(File(klasor.root, "hifz.db"), File(klasor.root, "yedek"))

    @Test fun yuklemeVeOkuma() = ac().use { vt ->
        val m = KuranMetni(vt)
        assertNull(m.etkin())
        assertNull(m.denetle())
        val paket = TanzilOkuyucu.oku(UydurmaTanzil.numarali())
        val s = m.iceAktar(paket, 1000L)
        assertTrue(s is KuranMetni.Sonuc.Eklendi)
        assertFalse((s as KuranMetni.Sonuc.Eklendi).oncekiVardi)
        val b = m.etkin()!!
        assertEquals(6236, b.ayetSayisi)
        assertEquals(paket.sha256, b.paketSha256)
        assertEquals("uthmani", b.tur)
        assertTrue(b.lisansBildirimi.contains("Tanzil Project"))
        assertEquals(KuranMetni.KAYNAK, b.kaynak)

        val fatiha = m.ayetler(MushafBilgisi.sureAraligi(1))
        assertEquals(7, fatiha.size)
        assertEquals(UydurmaTanzil.BESMELE, fatiha[0].metin)
        val bakara = m.ayetler(MushafBilgisi.sureAraligi(2))
        assertEquals(286, bakara.size)
        assertEquals(UydurmaTanzil.metin(2, 1), bakara[0].metin)
        assertEquals(2, bakara[0].sayfa)
        val kursi = bakara[254]
        assertEquals(255, kursi.ayet)
        assertEquals(3, kursi.cuz)
        assertEquals(42, kursi.sayfa)
        assertEquals(MushafBilgisi.cuzAraligi(30).count(), m.ayetler(MushafBilgisi.cuzAraligi(30)).size)
        assertEquals(listOf(112, 113, 114), m.ayetler(MushafBilgisi.sayfaAraligi(604)).map { it.sure }.distinct())
        assertEquals(0, m.denetle())
    }

    @Test fun ayniDosyaIkinciKezEklenmez() = ac().use { vt ->
        val m = KuranMetni(vt)
        val p = TanzilOkuyucu.oku(UydurmaTanzil.numarali())
        m.iceAktar(p, 1L)
        assertTrue(m.iceAktar(TanzilOkuyucu.oku(UydurmaTanzil.numarali()), 2L) is KuranMetni.Sonuc.ZatenVar)
        assertEquals(1L, m.etkin()!!.eklendi)
    }

    @Test fun yeniMetinEskisininYerineGecer() = ac().use { vt ->
        val m = KuranMetni(vt)
        m.iceAktar(TanzilOkuyucu.oku(UydurmaTanzil.numarali()), 1L)
        val s = m.iceAktar(TanzilOkuyucu.oku(UydurmaTanzil.duz()), 2L) as KuranMetni.Sonuc.Eklendi
        assertTrue(s.oncekiVardi)
        assertEquals("simple", m.etkin()!!.tur)
        assertEquals(1, vt.tek("SELECT count(*) FROM quran_edition") { it.int(0) })
        assertEquals(6236, vt.tek("SELECT count(*) FROM verse") { it.int(0) })
    }

    /** Yarıda kalan yükleme geri alınır; önceki metin aynen kalır (HIFZ.md: atomik). */
    @Test fun hataliYuklemeOncekiMetneDokunmaz() = ac().use { vt ->
        val m = KuranMetni(vt)
        m.iceAktar(TanzilOkuyucu.oku(UydurmaTanzil.numarali()), 1L)
        val once = m.etkin()
        val dogru = TanzilOkuyucu.oku(UydurmaTanzil.duz())
        // Sırası bozuk paket: yazma ortasında hata
        val bozukAyetler = dogru.ayetler.toMutableList().also { it[5000] = it[5001] }
        val bozuk = TanzilPaketi(bozukAyetler, dogru.tur, dogru.baslik, dogru.lisansBildirimi, "f".repeat(64))
        try {
            m.iceAktar(bozuk, 2L)
            fail("hata beklenirdi")
        } catch (_: IllegalStateException) {
        }
        assertEquals(once, m.etkin())
        assertEquals(6236, vt.tek("SELECT count(*) FROM verse") { it.int(0) })
        assertEquals(0, m.denetle())
    }

    @Test fun bozulmusAyetGosterilmez() = ac().use { vt ->
        val m = KuranMetni(vt)
        m.iceAktar(TanzilOkuyucu.oku(UydurmaTanzil.numarali()), 1L)
        vt.calistir("UPDATE verse SET text = text || 'x' WHERE sura=2 AND ayah=3")
        assertEquals(1, m.denetle())
        try {
            m.ayetler(MushafBilgisi.sureAraligi(2))
            fail("bozuk ayet gösterilmemeli")
        } catch (e: KuranMetni.MetinBozukHatasi) {
            assertEquals(2, e.sure)
            assertEquals(3, e.ayet)
        }
        assertEquals(7, m.ayetler(MushafBilgisi.sureAraligi(1)).size)
    }
}
