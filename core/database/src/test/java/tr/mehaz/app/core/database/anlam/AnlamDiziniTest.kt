package tr.mehaz.app.core.database.anlam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.IceAktarici
import tr.mehaz.app.core.database.kitap.KitapSilme
import tr.mehaz.app.core.database.kitap.UydurmaKutuphane
import java.io.File
import java.security.MessageDigest

class AnlamDiziniTest {
    @get:Rule val klasor = TemporaryFolder()

    private val kitaplar = listOf(
        UydurmaKutuphane.Kitap(
            id = "bir", baslik = "Birinci", nums = (1..20).toList(), ch = 10, ns = listOf(3),
            sayfa = { no ->
                when (no) {
                    7 -> listOf(listOf("h1", "Salat"), listOf("p", "Salat dinin direğidir ve vaktinde kılınır."))
                    9 -> listOf(listOf("p", "Siyam ramazan ayında tutulur."))
                    else -> listOf(listOf("p", "Uydurma sayfa $no ticaret alışveriş kitabı"))
                }
            },
        ),
        UydurmaKutuphane.Kitap(
            id = "iki", baslik = "İkinci", nums = (1..6).toList(), ch = 4,
            sayfa = { no -> listOf(listOf("p", "İkinci kitap sayfa $no miras feraiz")) },
        ),
    )

