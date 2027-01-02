package tr.mehaz.app.kutuphane

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.MiniJson

/** Kendi kitap deposu (4.3.0, K106); dosya adları uydurmadır. */
class KitapDeposuTest {
    private fun k(yol: String) = DepoKitabi("Kitaplarim/$yol", 1)

    @Test fun klasorDaliDosyaAdiKunyeyiVerir() {
        val a = k("Fıkıh/İlmihal/Uydurma İlmihal - Ali Veli, Ayşe Fatma.jsonl")
        assertEquals(listOf("Uydurma İlmihal", "Ali Veli, Ayşe Fatma", "cat-04-07", "tr", "Fıkıh", "İlmihal"), listOf(a.ad, a.muellif, a.dal, a.dil, a.klasor, a.altKlasor))
        val b = k("Akaid/Bir - İki Yol.pdf")
        assertEquals(listOf("Bir", "İki Yol", "cat-05", null), listOf(b.ad, b.muellif, b.dal, b.altKlasor))
        val c = k("Kürtçe Eserler/Pirtûka Çêkirî.jsonl")
        assertEquals(listOf("Pirtûka Çêkirî", null, "cat-13", "ku"), listOf(c.ad, c.muellif, c.dal, c.dil))
        assertEquals("ar", k("Hadis/كتاب مصنوع.epub").dil)
        // Yazımı az farklı klasör yine tanınır, uygulamada olmayan klasörün dalı boş kalır.
        assertEquals("cat-01", k("Kuran-ı Kerim/X.pdf").dal)
        assertNull(k("Hatıralarım/X.pdf").dal)
        assertEquals("", k("X.pdf").klasor)
    }

    @Test fun listeOkunurGizliVeBilinmeyenDosyaAtlanir() {
        val (kitaplar, klasorler) = DepoKitabi.oku(
            """[{"type":"directory","path":"Kitaplarim/Tefsir","size":0},{"type":"directory","path":"Kitaplarim/Tefsir/Rivayet","size":0},{"type":"directory","path":"Kitaplarim/Hatıralar","size":0},
            {"type":"file","path":"Kitaplarim/Tefsir/.gitkeep","size":0},{"type":"file","path":"Kitaplarim/Tefsir/Ek.zip","size":5},{"type":"file","path":"Kitaplarim/Tefsir/Uydurma.PDF","size":7},{"type":"file","path":"README.md","size":3}]""",
        )
        assertEquals(listOf("Kitaplarim/Tefsir/Uydurma.PDF" to 7L), kitaplar.map { it.yol to it.boyut })
        assertEquals(listOf("Tefsir", "Hatıralar"), DepoKitabi.sirala(listOf("Hatıralar") + klasorler))
    }

    @Test fun aramaHarfFarkiGozetmez() {
        val a = k("Siyer/Peygamberler/Kısas-ı Uydurma - Ahmed Şevket.jsonl")
        assertTrue(a.uyar("sevket kisas"))
        assertTrue(a.uyar("siyer"))
        assertFalse(a.uyar("tefsir"))
    }

    @Test fun yazabilenAnahtarReddedilir() {
        fun dene(s: String) = KitapDeposu.yazabilir(MiniJson.oku(s) as Map<*, *>)
        assertTrue(dene("""{"auth":{"accessToken":{"role":"write"}}}"""))
        assertFalse(dene("""{"auth":{"accessToken":{"role":"read"}}}"""))
        assertTrue(dene("""{"auth":{"accessToken":{"role":"fineGrained","fineGrained":{"scoped":[{"permissions":["repo.content.read","repo.write"]}]}}}}"""))
        assertFalse(dene("""{"auth":{"accessToken":{"role":"fineGrained","fineGrained":{"global":[],"scoped":[{"permissions":["repo.content.read"]}]}}}}"""))
        // Yapay zekâ çağırma yetkisi depoya yazmaz.
        assertFalse(dene("""{"auth":{"accessToken":{"role":"fineGrained","fineGrained":{"global":["inference.serverless.write"],"scoped":[{"permissions":["repo.content.read"]}]}}}}"""))
    }

    @Test fun tasinanDosyaAdindanTaninir() {
        val depo = listOf(k("Fıkıh/A.pdf"), k("Hadis/B.pdf"), k("Siyer/C.pdf"))
        assertEquals(setOf("Kitaplarim/Fıkıh/A.pdf", "Kitaplarim/Hadis/B.pdf"), KitapDeposu.eslestir(setOf("Kitaplarim/Fıkıh/A.pdf", "Kitaplarim/Diğer/B.pdf"), depo))
        // Aynı adlı iki ayrı kitap karışmaz: yolu depoda duran kayıt başkasını işaretlemez.
        assertEquals(setOf("Kitaplarim/Fıkıh/A.pdf"), KitapDeposu.eslestir(setOf("Kitaplarim/Fıkıh/A.pdf"), depo + k("Diğer/A.pdf")))
    }
}
