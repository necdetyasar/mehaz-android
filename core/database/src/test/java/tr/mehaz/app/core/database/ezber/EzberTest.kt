package tr.mehaz.app.core.database.ezber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.sohbet.Yollar
import tr.mehaz.app.core.database.yedek.GeriYukleme
import tr.mehaz.app.core.database.yedek.Yedek
import tr.mehaz.app.core.database.yedek.YedekKapsami
import java.io.File

class EzberTest {
    @get:Rule val klasor = TemporaryFolder()
    private fun dosya(ad: String) = File(klasor.root, "$ad.db")
    private fun ac(ad: String): Veritabani = KutuphaneSemasi.ac(dosya(ad), File(klasor.root, "gecis-$ad"))

    /** py-fsrs 6.3.0 çıktısı (öğrenme adımsız, kaydırmasız): gün, puan, kararlılık, zorluk, aralık. */
    @Test fun fsrsResmiPaketleAyni() {
        val altin = """
            0,3,2.306500000,2.118103970,2;2,3,10.964332336,2.111214236,11;5,3,30.133231208,2.104331391,30;12,4,104.606080220,1.000000000,105
            0,4,8.295600000,1.000000000,8;8,1,1.388632461,7.026989569,1;1,3,3.594938000,7.015190949,4;3,3,9.060107743,7.003404127,9
            0,1,0.212000000,6.413300000,1;1,2,1.219217274,7.604209769,1;2,3,4.230049130,7.591833929,4;9,1,0.928350828,9.193680557,1;0,3,0.980220599,9.179715246,1
            0,2,1.293100000,5.112170706,1;1,4,7.385511550,3.464114298,7;40,3,63.807926552,3.455878553,64;3,2,69.014262226,5.640935596,69;90,3,187.290719848,5.630523030,187
        """.trimIndent()
        for (sira in altin.lines()) {
            var k: Fsrs.Kart? = null
            for (adim in sira.split(";")) {
                val (gun, puan, s, z, ara) = adim.split(",")
                k = Fsrs.degerlendir(k, gun.toInt(), puan.toInt())
                assertEquals(adim, s.toDouble(), k.kararlilik, 1e-6)
                assertEquals(adim, z.toDouble(), k.zorluk, 1e-6)
                assertEquals(adim, ara.toInt(), Fsrs.aralik(k))
            }
        }
    }

    @Test fun sureler() {
        assertEquals(114, Sureler.hepsi.size)
        assertEquals(6236, Sureler.hepsi.sumOf { it.ayet })
        assertEquals("Yâsîn 1–40", Sureler.baslik(36, 1, 40))
        assertEquals("Yâsîn", Sureler.baslik(36, 1, 83))
        assertEquals("Bakara 255", Sureler.baslik(2, 255, 255))
        assertNull(Sureler.baslik(36, 1, 84))
        assertNull(Sureler.baslik(36, 5, 4))
    }

    @Test fun yeniDersYakinSonraEskiOlur() {
        ac("a").use { vt ->
            val e = Ezber(vt)
            val g = 20_000L
            val b = e.ekle(" Mülk  1–5 ", 67, 1, 5, ezberde = false, bugun = g)
            assertEquals("Mülk 1–5", b.baslik)
            assertEquals(b.id, e.ekle("Mülk 1–5", 67, 1, 5, false, g).id)
            assertEquals(EzberTuru.YENI, b.tur(g))
            // Zayıf okunan ders ertesi gün yine derstir.
            var y = e.kaydet(b.id, EzberNotu.ZAYIF, "3. ayet", g)!!
            assertEquals(EzberTuru.YENI, y.tur(g + 1))
            assertEquals(g + 1, y.vade)
            assertEquals("3. ayet", y.takildigi)
            y = e.kaydet(b.id, EzberNotu.SAGLAM, "", g + 1)!!
            assertEquals(EzberTuru.YAKIN, y.tur(g + 1))
            // Yakın tekrarda ara iki günü geçmez.
            var gun = g + 1
            while (y.tur(gun) == EzberTuru.YAKIN) {
                assertTrue(y.vade - gun in 1..2)
                gun = y.vade
                y = e.kaydet(b.id, EzberNotu.SAGLAM, "", gun)!!
            }
            assertEquals(EzberTuru.ESKI, y.tur(gun))
            assertTrue("${y.vade - gun}", y.vade - gun in 3..30)
        }
    }

