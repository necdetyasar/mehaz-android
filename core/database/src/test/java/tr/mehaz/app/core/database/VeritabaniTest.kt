package tr.mehaz.app.core.database

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VeritabaniTest {
    @get:Rule val klasor = TemporaryFolder()

    @Test fun paketliMotorBeklenenSurumVeAyarlarla() {
        assertEquals("3.54.1", Veritabani.motorSurumu)
        assertTrue(Veritabani.derlemeAyariVar("ENABLE_FTS5"))
        assertTrue(Veritabani.derlemeAyariVar("OMIT_LOAD_EXTENSION"))
        assertTrue(Veritabani.derlemeAyariVar("DEFAULT_FOREIGN_KEYS"))
    }

    @Test fun metinlerBozulmadanGidipGelir() {
        Veritabani.bellekte().use { vt ->
            vt.betik("CREATE TABLE t(a TEXT)")
            val ornekler = listOf(
                "İstanbul ığdır ŞĞÜÖÇ",
                "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                "ayet ۝ ve süs 🌙 (BMP dışı)",
                "tırnak ' ve \" ve ; DROP TABLE t; --",
                "",
                "satır\u0000sonu sıfır karakterli",
            )
            ornekler.forEach { vt.calistir("INSERT INTO t(a) VALUES(?)", it) }
            assertEquals(ornekler, vt.sorgu("SELECT a FROM t ORDER BY rowid") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM sqlite_master WHERE name='t'") { it.int(0) })
        }
    }

    @Test fun turlerVeBos() {
        Veritabani.bellekte().use { vt ->
            vt.betik("CREATE TABLE t(a, b, c, d, e)")
            val blob = byteArrayOf(0, 1, -1, 127)
            vt.calistir("INSERT INTO t VALUES(?,?,?,?,?)", null, 42, Long.MAX_VALUE, 1.5, blob)
            vt.tek("SELECT a,b,c,d,e FROM t") { s ->
                assertTrue(s.bosMu(0))
                assertNull(s.metin(0))
                assertNull(s.longVeyaBos(0))
                assertEquals(42, s.int(1))
                assertEquals(Long.MAX_VALUE, s.long(2))
                assertEquals(1.5, s.double(3), 0.0)
                assertArrayEquals(blob, s.blob(4))
                assertEquals("e", s.ad(4))
                assertEquals(5, s.sutunSayisi)
            }
        }
    }

    @Test fun ikiKomutTekIfadedeReddedilir() {
        Veritabani.bellekte().use { vt ->
            vt.betik("CREATE TABLE t(a)")
            try {
                vt.calistir("INSERT INTO t VALUES(1); DROP TABLE t")
                fail()
            } catch (e: SqliteHatasi) {
                // beklenen
            }
            assertEquals(0, vt.tek("SELECT count(*) FROM t") { it.int(0) })
        }
    }

    @Test fun parametreSayisiDenetlenir() {
        Veritabani.bellekte().use { vt ->
            vt.betik("CREATE TABLE t(a)")
            try {
                vt.calistir("INSERT INTO t VALUES(?)")
                fail()
            } catch (e: IllegalArgumentException) {
                // beklenen
            }
        }
    }

    @Test fun islemHatadaTamamenGeriAlinir() {
        Veritabani.bellekte().use { vt ->
            vt.betik("CREATE TABLE t(a INTEGER PRIMARY KEY)")
            try {
                vt.islem {
                    vt.calistir("INSERT INTO t VALUES(1)")
                    vt.calistir("INSERT INTO t VALUES(1)") // UNIQUE ihlali
                }
                fail()
            } catch (e: SqliteHatasi) {
                assertEquals(19, e.birincilKod) // SQLITE_CONSTRAINT
            }
            assertEquals(0, vt.tek("SELECT count(*) FROM t") { it.int(0) })
            assertFalse(vt.islemde)
        }
    }

    @Test fun icIceIslemYalnizIcKismiGeriAlir() {
        Veritabani.bellekte().use { vt ->
            vt.betik("CREATE TABLE t(a)")
            vt.islem {
                vt.calistir("INSERT INTO t VALUES(1)")
                runCatching {
                    vt.islem {
                        vt.calistir("INSERT INTO t VALUES(2)")
                        error("iç hata")
                    }
                }
                vt.calistir("INSERT INTO t VALUES(3)")
            }
            assertEquals(listOf(1, 3), vt.sorgu("SELECT a FROM t ORDER BY a") { it.int(0) })
        }
    }

    @Test fun dosyaWalKipindeVeYabanciAnahtarAcik() {
        val f = klasor.newFile("a.db").also { it.delete() }
        Veritabani.ac(f).use { vt ->
            assertEquals("wal", vt.tek("PRAGMA journal_mode") { it.metin(0) })
            assertEquals(1, vt.tek("PRAGMA foreign_keys") { it.int(0) })
            vt.betik("CREATE TABLE t(a)")
            vt.calistir("INSERT INTO t VALUES('kalıcı')")
        }
        Veritabani.ac(f).use { vt ->
            assertEquals("kalıcı", vt.tek("SELECT a FROM t") { it.metin(0) })
        }
    }

    @Test fun yedekTutarliKopyaVeVarOlaniEzmez() {
        val f = klasor.newFile("b.db").also { it.delete() }
        val y = java.io.File(klasor.root, "yedek/b-yedek.db")
        Veritabani.ac(f).use { vt ->
            vt.betik("CREATE TABLE t(a)")
            vt.calistir("INSERT INTO t VALUES('x')")
            vt.yedekle(y)
            try {
                vt.yedekle(y)
                fail()
            } catch (e: IllegalArgumentException) {
                // beklenen
            }
        }
        assertFalse(java.io.File(y.parentFile, y.name + ".yaziliyor").exists())
        Veritabani.ac(y).use { assertEquals("x", it.tek("SELECT a FROM t") { s -> s.metin(0) }) }
    }

    @Test fun kapaliVeritabaniHataVerir() {
        val vt = Veritabani.bellekte()
        vt.close()
        vt.close() // ikinci kapatma sorunsuz
        try {
            vt.calistir("SELECT 1")
            fail()
        } catch (e: IllegalStateException) {
            // beklenen
        }
    }

    @Test fun hazirIfadeTekrarKullanilir() {
        Veritabani.bellekte().use { vt ->
            vt.betik("CREATE TABLE t(a)")
            vt.islem {
                vt.hazirla("INSERT INTO t VALUES(?)").use { ifade -> repeat(1000) { ifade.calistir(it) } }
            }
            assertEquals(499500L, vt.tek("SELECT sum(a) FROM t") { it.long(0) })
        }
    }

    @Test fun betikteBmpDisiKarakterVeHataIletisiBozulmaz() {
        Veritabani.bellekte().use { vt ->
            vt.betik("CREATE TABLE t(a); INSERT INTO t VALUES('a🌙b'); INSERT INTO t VALUES('ş');")
            assertEquals(listOf("a🌙b", "ş"), vt.sorgu("SELECT a FROM t ORDER BY rowid") { it.metin(0) })
            assertEquals(listOf("61F09F8C9962"), vt.sorgu("SELECT hex(a) FROM t WHERE rowid=1") { it.metin(0) })
            try {
                vt.betik("SELECT * FROM yok_🌙")
                fail()
            } catch (e: SqliteHatasi) {
                assertTrue(e.message!!.contains("yok_🌙"))
            }
        }
    }

    @Test fun turkceKlasorAdindaDosyaAcilir() {
        val f = java.io.File(klasor.root, "çalışma ğüşiö/kütüphane.db")
        Veritabani.ac(f).use { it.betik("CREATE TABLE t(a)") }
        assertTrue(f.isFile)
    }

    @Test fun acikIfadeVarkenKapatmaBaglantiyiKapatir() {
        val vt = Veritabani.bellekte()
        val ifade = vt.hazirla("SELECT 1")
        vt.close()
        try {
            ifade.tek { it.int(0) }
            fail()
        } catch (e: IllegalStateException) {
            // beklenen: veritabanı kapalı
        }
        ifade.close()
    }

    @Test fun satirBlokDisindaKullanilamaz() {
        Veritabani.bellekte().use { vt ->
            val disari = vt.tek("SELECT 1") { it }!!
            try {
                disari.int(0)
                fail()
            } catch (e: IllegalStateException) {
                // beklenen
            }
        }
    }
}
