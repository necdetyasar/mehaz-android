package tr.mehaz.app.core.database.arama

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.UydurmaGomucu
import tr.mehaz.app.core.database.kitap.IceAktarici
import tr.mehaz.app.core.database.kitap.UydurmaKutuphane
import java.io.File
import java.security.MessageDigest

/** K51: Tam ifade yalnız ifadenin kelime sınırlarıyla birebir geçtiği yerleri bulur (Lafız, Hibrit, Nakil). */
class KatiTamIfadeTest {
    @get:Rule val klasor = TemporaryFolder()

    private val sayfalar = mapOf(
        1 to "Abdestin farzı dörttür: yüzü yıkamak ve diğerleri.",
        2 to "Abdestin farzıdır ki bu böyledir.",
        3 to "Abdestin farzları burada sayılır.",
        4 to "Abdest farzı başka bir ifade.",
        5 to "Gusül abdestin farzı değildir; ve abdestin farzıdır denir.",
        6 to "Namaz kılmak her müslümana farzdır.",
    )

    private fun hazir(): Veritabani {
        val k = UydurmaKutuphane.Kitap(
            id = "k", baslik = "Kitap", nums = (1..6).toList(), ch = 6,
            sayfa = { no -> listOf(listOf("p", sayfalar.getValue(no))) },
        )
        val f = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(listOf(k))) }
        val ozet = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        val vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))
        IceAktarici(vt).aktar(f, ozet)
        AramaDizini(vt).calis()
        return vt
    }

    private fun tam(t: String) = LafizSorgusu.olustur(t, AramaNormu.Kip.TAM_IFADE)!!
    private fun tum(t: String) = LafizSorgusu.olustur(t, AramaNormu.Kip.TUM_KELIMELER)!!

    @Test fun lafizYalnizBirebir() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            assertEquals(2, a.ozet(tam("abdestin farzı"), null).toplamSayfa)
            val b = a.bulgular(tam("abdestin farzı"), "k", -1, 10)
            assertEquals(listOf(1, 5), b.map { it.sayfaNo })
            // Sayfa 5: yalnız birebir geçiş boyanır ve sayılır ("abdestin farzıdır" değil).
            assertEquals(1, b.last().pasaj.gecis)
            val p = b.last().pasaj
            assertEquals(listOf("abdestin farzı"), p.vurgular.map { p.metin.substring(it.first, it.last + 1) })
            // Büyük/küçük harf ve noktalama farkı yok sayılır.
            assertEquals(2, a.ozet(tam("ABDESTİN FARZI"), null).toplamSayfa)
            // Kelime ortasından başlayan ifade yok: "bdestin farzı" hiçbir yerde bulunmaz.
            assertEquals(0, a.ozet(tam("bdestin farzı"), null).toplamSayfa)
            // Tek kelime de kelimenin aynısı: "farz" yalnız "farz" geçen yerde (hiç yok).
            assertEquals(0, a.ozet(tam("farz"), null).toplamSayfa)
            // Tüm kelimeler esnek kalır.
            assertEquals(5, a.ozet(tum("abdest farz"), null).toplamSayfa)
        }
    }

    @Test fun hibritAnlamSonucuEklemez() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            AnlamDizini(vt).calis(g)
            val h = HibritArama(vt).ara(tam("abdestin farzı"), g.sorgu("abdestin farzı"), g.modelOzeti, null, esik = -1.0, pencere = 9.0)
            val hepsi = h.bulgular.values.flatten()
            assertEquals(setOf(1, 5), hepsi.map { it.sayfaNo }.toSet())
            assertTrue(hepsi.none { it.eslesme == EslesmeTuru.ANLAM })
            // Tüm kelimelerde anlam sonuçları gelebilir.
            val t = HibritArama(vt).ara(tum("namaz"), g.sorgu("namaz"), g.modelOzeti, null, esik = -1.0, pencere = 9.0)
            assertTrue(t.bulgular.values.flatten().any { it.eslesme == EslesmeTuru.ANLAM })
        }
    }

    @Test fun nakilYalnizBirebir() {
        hazir().use { vt ->
            val g = UydurmaGomucu()
            AnlamDizini(vt).calis(g)
            val r = NakilArama(vt, anlamEsigi = -1.0).ara(tam("abdestin farzı"), g.sorgu("abdestin farzı"), g.modelOzeti, null)
            val k = r.kanitlar.values.flatten()
            assertEquals(setOf(1, 5), k.map { it.sayfaNo }.toSet())
            assertTrue(k.none { it.eslesme == EslesmeTuru.ANLAM })
            assertEquals("Gusül abdestin farzı değildir; ve abdestin farzıdır denir.", k.first { it.sayfaNo == 5 }.alinti)
            assertTrue(NakilArama(vt).ara(tam("abdestin farzları burada yok"), null, null, null).kanitlar.isEmpty())
        }
    }
}
