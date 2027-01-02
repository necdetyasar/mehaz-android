package tr.mehaz.app.core.database.sistem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.arama.AramaDizini
import tr.mehaz.app.core.database.kitap.IceAktarici
import tr.mehaz.app.core.database.kitap.UydurmaKutuphane
import java.io.File
import java.nio.file.Files

class SistemTest {
    @get:Rule val klasor = TemporaryFolder()

    @Test fun kayitYalnizIzinliOlaylariYazarVeBudanir() {
        var simdi = 1_000_000_000_000L
        val k = SistemKaydi(File(klasor.root, "kayit"), saat = { simdi }, enBuyuk = 4_000)
        k.yaz("YEDEK_ALINDI", mapOf("boyut_mb" to 66))
        k.yaz("UYDURMA_KOD")                                     // tanımsız kod
        k.yaz("YEDEK_ALINDI", mapOf("Kitap Adı" to 1))          // izinsiz sayı adı
        k.yaz("YEREL_COKME", iz = "java.lang.IllegalStateException\n  tr.mehaz.app.X.y(X.kt:3)")
        k.yaz("YEREL_COKME", iz = "notum: \"çok özel\"")         // izinsiz karakter: atılır
        val l = k.oku()
        assertEquals(listOf("YEREL_COKME", "YEDEK_ALINDI"), l.map { it.kod })
        assertEquals(66L, l[1].sayilar["boyut_mb"])
        // Dosyada serbest metin yok.
        val ham = File(klasor.root, "kayit/kayit.jsonl").readText()
        assertFalse(ham.contains("özel") || ham.contains("Kitap Adı") || ham.contains("UYDURMA"))
        // 14 günden eskiler budanır.
        simdi += SistemKaydi.SAKLAMA + 1
        k.yaz("TEMIZLIK_YAPILDI")
        assertEquals(listOf("TEMIZLIK_YAPILDI"), k.oku().map { it.kod })
        // Boyut sınırı: eskiden başlayarak atılır.
        repeat(200) { simdi++; k.yaz("KITAP_EKLENDI", mapOf("kitap" to it.toLong())) }
        assertTrue(File(klasor.root, "kayit/kayit.jsonl").length() <= 4_000)
        val kalan = k.oku()
        assertEquals(199L, kalan.first().sayilar["kitap"])
        assertTrue(kalan.size in 2..199)
        assertTrue(k.metin { it.toString() }.contains("KITAP_EKLENDI · Kitap eklendi · Kitap sayısı: 199"))
    }

    @Test fun cokmeIziMesajTasimaz() {
        val e = RuntimeException("kullanıcının notu: gizli", IllegalArgumentException("Kitap: Fetvalar"))
        val iz = SistemKaydi.cokmeIzi(e)
        assertFalse(iz.contains("gizli") || iz.contains("Fetvalar"))
        assertTrue(iz.startsWith("java.lang.RuntimeException"))
        assertTrue(iz.contains("sebep: java.lang.IllegalArgumentException"))
        assertTrue(iz.contains("tr.mehaz.app.core.database.sistem.SistemTest"))
        assertTrue(SistemKaydi.gecerli(KayitOlayi(1, "YEREL_COKME", iz = iz)))
    }

