package tr.mehaz.app.core.database.anlam

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream

/** Uydurma tokenizer.model (protobuf) ile SentencePiece BPE kodlaması. */
class SentencePieceTest {
    private class Pb {
        val o = ByteArrayOutputStream()
        fun varint(v: Long) {
            var x = v
            while (true) {
                if (x and 0x7FL.inv() == 0L) { o.write(x.toInt()); return }
                o.write(((x and 0x7F) or 0x80).toInt())
                x = x ushr 7
            }
        }
        fun etiket(alan: Int, tur: Int) = varint(((alan shl 3) or tur).toLong())
        fun tam(alan: Int, v: Long) { etiket(alan, 0); varint(v) }
        fun bayt(alan: Int, b: ByteArray) { etiket(alan, 2); varint(b.size.toLong()); o.write(b) }
        fun metin(alan: Int, s: String) = bayt(alan, s.toByteArray(Charsets.UTF_8))
        fun ondalik(alan: Int, f: Float) {
            etiket(alan, 5)
            val i = java.lang.Float.floatToIntBits(f)
            for (k in 0 until 4) o.write((i ushr (8 * k)) and 0xFF)
        }
        fun bitir(): ByteArray = o.toByteArray()
    }

    private fun model(
        parcalar: List<Triple<String, Float, Int>>,
        modelTuru: Int = 2,
        baytYedegi: Boolean = true,
        ekBasta: Boolean = false,
    ): ByteArray {
        val p = Pb()
        for ((s, puan, tur) in parcalar) {
            val q = Pb()
            q.metin(1, s)
            q.ondalik(2, puan)
            q.tam(3, tur.toLong())
            p.bayt(1, q.bitir())
        }
        val t = Pb()
        t.tam(3, modelTuru.toLong())
        t.tam(35, if (baytYedegi) 1 else 0)
        p.bayt(2, t.bitir())
        val n = Pb()
        n.metin(1, "identity")
        n.tam(3, if (ekBasta) 1 else 0)
        n.tam(4, 0)
        p.bayt(3, n.bitir())
        return p.bitir()
    }

    private val temel = buildList {
        add(Triple("<pad>", 0f, 3)); add(Triple("<eos>", 0f, 3)); add(Triple("<bos>", 0f, 3)); add(Triple("<unk>", 0f, 2))
        add(Triple("<x>", 0f, 4))
        for (b in listOf(0xC4, 0x9F, 0x41)) add(Triple("<0x%02X>".format(b), 0f, 6))
        add(Triple("a", -10f, 1)); add(Triple("b", -10f, 1)); add(Triple("c", -10f, 1)); add(Triple("▁", -10f, 1))
        add(Triple("ab", -3f, 1)); add(Triple("bc", -1f, 1)); add(Triple("abc", -2f, 1)); add(Triple("▁a", -0.5f, 1))
    }

    private fun sp(ekBasta: Boolean = false) = SentencePiece.oku(model(temel, ekBasta = ekBasta))
    private fun parcalar(s: SentencePiece, metin: String) = s.kodla(metin).map { s.parca(it) }

    @Test fun ozelBelirteclerOkunur() {
        val s = sp()
        assertEquals(0, s.bos); assertEquals(1, s.son); assertEquals(2, s.bas); assertEquals(3, s.bilinmeyen)
        assertEquals(temel.size, s.sozlukBoyutu)
    }

    /** Puanı yüksek çift önce: "bc" (-1) > "ab" (-3); sonra "a"+"bc" = "abc". */
    @Test fun puanSirasiylaBirlestirir() {
        val s = sp()
        assertEquals(listOf("abc"), parcalar(s, "abc"))
        assertEquals(listOf("ab", "ab"), parcalar(s, "abab"))
        assertEquals(listOf("▁a", "bc"), parcalar(s, " abc"))
    }

    @Test fun bosluklarAltCizgiOlurVeEkAyaraBagli() {
        assertEquals(listOf("abc", "▁a", "b"), parcalar(sp(), "abc ab"))
        assertEquals(listOf("▁a", "bc"), parcalar(sp(ekBasta = true), "abc"))
    }

    @Test fun sozluktaOlmayanBaytYedegiyle() {
        val s = sp()
        // "ğ" = C4 9F; "A" sözlükte yok ama <0x41> var.
        assertEquals(listOf("a", "<0xC4>", "<0x9F>", "<0x41>"), parcalar(s, "ağA"))
    }

    @Test fun baytYedegiYoksaBilinmeyen() {
        val s = SentencePiece.oku(model(temel, baytYedegi = false))
        assertArrayEquals(intArrayOf(s.bilinmeyen), s.kodla("ğ"))
    }

    @Test fun kullaniciTanimliBolunmez() {
        assertEquals(listOf("ab", "<x>", "c"), parcalar(sp(), "ab<x>c"))
    }

    @Test fun bosMetinBos() {
        assertEquals(0, sp().kodla("").size)
        assertEquals(3, sp().say("abc ab"))
    }

    @Test fun unigramReddedilir() {
        try {
            SentencePiece.oku(model(temel, modelTuru = 1))
            fail()
        } catch (e: BelirtecleyiciHatasi) {
            assertTrue(e.message!!.contains("BPE"))
        }
    }

    @Test fun bozukDosyaAnlasilirHata() {
        for (b in listOf(byteArrayOf(), byteArrayOf(0x0A, 0x7F, 1, 2), ByteArray(64) { 0xFF.toByte() })) {
            try {
                SentencePiece.oku(b)
                fail()
            } catch (e: BelirtecleyiciHatasi) {
                assertTrue(e.message!!.isNotEmpty())
            }
        }
    }

    /** Uzun metinde de doğru ve hızlı (öncelik kuyruğu). */
    @Test fun uzunMetin() {
        val s = sp()
        val t = "abc".repeat(5000)
        val k = s.kodla(t)
        assertEquals(5000, k.size)
        assertTrue(k.all { s.parca(it) == "abc" })
    }
}
