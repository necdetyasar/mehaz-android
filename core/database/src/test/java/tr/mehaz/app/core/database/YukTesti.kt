package tr.mehaz.app.core.database

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.Gomucu
import tr.mehaz.app.core.database.arama.AramaDizini
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.KelimeArama
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.kitap.KitapSayilari
import tr.mehaz.app.core.database.kitap.Kitaplik
import tr.mehaz.app.core.database.sistem.Depolama
import tr.mehaz.app.core.database.yedek.Yedek
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Yük ölçümü (K97): MEHAZ_YUK=<klasör> verilince çalışır, normalde atlanır. Uydurma, kısa sayfalar; sayfa sayısı Şamile'nin
 * tamamı kadardır (MEHAZ_YUK_SAYFA, varsayılan 8 milyon). Dosya durur; ikinci çalışmada yalnız ölçer.
 */
class YukTesti {
    private fun <T> sure(ad: String, is_: () -> T): T {
        System.gc()
        val t = System.nanoTime()
        val r = is_()
        val r2 = Runtime.getRuntime()
        println("YUK $ad: ${(System.nanoTime() - t) / 1_000_000} ms, bellek ${(r2.totalMemory() - r2.freeMemory()) shr 20} MB -> $r")
        return r
    }

    @Test fun olc() {
        val k = System.getenv("MEHAZ_YUK")
        assumeTrue(k != null)
        val sayfa = System.getenv("MEHAZ_YUK_SAYFA")?.toInt() ?: 8_000_000
        val dosya = File(k!!, "yuk-$sayfa.db")
        val kur = !dosya.exists()
        KutuphaneSemasi.ac(dosya, File(k, "y")).use { vt ->
            if (kur) kur(vt, sayfa)
            val a = LafizArama(vt)
            fun s(m: String, kip: AramaNormu.Kip = AramaNormu.Kip.TUM_KELIMELER) = LafizSorgusu.olustur(m, kip)!!
            sure("raf listesi") { Kitaplik(vt).liste().size }
            sure("dizin durumu") { AramaDizini(vt).durum() }
            sure("dizin turu (is yok)") { AramaDizini(vt).calis() }
            for (m in listOf("kelbir", "kelbir kelyedi", "kelaltmis", "ke")) {
                var ilk = 0L
                val t = System.nanoTime()
                val o = sure("Bul '$m'") { a.ozet(s(m), null) { if (ilk == 0L) ilk = System.nanoTime() - t }.let { it.toplamSayfa to it.kitaplar.size } }
                println("YUK   ilk ara sonuç ${ilk / 1_000_000} ms, $o")
            }
            val o = a.ozet(s("kelbir"), null)
            sure("Bul pasajları (40 kitap)") { o.kitaplar.take(40).sumOf { a.bulgular(s("kelbir"), it.kitap, -1, 3).size } }
            sure("kök araması") { KelimeArama(vt).ara(listOf("kelbir kelyedi kelaltmis kelsekiz kelyetmisbin"), setOf("tr", "ar"), null, 40).size }
            sure("anlam izi taraması") { AnlamDizini(vt).ara("a".repeat(64), FloatArray(768) { if (it % 3 == 0) 1f else -0.5f }, "ar", null, 20).size }
            sure("yer dağılımı") { Depolama.dagilim(vt) }
            val y = File(k, "kisisel.db").also { it.delete() }
            sure("kişisel kopya") { Yedek.kopyala(dosya, y, false); y.length() shr 10 }
            val r = Runtime.getRuntime()
            assertTrue(r.totalMemory() - r.freeMemory() < 400L shl 20)
        }
    }

    private val BIRLER = "bir iki uc dort bes alti yedi sekiz dokuz on".split(' ')
    private fun ad(i: Int): String = buildString { append("kel"); var n = i; do { append(BIRLER[n % 10]); n /= 10 } while (n > 0) }

    private fun kur(vt: Veritabani, sayfa: Int) {
        val r = java.util.SplittableRandom(5)
        val adlar = Array(60_000) { ad(it) }
        // Zipf'e yakın: küçük numaralı kelimeler çok sık.
        fun kelime() = adlar[Math.pow(adlar.size.toDouble(), r.nextDouble()).toInt() - 1]
        val kitapBoyu = 1000
        vt.betik("PRAGMA synchronous=OFF; PRAGMA cache_size=-200000; DROP TRIGGER page_word_ins; DROP TRIGGER book_stat_ins;")
        val t = System.nanoTime()
        for (b in 0 until sayfa / kitapBoyu) vt.islem {
            val id = "k$b"
            vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,'ar',?,?)", id, "Kitap $b", "%064d".format(b), b + 1L)
            vt.hazirla("INSERT INTO page(id,book_id,idx,no,blocks) VALUES(?,?,?,?,?)").use { p ->
                vt.hazirla("INSERT INTO page_fts(rowid,text) VALUES(?,?)").use { f ->
                    vt.hazirla("INSERT INTO page_word(rowid,title,text) VALUES(?,'',?)").use { w ->
                        for (i in 0 until kitapBoyu) {
                            val n = b.toLong() * kitapBoyu + i + 1
                            val m = (0 until 7).joinToString(" ") { kelime() }
                            p.calistir(n, id, i, i + 1, "[[\"p\",\"$m\"]]")
                            f.calistir(n, " $m ")
                            w.calistir(n, tr.mehaz.app.core.database.arama.KabaKok.metin(m))
                        }
                    }
                }
            }
            vt.calistir("INSERT INTO search_index VALUES(?,1,?,?,?,?,1,1)", id, AramaNormu.SURUM, kitapBoyu, kitapBoyu, kitapBoyu)
            KitapSayilari.tamamla(vt, id)
            if (b % 1000 == 0) println("YUK kuruluyor $b ${(System.nanoTime() - t) / 1_000_000_000} sn")
        }
        vt.calistir("DELETE FROM word_todo")
        // Parça izleri: sayfa başına bir (asıl oran 2–3; süre doğru orantılıdır).
        AnlamDizini(vt).calis(object : Gomucu {
            override val ozet = "a".repeat(64)
            override val boyut = 768
            override fun belgeler(parcalar: List<Pair<String?, String>>) = parcalar.map { FloatArray(768) { 1f } }
        }, listOf("k0"))
        val gen = vt.tek("SELECT id FROM sem_gen") { it.long(0) }!!
        val bit = ByteArray(96 * 1000)
        for (b in 0 until sayfa / kitapBoyu) {
            val ids = ByteBuffer.allocate(8000).order(ByteOrder.LITTLE_ENDIAN)
            repeat(1000) { ids.putLong(100_000L + b * 1000L + it) }
            for (i in bit.indices step 8) ByteBuffer.wrap(bit).putLong(i, r.nextLong())
            vt.calistir("INSERT INTO sem_sketch(gen,book_id,lang,ids,bits) VALUES(?,?,'ar',?,?)", gen, "k$b", ids.array(), bit)
        }
        println("YUK kuruldu ${(System.nanoTime() - t) / 1_000_000_000} sn, ${vt.dosya!!.length() shr 20} MB")
    }
}
