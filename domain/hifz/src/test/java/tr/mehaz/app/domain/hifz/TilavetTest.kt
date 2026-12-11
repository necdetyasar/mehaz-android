package tr.mehaz.app.domain.hifz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.Veritabani
import java.io.File

class TilavetTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun ac(): Veritabani = HifzSemasi.ac(File(klasor.root, "hifz.db"), File(klasor.root, "yedek"))

    @Test fun dosyaAdiCozulur() {
        val a = TilavetDosyasi.coz("002255.MP3")!!
        assertEquals(2, a.sure)
        assertEquals(255, a.ayet)
        assertEquals("002255.mp3", a.dosyaAdi)
        assertEquals(MushafBilgisi.sira(2, 255), a.sira)
        assertEquals(6236, TilavetDosyasi.coz("114006.ogg")!!.sira)
        for (ad in listOf("002287.mp3", "115001.mp3", "001000.mp3", "002255.txt", "2255.mp3", "002255.mp3.exe", "abc.mp3", "")) {
            assertNull(ad, TilavetDosyasi.coz(ad))
        }
    }

    @Test fun sesBicimiDenetlenir() {
        fun b(vararg x: Int) = ByteArray(x.size) { x[it].toByte() }
        assertTrue(TilavetDosyasi.sesMi("ID3\u0004".toByteArray()))
        assertTrue(TilavetDosyasi.sesMi(b(0xFF, 0xFB, 0x90, 0x64)))
        assertTrue(TilavetDosyasi.sesMi(b(0xFF, 0xF1, 0x50, 0x80)))
        assertTrue(TilavetDosyasi.sesMi("OggS\u0000".toByteArray()))
        assertTrue(TilavetDosyasi.sesMi("fLaC".toByteArray()))
        assertTrue(TilavetDosyasi.sesMi(byteArrayOf(0, 0, 0, 0x20) + "ftypM4A ".toByteArray()))
        assertTrue(TilavetDosyasi.sesMi(TilavetPlani.sessizWav(1)))
        assertFalse(TilavetDosyasi.sesMi("<html>".toByteArray()))
        assertFalse(TilavetDosyasi.sesMi("PK\u0003\u0004".toByteArray()))
        assertFalse(TilavetDosyasi.sesMi(b(0xFF)))
        assertFalse(TilavetDosyasi.sesMi(ByteArray(0)))
    }

    @Test fun tekAyetBesKez() {
        val s = MushafBilgisi.sira(2, 255)
        val p = TilavetPlani.kur(s..s, { true }, TilavetPlani.Ayar(tekrar = 5))
        assertEquals((1..5).map { TilavetPlani.Oge.Ses(s, it, 5) }, p.ogeler)
        assertTrue(p.eksik.isEmpty())
    }

    @Test fun aralikDuraklamaVeDongu() {
        val a = MushafBilgisi.sira(2, 255)
        val r = a..a + 2
        val ayar = TilavetPlani.Ayar(tekrar = 3, duraklamaSn = 2)
        val p = TilavetPlani.kur(r, { true }, ayar)
        // 3 ayet × 3 okuyuş + aralarda 2 duraklama (son ayetten sonra yok)
        assertEquals(11, p.ogeler.size)
        assertEquals(TilavetPlani.Oge.Sessizlik(2, a + 1), p.ogeler[3])
        assertTrue(p.ogeler.last() is TilavetPlani.Oge.Ses)
        val d = TilavetPlani.kur(r, { true }, ayar.copy(dongu = true))
        assertEquals(TilavetPlani.Oge.Sessizlik(2, a), d.ogeler.last()) // döngüde baştan önce de duraklama
        val bos = TilavetPlani.kur(r, { true }, TilavetPlani.Ayar(tekrar = 1, duraklamaSn = 0, dongu = true))
        assertEquals(3, bos.ogeler.size)
    }

    @Test fun sesiOlmayanAyetAtlanir() {
        val a = MushafBilgisi.sira(1, 1)
        val p = TilavetPlani.kur(a..a + 6, { it != a + 2 }, TilavetPlani.Ayar(duraklamaSn = 1))
        assertEquals(listOf(a + 2), p.eksik)
        assertFalse(p.ogeler.any { it is TilavetPlani.Oge.Ses && it.sira == a + 2 })
        assertTrue(TilavetPlani.kur(a..a, { false }, TilavetPlani.Ayar()).bos)
    }

    @Test fun medyaKimligiGidipGelir() {
        val ogeler = TilavetPlani.kur(10..12, { true }, TilavetPlani.Ayar(tekrar = 3, duraklamaSn = 1, dongu = true)).ogeler
        ogeler.forEach { assertEquals(it, TilavetPlani.oge(it.medyaId)) }
        assertNull(TilavetPlani.oge("x:1"))
        assertNull(TilavetPlani.oge(null))
        assertNull(TilavetPlani.oge("a:1:b:3"))
    }

    @Test fun gecersizAyarReddedilir() {
        for (blok in listOf({ TilavetPlani.Ayar(tekrar = 2) }, { TilavetPlani.Ayar(duraklamaSn = 4) }, { TilavetPlani.Ayar(hiz = 3f) })) {
            try {
                blok()
                throw AssertionError("kabul edilmemeliydi")
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test fun sessizWavBasligi() {
        val w = TilavetPlani.sessizWav(2)
        assertEquals(44 + 8000 * 2 * 2, w.size)
        assertEquals("RIFF", String(w, 0, 4))
        assertEquals("WAVE", String(w, 8, 4))
        assertEquals("data", String(w, 36, 4))
        assertTrue(w.drop(44).all { it == 0.toByte() })
    }

    @Test fun kayitlarEklenirDegisirSilinir() = ac().use { vt ->
        val t = Tilavetler(vt)
        val kari = "Uydurma Kârî"
        val a1 = TilavetDosyasi.coz("001001.mp3")!!
        val a2 = TilavetDosyasi.coz("001002.mp3")!!
        val sha = "0".repeat(64)
        assertEquals(Tilavetler.Eklenen(true, null), t.ekle(kari, a1, Tilavetler.goreliYol(kari, a1), sha, 10, 1))
        t.ekle(kari, a2, Tilavetler.goreliYol(kari, a2), sha, 20, 1)
        // Aynı ayet başka uzantıyla: eski dosya silinmek üzere bildirilir, kayıt tek kalır.
        val a1ogg = TilavetDosyasi.coz("001001.ogg")!!
        val e = t.ekle(kari, a1ogg, Tilavetler.goreliYol(kari, a1ogg), sha, 30, 2)
        assertFalse(e.yeni)
        assertEquals(Tilavetler.goreliYol(kari, a1), e.eskiYol)
        assertEquals(Tilavetler.Eklenen(false, null), t.ekle(kari, a1ogg, Tilavetler.goreliYol(kari, a1ogg), sha, 30, 3))

        val k = t.kariler().single()
        assertEquals(kari, k.ad)
        assertEquals(2, k.ayetSayisi)
        assertEquals(1, k.sureSayisi)
        assertEquals(0, k.tamSureler)
        assertEquals(50L, k.bayt)

        val d = t.dosyalar(kari, MushafBilgisi.sureAraligi(1))
        assertEquals(setOf(1, 2), d.keys)
        assertTrue(d.getValue(1).endsWith("/001001.ogg"))
        assertTrue(t.dosyalar(kari, 3..3).isEmpty())
        assertTrue(t.dosyalar("başka", 1..7).isEmpty())

        for (n in 3..7) {
            val a = TilavetDosyasi.coz("00100$n.mp3")!!
            t.ekle(kari, a, Tilavetler.goreliYol(kari, a), sha, 1, 4)
        }
        assertEquals(1, t.kariler().single().tamSureler)

        assertEquals(7, t.sil(kari).size)
        assertTrue(t.kariler().isEmpty())
    }

    @Test fun dosyalarSureSinirindaDogru() = ac().use { vt ->
        val t = Tilavetler(vt)
        val sha = "0".repeat(64)
        for (ad in listOf("001007.mp3", "002001.mp3", "002002.mp3", "003001.mp3")) {
            val a = TilavetDosyasi.coz(ad)!!
            t.ekle("K", a, Tilavetler.goreliYol("K", a), sha, 1, 1)
        }
        val r = MushafBilgisi.sira(1, 7)..MushafBilgisi.sira(2, 2)
        assertEquals(listOf(7, 8, 9), t.dosyalar("K", r).keys.sorted())
    }

    @Test fun klasorVeAd() {
        assertEquals(Tilavetler.klasor("A"), Tilavetler.klasor(" A "))
        assertTrue(Tilavetler.klasor("../..").matches(Regex("k[0-9a-f]{12}")))
        assertEquals("Kârî", Tilavetler.adiDuzenle("  \n "))
        assertEquals("Ali", Tilavetler.adiDuzenle(" A\nli "))
    }

    @Test fun abAraligi() {
        assertEquals(10..10, AralikSecimi.basla(null, 10))
        assertEquals(10..20, AralikSecimi.bitir(10..10, 20))
        assertEquals(12..20, AralikSecimi.basla(10..20, 12))
        assertEquals(25..25, AralikSecimi.basla(10..20, 25)) // A, B'den sonra: tek ayet
        assertEquals(5..5, AralikSecimi.bitir(10..20, 5))
        assertEquals("2:255", AralikSecimi.yazi(AralikSecimi.tekAyet(MushafBilgisi.sira(2, 255))))
        assertEquals("1:7–2:2", AralikSecimi.yazi(MushafBilgisi.sira(1, 7)..MushafBilgisi.sira(2, 2)))
    }
}