    @Test fun tanilamaYalnizOlcumdenSorunUretir() {
        val mb: (Long) -> String = { "${it / 1048576} MB" }
        val iyi = Tanilama.Olgular(bosYer = 4L shl 30, vtSaglam = null, dizinSaglam = null, dizinHatasi = false, dizinYerYok = false, sonCokmeler = 0)
        assertTrue(Tanilama.tani(iyi, mb).isEmpty())
        val kotu = iyi.copy(bosYer = 100L shl 20, vtSaglam = false, dizinSaglam = false, sonCokmeler = 2)
        val s = Tanilama.tani(kotu, mb)
        assertEquals(listOf("VT_BUTUNLUK_HATASI", "DIZIN_BOZUK", "DEPOLAMA_AZ", "YEREL_COKME"), s.map { it.kod.kod })
        assertEquals("Boş yer: 100 MB (en az 500 MB önerilir).", s[2].kanit)
        assertEquals(listOf(GuvenliIslem.DIZINI_YENIDEN_KUR), s[1].kod.islemler)
        // Kayıttan son durum: en yeni denetim geçtiyse sorun yok.
        val olaylar = listOf(
            KayitOlayi(10, "VT_BUTUNLUK_HATASI"), KayitOlayi(11, "DIZIN_BOZUK"),
            KayitOlayi(20, "VT_DENETLENDI"), KayitOlayi(5, "YEREL_COKME"), KayitOlayi(100, "YEREL_COKME"),
        )
        assertEquals(Triple(1, true, true), Tanilama.kayittan(olaylar, simdi = 100 + Tanilama.HAFTA - 1))
        assertEquals(Triple(0, null, null), Tanilama.kayittan(emptyList(), 0))
        assertEquals(false, Tanilama.kayittan(listOf(KayitOlayi(1, "DIZIN_BOZUK")), 1).third)
        assertEquals(true, Tanilama.kayittan(listOf(KayitOlayi(1, "DIZIN_BOZUK"), KayitOlayi(2, "DIZIN_YENIDEN_KURULDU")), 2).third)
    }

    @Test fun temizlikKisiselVeriyeVeBaglantiyaDokunmaz() {
        val kok = klasor.newFolder("uygulama")
        val cache = File(kok, "cache").apply { mkdirs() }
        val files = File(kok, "files").apply { mkdirs() }
        val vt = File(kok, "databases/library.db").apply { parentFile.mkdirs(); writeBytes(ByteArray(5000)) }
        val ice = File(cache, "ice-aktarma/kaynak.html").apply { parentFile.mkdirs(); writeBytes(ByteArray(1000)) }
        val yarim = File(files, "yedek/x.zip.yaziliyor").apply { parentFile.mkdirs(); writeBytes(ByteArray(10)) }
        val eskiGecis = File(files, "yedek/library-v2-1.db").apply { writeBytes(ByteArray(300)); setLastModified(1000) }
        val yeniGecis = File(files, "yedek/library-v3-2.db").apply { writeBytes(ByteArray(400)); setLastModified(2000) }
        val tekGeri = File(files, "yedek/geri-yukleme-oncesi-20261211-1.db").apply { writeBytes(ByteArray(50)) }
        val baskasi = File(files, "yedek/notlarim.txt").apply { writeText("kişisel") }
        val tasinmis = File(files, "okuyucu/durum.json.tasindi-5").apply { parentFile.mkdirs(); writeText("{}") }
        val bozuk = File(files, "okuyucu/durum.json.bozuk-5").apply { writeText("{") }
        // Kök dışını gösteren bağlantı: alınmaz, hedefi silinmez.
        val disari = klasor.newFile("disari.txt").apply { writeBytes(ByteArray(77)) }
        Files.createSymbolicLink(File(cache, "ice-aktarma/baglanti").toPath(), disari.toPath())
        Files.createSymbolicLink(File(cache, "yedek-calisma").toPath(), klasor.root.toPath())

        val t = Temizlik(kok)
        val kat = t.tara(
            listOf(File(cache, "ice-aktarma"), File(cache, "yedek-calisma"), File(cache, "yok")),
            File(files, "yedek"), File(files, "okuyucu"),
        )
        assertEquals(listOf("gecici", "kopyalar"), kat.map { it.kimlik })
        assertEquals(setOf(ice, yarim), kat[0].dosyalar.toSet())
        assertEquals(1010L, kat[0].bayt)
        assertTrue(kat[0].varsayilan)
        assertEquals(setOf(eskiGecis, tasinmis), kat[1].dosyalar.toSet())
        assertFalse(kat[1].varsayilan)

        val s = t.temizle(kat)
        assertEquals(Temizlik.Sonuc(silinen = 4, kazanilan = 1010L + 300 + 2, atlanan = 0), s)
        for (f in listOf(vt, yeniGecis, tekGeri, baskasi, bozuk, disari)) assertTrue(f.path, f.exists())
        assertFalse(ice.exists() || yarim.exists() || eskiGecis.exists() || tasinmis.exists())
        // Meşgulken hiçbir şey silinmez.
        val ice2 = File(cache, "ice-aktarma/k2.html").apply { parentFile.mkdirs(); writeBytes(ByteArray(9)) }
        val kat2 = t.tara(listOf(File(cache, "ice-aktarma")), File(files, "yedek"), File(files, "okuyucu"))
        assertEquals(Temizlik.Sonuc(0, 0, 1), t.temizle(kat2.filter { it.kimlik == "gecici" }) { true })
        assertTrue(ice2.exists())
    }

