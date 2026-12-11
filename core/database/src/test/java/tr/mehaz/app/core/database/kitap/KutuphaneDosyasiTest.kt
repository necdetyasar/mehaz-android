package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.MiniJson
import java.io.File

class KutuphaneDosyasiTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun dosya(html: String): File = klasor.newFile().also { it.writeText(html) }

    @Test fun ornekKutuphaneTamOkunur() {
        val f = File(System.getProperty("mehaz.ornek.kutuphane"))
        val t = KutuphaneDosyasi.tara(f)
        assertEquals(listOf("ornektr", "ornekar", "ornekzengin"), t.kitaplar.map { it.id })
        val sayac = KutuphaneDosyasi.Sayac()
        for (k in t.kitaplar) {
            val sayfalar = KutuphaneDosyasi.sayfalar(f, t, k, sayac).toList()
            assertEquals(k.sayfaSayisi, sayfalar.size)
            assertEquals(k.sayfaNumaralari, sayfalar.map { it.no })
            assertEquals((0 until k.sayfaSayisi).toList(), sayfalar.map { it.sira })
            sayfalar.forEach { assertTrue(MiniJson.oku(it.bloklarJson) is List<*>) }
        }
        assertEquals("ar", t.kitaplar[1].dil)
        // Örnek kitapların zengin içeriği (H, F) izin listesine uyar: temizlikte hiçbir şey silinmez.
        assertEquals(0, sayac.silinenEtiket)
        assertEquals(0, sayac.silinenNitelik)
        assertEquals(0, sayac.bilinmeyenBlok)
    }

    @Test fun uydurmaKitapParcalarKarisikSiradaOlsaDaOkunur() {
        val k = UydurmaKutuphane.Kitap(
            id = "deneme-1", baslik = "Deneme Kitabı", nums = listOf(560, 561, 562, 563, 564), ch = 2,
            ns = listOf(564), at = List(564) { n -> if (n + 1 == 560) "Giriş" else null },
            sayfa = { no ->
                when (no) {
                    561 -> listOf(listOf("H", "<p onclick=\"x()\">zengin<script>kötü()</script></p>"), listOf("M", "künye"))
                    else -> listOf(listOf("p", "sayfa $no \u0001kalın\u0002"))
                }
            },
        )
        val f = dosya(UydurmaKutuphane.html(listOf(k), ters = true))
        val t = KutuphaneDosyasi.tara(f)
        val meta = t.kitaplar.single()
        assertEquals(3, meta.parcaSayisi)
        val sayac = KutuphaneDosyasi.Sayac()
        val s = KutuphaneDosyasi.sayfalar(f, t, meta, sayac).toList()
        assertEquals(listOf(560, 561, 562, 563, 564), s.map { it.no })
        assertEquals("Giriş", s[0].baslik)
        assertEquals(null, s[1].baslik)
        assertEquals(listOf(true, true, true, true, false), s.map { it.aranabilir })
        assertEquals("""[["H","<p>zengin</p>"],["M","künye"]]""", s[1].bloklarJson)
        assertEquals("[[\"p\",\"sayfa 560 \\u0001kalın\\u0002\"]]", s[0].bloklarJson)
        assertEquals(1, sayac.silinenEtiket)
        assertEquals(1, sayac.silinenNitelik)
    }

    @Test fun buyukHarfEtiketVeTekTirnakKabul() {
        val k = UydurmaKutuphane.Kitap(id = "b", baslik = "B", nums = listOf(1), ch = 5)
        val html = UydurmaKutuphane.html(listOf(k))
            .replace("<script", "<SCRIPT").replace("</script>", "</SCRIPT>")
            .replace("id=\"meta\"", "id='meta'")
        val f = dosya(html)
        val t = KutuphaneDosyasi.tara(f)
        assertEquals(1, KutuphaneDosyasi.sayfalar(f, t, t.kitaplar.single()).count())
    }

    private fun hataBekle(beklenenParca: String, blok: () -> Unit) {
        try {
            blok()
            fail("hata bekleniyordu: $beklenenParca")
        } catch (e: KitapDosyasiHatasi) {
            assertTrue("'${e.message}' içinde '$beklenenParca' yok", e.message!!.contains(beklenenParca))
        }
    }

    @Test fun metaYoksaAnlasilirHata() {
        hataBekle("Me'haz kütüphanesi değil") { KutuphaneDosyasi.tara(dosya("<html><body>merhaba</body></html>")) }
    }

    @Test fun eksikParca() {
        val k = UydurmaKutuphane.Kitap(id = "e", baslik = "Eksik", nums = listOf(1, 2, 3), ch = 1)
        val html = UydurmaKutuphane.html(listOf(k)).replace(Regex("""<script type="text/plain" id="d-e-2">[^<]*</script>"""), "")
        val f = dosya(html)
        val t = KutuphaneDosyasi.tara(f)
        val okunan = ArrayList<Int>()
        hataBekle("3. parçası dosyada yok") { KutuphaneDosyasi.sayfalariOku(f, t, t.kitaplar.single()) { okunan += it.no } }
        assertEquals(listOf(1, 2), okunan)
    }

    @Test fun sayfaNumarasiUyusmazsaHata() {
        val k = UydurmaKutuphane.Kitap(id = "n", baslik = "N", nums = listOf(1, 2), ch = 2, numaraKaydir = 1)
        val f = dosya(UydurmaKutuphane.html(listOf(k)))
        val t = KutuphaneDosyasi.tara(f)
        hataBekle("numarası 2, beklenen 1") { KutuphaneDosyasi.sayfalar(f, t, t.kitaplar.single()).toList() }
    }

    @Test fun bozukParca() {
        val k = UydurmaKutuphane.Kitap(id = "z", baslik = "Z", nums = listOf(1), ch = 1)
        val html = UydurmaKutuphane.html(listOf(k)).replace(Regex("""(id="d-z-0">)[^<]*"""), "$1QUJDRA==")
        val f = dosya(html)
        val t = KutuphaneDosyasi.tara(f)
        hataBekle("bozuk parça") { KutuphaneDosyasi.sayfalar(f, t, t.kitaplar.single()).toList() }
    }

    @Test fun metaDenetimleri() {
        hataBekle("artan") { KutuphaneDosyasi.metaCozumle("""[{"id":"a","title":"A","lang":"tr","ch":1,"nums":[2,1]}]""") }
        hataBekle("dil") { KutuphaneDosyasi.metaCozumle("""[{"id":"a","title":"A","lang":"fr","ch":1,"nums":[1]}]""") }
        hataBekle("kimliği") { KutuphaneDosyasi.metaCozumle("""[{"id":"../x","title":"A","lang":"tr","ch":1,"nums":[1]}]""") }
        hataBekle("birden çok") {
            KutuphaneDosyasi.metaCozumle("""[{"id":"a","title":"A","lang":"tr","ch":1,"nums":[1]},{"id":"a","title":"B","lang":"tr","ch":1,"nums":[1]}]""")
        }
        hataBekle("sayfa başlıkları") { KutuphaneDosyasi.metaCozumle("""[{"id":"a","title":"A","lang":"tr","ch":1,"nums":[1,2],"at":[3]}]""") }
        hataBekle("birim") { KutuphaneDosyasi.metaCozumle("""[{"id":"a","title":"A","lang":"tr","ch":1,"nums":[1],"unit":"<img src=x>"}]""") }
        hataBekle("içindekiler düzeyi") { KutuphaneDosyasi.metaCozumle("""[{"id":"a","title":"A","lang":"tr","ch":1,"nums":[1],"toc":[[9,"x",1]]}]""") }
        val m = KutuphaneDosyasi.metaCozumle("""[{"id":"a","title":" A ","ar":"","author":"Müellif","lang":"ar","hue":210,"ch":3,"nums":[1],"toc":[[1,"Bab",1]],"unit":"yazı"}]""").single()
        assertEquals("A", m.baslik)
        assertEquals(null, m.arapcaBaslik)
        assertEquals(210, m.renk)
        assertEquals("yazı", m.birim)
        assertEquals(listOf(IcindekilerSatiri(1, "Bab", 1)), m.icindekiler)
        assertFalse(m.aranmayanlar.contains(1))
    }

    private fun tekSayfa(vararg bloklar: List<Any?>): File {
        val k = UydurmaKutuphane.Kitap(id = "b", baslik = "B", nums = listOf(1), ch = 1, sayfa = { bloklar.toList() })
        return dosya(UydurmaKutuphane.html(listOf(k)))
    }

    private fun oku(f: File) = KutuphaneDosyasi.tara(f).let { t -> KutuphaneDosyasi.sayfalar(f, t, t.kitaplar.single()) }

    @Test fun okuyucununKacissizYazdigiAlanlarDenetlenir() {
        hataBekle("ilgili yazı") { oku(tekSayfa(listOf("R", "1\"><style>*{display:none}</style>"))) }
        hataBekle("blok türü") { oku(tekSayfa(listOf("p\" onclick=\"x", "a"))) }
        hataBekle("içeriği okunamayan") { oku(tekSayfa(listOf("p", 5))) }
        hataBekle("içeriği okunamayan") { oku(tekSayfa(listOf("H"))) }
        val s = oku(tekSayfa(listOf("R", "12, 15"), listOf("r"), listOf("x", null), listOf("Z", "bilinmeyen")))
        assertEquals("""[["R","12, 15"],["r"],["x",null],["Z","bilinmeyen"]]""", s.single().bloklarJson)
    }
}