    private fun hazir(): Veritabani {
        val f = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(kitaplar)) }
        val ozet = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        val vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))
        IceAktarici(vt).aktar(f, ozet)
        return vt
    }

    private fun parca(vt: Veritabani) = vt.tek("SELECT count(*) FROM sem_chunk") { it.int(0) } ?: 0

    @Test fun sqliteVecPaketli() {
        Veritabani.bellekte().use { vt ->
            val a = Vektor.blob(floatArrayOf(1f, 0f))
            val b = Vektor.blob(floatArrayOf(0f, 1f))
            assertEquals(1.0, vt.tek("SELECT vec_distance_cosine(?, ?)", a, b) { it.double(0) }!!, 1e-6)
            assertEquals(0.0, vt.tek("SELECT vec_distance_cosine(?, ?)", a, a) { it.double(0) }!!, 1e-6)
            assertTrue(vt.tek("SELECT vec_version()") { it.metin(0) }!!.startsWith("v0.1."))
        }
    }

    @Test fun dizinlenirVeAranir() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            val d = AnlamDizini(vt)
            assertEquals(AnlamDizini.Durum(0, 25, 0, 2), d.durum(g.modelOzeti, g.boyut))
            assertEquals(AnlamDizini.Sonuc.HAZIR, d.calis(g, parti = 3))
            assertEquals(AnlamDizini.Durum(25, 25, 2, 2), d.durum(g.modelOzeti, g.boyut))
            assertEquals(25, parca(vt)) // her sayfa tek parça, aranmayan sayfa yok
            // 1.25.0: parça başlığı içindekilerden bölüm yolu (uydurma kitapta tek başlık "Başlık").
            assertEquals(setOf("Birinci — Başlık", "İkinci — Başlık"), g.basliklar)
            assertTrue(d.kusak(g.modelOzeti, g.boyut)!!.etkin)
            // "namaz" kelimesi kitapta yok; uydurma modelde "salat" ile aynı anlam.
            val e = d.ara(g.sorgu("namaz nasıl kılınır"), g.modelOzeti, null, 3)
            assertEquals("bir", e.first().kitap)
            assertEquals(7, vt.tek("SELECT no FROM page WHERE id=?", e.first().sayfaId) { it.int(0) })
            assertEquals(3, e.size)
            // Kapsam: yalnız ikinci kitap.
            assertTrue(d.ara(g.sorgu("namaz"), g.modelOzeti, listOf("iki"), 5).all { it.kitap == "iki" })
            // Başka modelin kuşağı yok: boş.
            assertTrue(d.ara(g.sorgu("namaz"), "b".repeat(64), null, 5).isEmpty())
        }
    }

    /** Parçalama sürümü değişince yeni kuşak bitene dek eski etkin kuşakla aranır (1.22.0 denetimi). */
    @Test fun yeniKusakKurulurkenEskisiyleAranir() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            val d = AnlamDizini(vt)
            assertEquals(AnlamDizini.Sonuc.HAZIR, d.calis(g))
            // Eski sürümün kuşağı gibi göster: yeni sürüm için kuşak yok.
            vt.calistir("UPDATE sem_gen SET chunk_version=chunk_version-1")
            assertNull(d.kusak(g.modelOzeti, g.boyut))
            assertTrue(d.aramaKusagi(g.modelOzeti, g.boyut)!!.etkin)
            assertEquals(7, vt.tek("SELECT no FROM page WHERE id=?", d.ara(g.sorgu("namaz"), g.modelOzeti, null, 1).first().sayfaId) { it.int(0) })
            assertFalse(d.durum(g.modelOzeti, g.boyut).hazir)
        }
    }

    /** Kesilirse kaldığı yerden sürer; yazılmış parti yeniden gömülmez. */
    @Test fun kaldigiYerdenSurer() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            val d = AnlamDizini(vt)
            var hazir = 0
            assertEquals(AnlamDizini.Sonuc.IPTAL, d.calis(g, parti = 4, iptalMi = { hazir >= 8 }, ilerleme = { hazir = it.hazirSayfa }))
            val ara = d.durum(g.modelOzeti, g.boyut)
            assertEquals(8, ara.hazirSayfa)
            assertFalse(ara.hazir)
            assertFalse(d.kusak(g.modelOzeti, g.boyut)!!.etkin)
            val once = g.belgeSayisi
            assertEquals(AnlamDizini.Sonuc.HAZIR, d.calis(g, parti = 4))
            assertEquals(25 - 8, g.belgeSayisi - once)
            assertEquals(25, parca(vt))
        }
    }

    /** Parti ortasında Durdur: bitmiş sayfalar yazılır, yarım sayfa atılır; sürdürünce kalandan devam. */
    @Test fun partiOrtasindaDurdurBitmisSayfalariKorur() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            val d = AnlamDizini(vt)
            var parcaBildirimi = 0
            assertEquals(
                AnlamDizini.Sonuc.IPTAL,
                d.calis(g, parti = 12, iptalMi = { g.belgeSayisi >= 5 }, parcaIlerleme = { _, _ -> parcaBildirimi++ }),
            )
            val ara = d.durum(g.modelOzeti, g.boyut)
            assertTrue(ara.hazirSayfa in 1..12)
            assertTrue(parcaBildirimi > 0)
            assertEquals(ara.hazirSayfa, parca(vt))
            assertEquals(AnlamDizini.Sonuc.HAZIR, d.calis(g, parti = 12))
            assertTrue(d.durum(g.modelOzeti, g.boyut).hazir)
            assertEquals(25, parca(vt))
        }
    }

    @Test fun oncelikliKitapOnceDizinlenir() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            val d = AnlamDizini(vt)
            var hazir = 0
            // "iki" eklenme sırasında ikinci; öncelik verilince ilk partiler onun.
            d.calis(g, parti = 4, iptalMi = { hazir >= 4 }, ilerleme = { hazir = it.hazirSayfa }, oncelik = listOf("iki"))
            val ikiYazilan = vt.tek("SELECT indexed_pages FROM sem_index WHERE book_id='iki'") { it.int(0) }
            val birYazilan = vt.tek("SELECT indexed_pages FROM sem_index WHERE book_id='bir'") { it.int(0) }
            assertTrue((ikiYazilan ?: 0) >= 4)
            assertEquals(0, birYazilan)
            assertEquals(AnlamDizini.Sonuc.HAZIR, d.calis(g, parti = 4, oncelik = listOf("yok", "iki")))
        }
    }

    @Test fun yerYoksaDurur() {
        hazir().use { vt ->
            assertEquals(AnlamDizini.Sonuc.YER_YOK, AnlamDizini(vt).calis(UydurmaGomucu(), yerVar = { false }))
            assertEquals(0, parca(vt))
        }
    }

    /** Yeni model: ayrı kuşak; bitene kadar eski durur, bitince eski silinir. */
    @Test fun modelDegisinceYeniKusak() {
        hazir().use { vt ->
            val d = AnlamDizini(vt)
            val eski = UydurmaGomucu()
            d.calis(eski)
            val yeni = UydurmaGomucu(boyut = 32, modelOzeti = "c".repeat(64))
            var hazir = 0
            d.calis(yeni, parti = 4, iptalMi = { hazir >= 4 }, ilerleme = { hazir = it.hazirSayfa })
            assertEquals(2, vt.tek("SELECT count(*) FROM sem_gen") { it.int(0) })
            assertTrue(d.kusak(eski.modelOzeti, eski.boyut)!!.etkin)
            assertFalse(d.ara(eski.sorgu("salat"), eski.modelOzeti, null, 2).isEmpty())
            assertEquals(AnlamDizini.Sonuc.HAZIR, d.calis(yeni))
            assertNull(d.kusak(eski.modelOzeti, eski.boyut))
            assertEquals(1, vt.tek("SELECT count(*) FROM sem_gen") { it.int(0) })
            assertEquals(25, parca(vt))
        }
    }

    @Test fun metinSurumuDegisinceKitapYenidenKurulur() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            val d = AnlamDizini(vt)
            d.calis(g)
            vt.calistir("UPDATE book SET text_revision=text_revision+1 WHERE id='iki'")
            assertFalse(d.durum(g.modelOzeti, g.boyut).hazir)
            val once = g.belgeSayisi
            assertEquals(AnlamDizini.Sonuc.HAZIR, d.calis(g))
            assertEquals(6, g.belgeSayisi - once)
            assertEquals(25, parca(vt))
        }
    }

    @Test fun kitapSilinincePercalarGider() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            AnlamDizini(vt).calis(g)
            assertTrue(KitapSilme(vt).sil("iki", kisiselDeSil = true))
            assertEquals(19, parca(vt))
            assertEquals(0, vt.tek("SELECT count(*) FROM sem_index WHERE book_id='iki'") { it.int(0) })
            assertEquals(AnlamDizini.Durum(19, 19, 1, 1), AnlamDizini(vt).durum(g.modelOzeti, g.boyut))
        }
    }

    @Test fun arsivdekiKitapAranmaz() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            val d = AnlamDizini(vt)
            d.calis(g)
            vt.calistir("UPDATE book SET archived_at=1 WHERE id='bir'")
            assertTrue(d.ara(g.sorgu("salat"), g.modelOzeti, null, 10).all { it.kitap == "iki" })
        }
    }

    @Test fun modelinKusaklariSilinir() {
        hazir().use { vt ->
            val a = UydurmaGomucu()
            val d = AnlamDizini(vt)
            d.calis(a)
            d.modelinKusaklariniSil("b".repeat(64))
            assertEquals(25, parca(vt))
            d.modelinKusaklariniSil(a.modelOzeti)
            assertEquals(0, parca(vt))
        }
    }

    @Test fun hepsiniSil() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            val d = AnlamDizini(vt)
            d.calis(g)
            d.hepsiniSil()
            assertEquals(0, parca(vt))
            assertNull(d.kusak(g.modelOzeti, g.boyut))
            assertNotNull(vt.tek("SELECT count(*) FROM page") { it.int(0) })
        }
    }
}