    @Test fun ayniGunDuzeltmekBirKezSayilirYarimIlerletmez() {
        ac("a").use { vt ->
            val e = Ezber(vt)
            val g = 20_000L
            val b = e.ekle("Yâsîn 1–40", 36, 1, 40, ezberde = true, bugun = g)
            assertEquals(EzberTuru.ESKI, b.tur(g))
            val beklenen = EzberNotu.entries.associateWith { e.aralik(b, it, g) }
            assertEquals(1, beklenen[EzberNotu.YARIM])
            assertTrue(beklenen[EzberNotu.ZAYIF]!! <= beklenen[EzberNotu.IYI]!! && beklenen[EzberNotu.IYI]!! < beklenen[EzberNotu.SAGLAM]!!)
            e.kaydet(b.id, EzberNotu.SAGLAM, "", g)
            val duz = e.kaydet(b.id, EzberNotu.ZAYIF, "", g)!!
            assertEquals(beklenen, EzberNotu.entries.associateWith { e.aralik(duz, it, g) })
            assertEquals(Fsrs.degerlendir(null, 0, 1), duz.kart)
            assertEquals(1, vt.tek("SELECT count(*) FROM hifz_log") { it.int(0) })
            // Yarım kaldı: kart ve son gün değişmez, yarın yine çıkar.
            val y = e.kaydet(b.id, EzberNotu.YARIM, "", g)!!
            assertNull(y.kart); assertNull(y.sonGun); assertEquals(g + 1, y.vade)
            assertEquals(1, e.calisilanGun(g))
            assertFalse(e.calistiMi(0, Long.MAX_VALUE))
            assertTrue(e.duzelt(b.id, "Yâsîn", 36, 1, 83))
            assertEquals("Yâsîn" to g + 1, e.bul(b.id)!!.let { it.baslik to it.vade })
            assertFalse(e.duzelt(b.id, " ", null, null, null))
        }
    }

    @Test fun gununIsiSinirliVeKacanYigilmaz() {
        ac("a").use { vt ->
            val e = Ezber(vt)
            val g = 20_000L
            repeat(6) { e.ekle("Eski $it", null, null, null, true, g + it) }
            e.ekle("Ders", null, null, null, false, g)
            val b = g + 20
            var gun = e.gun(b, 3)
            assertEquals(listOf("Ders", "Eski 0", "Eski 1", "Eski 2"), gun.kalan.map { it.baslik })
            assertEquals(3, gun.birikmis)
            e.kaydet(gun.kalan[1].id, EzberNotu.IYI, "", b)
            gun = e.gun(b, 3)
            assertEquals(listOf("Ders", "Eski 1", "Eski 2"), gun.kalan.map { it.baslik })
            assertEquals(listOf("Eski 0" to EzberNotu.IYI), gun.biten.map { it.first.baslik to it.second })
            assertEquals(4, gun.toplam)
            e.sil(gun.biten[0].first.id)
            assertEquals(0, vt.tek("SELECT count(*) FROM hifz_log") { it.int(0) })
        }
    }

    /** Ezber iki yedekte de vardır; Mim'in yolları yalnız Hafızam seçilince. Geri yükleme cihazdakini silmez, değiştirmez. */
    @Test fun yedekVeGeriYukleme() {
        ac("a").use { a ->
            val e = Ezber(a)
            val b = e.ekle("Kalem", 68, 1, 52, true, 100)
            e.kaydet(b.id, EzberNotu.IYI, "", 100)
            Yollar(a).apply { kullanildi("s1", "small_step", 5); kullanildi("s1", "goal", 6); sonuc("s1", true); sonuc("s1", false) }
            assertEquals(listOf(Yollar.Kayit("s1", "small_step", true, 5)), Yollar(a).liste())
            for (kapsam in YedekKapsami.entries) for (hafiza in listOf(false, true)) {
                val ad = "$kapsam-$hafiza"
                val zip = File(klasor.root, "$ad.zip")
                assertEquals(1, Yedek.al(dosya("a"), kapsam, "{}", "3.3.2", File(klasor.root, "calisma"), zip, hafiza = hafiza).sayilar.ezber)
                val acik = Yedek.ac(zip, File(klasor.root, "calisma"), File(klasor.root, "acik-$ad"))
                ac("b-$ad").use { v ->
                    Ezber(v).ekle("Yerel", null, null, null, false, 100)
                    val g = GeriYukleme(v)
                    g.hazirla(acik.vt)
                    assertEquals(GeriYukleme.Degisim(1, 0, 0), g.plan(acik.vt, kapsam).ezber)
                    g.uygula(acik.vt, kapsam, File(klasor.root, "onceki/$ad.db"))
                    assertEquals(setOf("Yerel", "Kalem"), Ezber(v).liste().map { it.baslik }.toSet())
                    assertEquals(EzberNotu.IYI, Ezber(v).bul(b.id)!!.not)
                    assertEquals(1, Ezber(v).calisilanGun(100))
                    assertEquals(if (hafiza) 1 else 0, Yollar(v).liste().size)
                }
            }
        }
    }

    /** Son yedi günün bölümleri: aynı bölüm her çalışma günü için bir kez, yarım kalan hiç. */
    @Test fun haftaninBolumleri() {
        ac("hafta").use { vt ->
            val e = Ezber(vt)
            val g = 20_000L
            val a = e.ekle("Mülk 1–5", 67, 1, 5, ezberde = true, bugun = g - 20)
            val b = e.ekle("Kalem 1–5", 68, 1, 5, ezberde = true, bugun = g - 20)
            e.kaydet(a.id, EzberNotu.IYI, "", g - 8)
            e.kaydet(a.id, EzberNotu.IYI, "", g - 3)
            e.kaydet(a.id, EzberNotu.IYI, "", g)
            e.kaydet(b.id, EzberNotu.YARIM, "", g)
            assertEquals(listOf(a.id, a.id), e.haftaninBolumleri(g).map { it.id })
            assertEquals(2, e.calisilanGun(g))
        }
    }
}
