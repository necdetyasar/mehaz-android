package tr.mehaz.app.core.database.anlam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaDizini
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.EslesmeTuru
import tr.mehaz.app.core.database.arama.HibritArama
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.kitap.IceAktarici
import tr.mehaz.app.core.database.kitap.UydurmaKutuphane
import java.io.File
import java.security.MessageDigest

class HibritAramaTest {
    @get:Rule val klasor = TemporaryFolder()

    private val kitaplar = listOf(
        UydurmaKutuphane.Kitap(
            id = "bir", baslik = "Birinci", nums = (1..10).toList(), ch = 10,
            sayfa = { no ->
                when (no) {
                    2 -> listOf(listOf("p", "Namaz vakitleri ve namaz kılmanın edepleri anlatılır."))
                    5 -> listOf(listOf("p", "Salat kılınırken huşu gerekir; salat dinin direğidir."))
                    else -> listOf(listOf("p", "Uydurma sayfa $no ticaret"))
                }
            },
        ),
        UydurmaKutuphane.Kitap(
            id = "iki", baslik = "İkinci", nums = (1..4).toList(), ch = 4,
            sayfa = { no -> listOf(listOf("p", if (no == 3) "Bu sayfada namaz geçer, salat da geçer." else "Miras $no")) },
        ),
    )

    private fun hazir(): Veritabani {
        val f = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(kitaplar)) }
        val ozet = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        val vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))
        IceAktarici(vt).aktar(f, ozet)
        AramaDizini(vt).calis()
        return vt
    }

    private fun no(vt: Veritabani, kitap: String, sira: Int) = vt.tek("SELECT no FROM page WHERE book_id=? AND idx=?", kitap, sira) { it.int(0) }

    @Test fun lafizVeAnlamBirlesirTuruGorunur() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            AnlamDizini(vt).calis(g)
            val s = LafizSorgusu.olustur("namaz", AramaNormu.Kip.TUM_KELIMELER)!!
            val r = HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, null)
            val hepsi = r.bulgular.values.flatten()
            val tur = hepsi.associate { (it.kitap + ":" + no(vt, it.kitap, it.sira)) to it.eslesme }
            assertEquals(EslesmeTuru.IKISI, tur["bir:2"])
            assertEquals(EslesmeTuru.ANLAM, tur["bir:5"]) // "namaz" lafzı yok; anlamca yakın
            assertEquals(EslesmeTuru.IKISI, tur["iki:3"])
            // Lafız eşleşmesi boyalı, yalnız anlam eşleşmesi boyasız.
            val anlamOnly = hepsi.first { it.eslesme == EslesmeTuru.ANLAM && it.kitap == "bir" && no(vt, "bir", it.sira) == 5 }
            assertTrue(anlamOnly.pasaj.vurgular.isEmpty())
            assertTrue(anlamOnly.pasaj.metin.startsWith("Salat"))
            assertTrue(hepsi.first { it.eslesme == EslesmeTuru.IKISI }.pasaj.vurgular.isNotEmpty())
            assertEquals(r.kitaplar.sumOf { it.sayfa }, hepsi.size)
            assertTrue(r.anlamDurumu!!.hazir)
            assertTrue(r.lafizEksik.isEmpty())
            // Aynı sayfa iki kez görünmez.
            assertEquals(hepsi.size, hepsi.map { it.kitap to it.sira }.toSet().size)
        }
    }

    @Test fun rrfSirasi() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            AnlamDizini(vt).calis(g)
            val s = LafizSorgusu.olustur("namaz", AramaNormu.Kip.TAM_IFADE)!!
            val r = HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, null)
            // Her kitabın ilk sonucu iki listede de olan sayfa.
            assertEquals(EslesmeTuru.IKISI, r.bulgular.getValue("bir").first().eslesme)
            assertEquals(EslesmeTuru.IKISI, r.bulgular.getValue("iki").first().eslesme)
        }
    }

    @Test fun modelYoksaYalnizLafiz() {
        hazir().use { vt ->
            val s = LafizSorgusu.olustur("namaz", AramaNormu.Kip.TAM_IFADE)!!
            val r = HibritArama(vt).ara(s, null, null, null)
            assertNull(r.anlamDurumu)
            assertTrue(r.bulgular.values.flatten().all { it.eslesme == EslesmeTuru.LAFIZ })
            assertEquals(2, r.kitaplar.sumOf { it.sayfa })
        }
    }

    @Test fun kapsamUygulanir() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            AnlamDizini(vt).calis(g)
            val s = LafizSorgusu.olustur("namaz", AramaNormu.Kip.TAM_IFADE)!!
            val r = HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, listOf("iki"))
            assertEquals(setOf("iki"), r.bulgular.keys)
            assertTrue(HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, emptyList()).kitaplar.isEmpty())
        }
    }

    /** Anlam dizini yarımken sonuç verilir ve durum kısmîdir. */
    @Test fun kismiAnlamDizini() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            var hazir = 0
            AnlamDizini(vt).calis(g, parti = 2, iptalMi = { hazir >= 2 }, ilerleme = { hazir = it.hazirSayfa })
            val s = LafizSorgusu.olustur("namaz", AramaNormu.Kip.TAM_IFADE)!!
            val r = HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, null)
            assertTrue(!r.anlamDurumu!!.hazir)
            assertTrue(r.kitaplar.isNotEmpty())
        }
    }

    /** Alakasız anlam kuyruğu eşikle kesilir; lafız sonuçları eşikten etkilenmez. */
    @Test fun anlamEsigiKuyruguKeser() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            AnlamDizini(vt).calis(g)
            val s = LafizSorgusu.olustur("namaz", AramaNormu.Kip.TUM_KELIMELER)!!
            val gevsek = HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, null, esik = -1.0, pencere = 2.0)
            // Eşiksiz: anlam listesi dizindeki bütün sayfaları getirir (alakasız "ticaret"/"Miras" sayfaları da).
            assertEquals(14, gevsek.kitaplar.sumOf { it.sayfa })
            val sik = HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, null, esik = 1.01, pencere = 0.0)
            val l = sik.bulgular.values.flatten()
            assertTrue(l.none { it.eslesme == EslesmeTuru.ANLAM })
            assertEquals(2, l.size) // yalnız lafız sayfaları kalır
            val varsayilan = HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, null).kitaplar.sumOf { it.sayfa }
            assertTrue(varsayilan in 2 until 14)
        }
    }

    /** RRF puanı eşitse kelimesi geçen sayfa önce gelir. */
    @Test fun esitPuandaLafizOnce() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            AnlamDizini(vt).calis(g)
            val s = LafizSorgusu.olustur("ticaret", AramaNormu.Kip.TAM_IFADE)!!
            val r = HibritArama(vt).ara(s, g.sorgu("namaz"), g.modelOzeti, null, esik = -1.0, pencere = 2.0)
            // Lafız 1. ve anlam 1. aynı puanı alır (1/61); lafız olan önde.
            val ilk = r.bulgular.values.flatten().let { l -> r.kitaplar.first().kitap.let { k -> r.bulgular.getValue(k).first() } }
            assertTrue(ilk.eslesme != EslesmeTuru.ANLAM)
        }
    }
}