    /** F6 (4.3.0): her türden son üç kopya kalır; tanınmayan dosyaya dokunulmaz. */
    @Test fun guvenlikKopyalariYigilmaz() {
        val kok = klasor.newFolder("kok2")
        val d = File(kok, "files/yedek").apply { mkdirs() }
        fun kopya(ad: String, z: Long) = File(d, ad).apply { writeText("x"); setLastModified(z * 1000) }
        val geri = (1..5L).map { kopya("geri-yukleme-oncesi-$it.db", it) }
        val silme = (1..4L).map { kopya("defterim-silme-$it.json", it) }
        val baskasi = (1..5L).map { kopya("notlarim-$it.txt", it) }
        assertEquals(3, Temizlik(kok).eskiKopyalariSil(d))
        assertEquals((geri.takeLast(3) + silme.takeLast(3) + baskasi).toSet(), d.listFiles()!!.toSet())
    }

    @Test fun depolamaDagilimiGercekSayfalardan() {
        val vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "y"))
        vt.use {
            val bos = Depolama.dagilim(vt)
            // Yeni kurulumda geçişlerin bıraktığı birkaç boş sayfa olabilir (v8 tablo yeniden kurulumu); SQLite onları yeniden kullanır.
            assertTrue(bos.bos in 0L..(256L shl 10))
            val kitaplar = listOf(UydurmaKutuphane.Kitap(id = "bir", baslik = "Birinci", nums = (1..300).toList(), ch = 40))
            val f = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(kitaplar)) }
            IceAktarici(vt).aktar(f, "0".repeat(64))
            AramaDizini(vt).calis()
            vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h','bir',1,0,0,2,1,'ab','',1,1)")
            vt.calistir("PRAGMA wal_checkpoint(TRUNCATE)")
            val d = Depolama.dagilim(vt)
            assertTrue(d.kitaplar > bos.kitaplar)
            assertTrue(d.aramaDizini > bos.aramaDizini)
            assertTrue(d.kisisel > 0)
            assertEquals(vt.dosya!!.length(), d.toplam)
            assertNull(null)
        }
    }

    /** 3.0.3: hatanın adımı ve türü sayı olarak saklanır, okunur yazılır; Android'in bildirdiği kapanma kendi zamanıyla girer. */
    @Test fun kayitAyrintisiOkunur() {
        val k = SistemKaydi(java.io.File(klasor.root, "ayrinti"), { 1_000_000L })
        k.yaz("ICE_AKTARMA_HATASI", mapOf("adim" to HataKodlari.adimNo("ocr"), "tur" to HataKodlari.turNo("PDF")), "java.io.IOException")
        k.yaz("UYGULAMA_DONDU", mapOf("bellek_mb" to 512L), zaman = 900_000L)
        val l = k.oku()
        assertEquals(listOf("Adım" to "OCR", "Dosya türü" to "PDF"), l[0].ayrintilar())
        assertEquals("java.io.IOException", l[0].iz)
        assertEquals(900_000L, l[1].zaman)
        assertEquals("belirlenemedi", KayitOlayi(1, "ICE_AKTARMA_HATASI", mapOf("adim" to 0L)).ayrintilar()[0].second)
        assertEquals(1, Tanilama.kayittan(l, 1_000_000L).first)
    }
}
