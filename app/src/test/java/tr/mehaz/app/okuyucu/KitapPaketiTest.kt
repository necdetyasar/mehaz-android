package tr.mehaz.app.okuyucu

import java.io.File
import java.util.Base64
import java.util.zip.Deflater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.MiniJson

class KitapPaketiTest {
    private val ornek by lazy { KitapPaketi.oku(File("src/main/assets/${KitapPaketi.ORNEK_VARLIK}").readText()) }

    @Test
    fun sampleAssetHasThreeBooksAndEveryPageOpens() {
        assertEquals(listOf("ornektr", "ornekar", "ornekzengin"), ornek.kitaplar.map { it.id })
        assertTrue(ornek.kitap("ornekar")!!.arapca)
        assertEquals("yazı", ornek.kitap("ornekzengin")!!.birim)
        for (k in ornek.kitaplar) {
            for (pi in 0 until k.sayfaSayisi) {
                val sayfa = ornek.sayfa(k.id, pi)
                assertNotNull("${k.id} $pi", sayfa)
                // Her sayfa [sayfaNo, bloklar] ve blok listesi dolu.
                val v = MiniJson.oku(sayfa!!) as List<*>
                assertEquals(2, v.size)
                assertTrue((v[1] as List<*>).isNotEmpty())
            }
        }
        // Sayfa numaraları meta ile aynı sırada.
        assertEquals(1.0, (MiniJson.oku(ornek.sayfa("ornektr", 0)!!) as List<*>)[0])
        assertEquals(3.0, (MiniJson.oku(ornek.sayfa("ornektr", 2)!!) as List<*>)[0])
    }

    @Test
    fun invalidPageRequestsReturnNull() {
        assertNull(ornek.sayfa("ornektr", -1))
        assertNull(ornek.sayfa("ornektr", 3))
        assertNull(ornek.sayfa("yok", 0))
    }

    @Test
    fun metaIsPassedThroughUnchanged() {
        val ham = Regex("""id="meta">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(File("src/main/assets/${KitapPaketi.ORNEK_VARLIK}").readText())!!.groupValues[1].trim()
        assertEquals(ham, ornek.metaJson)
    }

    @Test
    fun multiChunkBookPicksRightChunkAndOffset() {
        // ch=2, 5 sayfa → 3 parça; sayfa numarası 560'tan başlar (KITAP_BICIMI: 1'den başlamak zorunda değil).
        val sayfalar = (0 until 5).map { "[${560 + it},[[\"p\",\"s${560 + it}\"]]]" }
        val parcalar = sayfalar.chunked(2).mapIndexed { ci, l ->
            """<script type="text/plain" id="d-kitap-a-$ci">${sikistir("[" + l.joinToString(",") + "]")}</script>"""
        }
        val meta = """[{"id":"kitap-a","title":"Deneme","author":"","lang":"tr","ch":2,"nums":[560,561,562,563,564],"toc":[]}]"""
        val p = KitapPaketi.oku("""<script type="application/json" id="meta">$meta</script>""" + parcalar.joinToString("\n"))
        for (pi in 0 until 5) assertEquals(sayfalar[pi], p.sayfa("kitap-a", pi))
        assertEquals(560, p.kitap("kitap-a")!!.ilkSayfa)
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingChunkIsRejected() {
        val meta = """[{"id":"k","ch":2,"nums":[1,2,3],"toc":[]}]"""
        KitapPaketi.oku("""<script type="application/json" id="meta">$meta</script><script type="text/plain" id="d-k-0">${sikistir("[]")}</script>""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun unsafeBookIdIsRejected() {
        val meta = """[{"id":"../x","ch":2,"nums":[1],"toc":[]}]"""
        KitapPaketi.oku("""<script type="application/json" id="meta">$meta</script>""")
    }

    @Test
    fun corruptChunkGivesNullNotCrash() {
        val meta = """[{"id":"k","ch":2,"nums":[1],"toc":[]}]"""
        val p = KitapPaketi.oku("""<script type="application/json" id="meta">$meta</script><script type="text/plain" id="d-k-0">AAAA</script>""")
        assertNull(p.sayfa("k", 0))
    }

    private fun sikistir(s: String): String {
        val d = Deflater()
        d.setInput(s.toByteArray(Charsets.UTF_8))
        d.finish()
        val tampon = ByteArray(64 * 1024)
        val n = d.deflate(tampon)
        d.end()
        return Base64.getEncoder().encodeToString(tampon.copyOf(n))
    }
}
