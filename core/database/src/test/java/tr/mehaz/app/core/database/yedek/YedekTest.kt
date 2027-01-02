package tr.mehaz.app.core.database.yedek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.core.database.kitap.IptalEdildi
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class YedekTest {
    @get:Rule val klasor = TemporaryFolder()

    private val ayarlar = """{"gorunum":{"tema":"sepya","cam":false},"arama_gecmisi":{"acik":true,"liste":["namaz","الصلاة"]}}"""

    /** Uydurma kütüphane: 2 kitap, 300 sayfa, konum, yer imi, not, pasaj. Bağlantı açık bırakılır (uygulamadaki gibi). */
    private fun kutuphane(): Pair<File, Veritabani> {
        val dosya = File(klasor.root, "vt/library.db")
        val v = KutuphaneSemasi.ac(dosya, File(klasor.root, "gecis-yedek"))
        v.calistir("INSERT INTO book(id,title,author,lang,source_sha256,added_at,category) VALUES('k1','Birinci Kitap','Müellif','tr','00',1,'cat-04'),('k2','ikinci','M2','ar','01',2,NULL)")
        v.islem {
            for (i in 1..150) {
                v.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES('k1',?,?,?)", i - 1, i, """[["p","Sayfa $i: ${"deneme metni ".repeat(40)}"]]""")
                v.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES('k2',?,?,?)", i - 1, i, """[["p","صفحة $i ${"نص تجريبي ".repeat(40)}"]]""")
            }
        }
        v.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('k1',0,1,'Giriş',1)")
        v.calistir("INSERT INTO position(book_id,page_no,updated_at) VALUES('k1',42,5)")
        v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b1','k1',3,5)")
        v.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h1','k1',2,0,0,5,2,'Sayfa','önemli',1,5),('h2','k2',1,0,0,4,1,'صفحة','',1,6)")
        v.calistir("INSERT INTO pref(key,value) VALUES('fsTr','22')")
        Defter(v).pasajKaydet("k1", 7, "… deneme metni …", listOf(2..7), listOf("deneme"), 9)
        return dosya to v
    }

    private fun al(kapsam: YedekKapsami, dosya: File, hedef: File = File(klasor.root, "cikti/yedek-${kapsam.ad}.zip"), ekler: List<Yedek.Ek> = emptyList()): Pair<YedekManifesti, File> {
        hedef.parentFile.mkdirs()
        val m = hedef.outputStream().use { Yedek.yaz(dosya, kapsam, ayarlar, "0.13.0", File(klasor.root, "calisma"), it, ekler, zaman = 1796947200000L) }
        hedef.inputStream().use { Yedek.denetle(it, m) }
        return m to hedef
    }

    private fun ac(zip: File, hedef: File, bosYer: Long = Long.MAX_VALUE) = zip.inputStream().use { Yedek.ac(it, hedef, bosYer = { bosYer }) }
    private fun dogrula(zip: File, hedef: File) = ac(zip, hedef).manifest

    /** 4.2.1'e kadarki biçim: manifest başta, sürüm 1. */
    private fun eskiBicim(zip: File): File {
        val hedef = File(klasor.root, "eski-${zip.name}")
        ZipFile(zip).use { z ->
            ZipOutputStream(hedef.outputStream()).use { o ->
                for (ad in listOf(Yedek.MANIFEST, Yedek.VT_YOLU, Yedek.AYAR_YOLU)) {
                    val b = z.getInputStream(z.getEntry(ad)).readBytes()
                    o.putNextEntry(ZipEntry(ad))
                    o.write(if (ad == Yedek.MANIFEST) String(b).replace("\"surum\":2", "\"surum\":1").toByteArray() else b)
                    o.closeEntry()
                }
            }
        }
        return hedef
    }

    private fun vtCikar(zip: File): File {
        val hedef = File(klasor.root, "cikar-${zip.name}.db")
        ZipFile(zip).use { z -> z.getInputStream(z.getEntry(Yedek.VT_YOLU)).use { g -> hedef.outputStream().use { g.copyTo(it) } } }
        return hedef
    }

    private fun hataBekle(beklenen: String, blok: () -> Unit) {
        try {
            blok()
            fail("hata bekleniyordu: $beklenen")
        } catch (e: YedekHatasi) {
            assertTrue("'${e.message}' içinde '$beklenen' yok", beklenen in (e.message ?: ""))
        }
    }

    @Test fun tamYedekAlinirDogrulanirIcerikAynen() {
        val (dosya, v) = kutuphane()
        v.use {
            val (m, zip) = al(YedekKapsami.TAM, dosya)
            assertTrue(zip.exists())
            assertEquals(YedekSayilari(kitap = 2, sayfa = 300, konum = 1, yerImi = 1, vurgu = 2, not = 1, pasaj = 1), m.sayilar)
            assertEquals(KutuphaneSemasi.GECISLER.size, m.sema)
            assertEquals(YedekKapsami.TAM, m.kapsam)
            assertEquals("0.13.0", m.uygulama)
            assertEquals(m, dogrula(zip, File(klasor.root, "d")))
            ZipFile(zip).use { z -> assertEquals(setOf("manifest.json", "veri/library.db", "veri/ayarlar.json"), z.entries().toList().map { it.name }.toSet()) }
            Veritabani.ac(vtCikar(zip), salt = true).use { y ->
                assertEquals(300, y.tek("SELECT count(*) FROM page") { it.int(0) })
                assertEquals("önemli", y.tek("SELECT note FROM highlight WHERE id='h1'") { it.metin(0) })
                assertEquals("ikinci", y.tek("SELECT title FROM book WHERE id='k2'") { it.metin(0) })
                assertEquals(42, y.tek("SELECT page_no FROM position") { it.int(0) })
                assertEquals("22", y.tek("SELECT value FROM pref WHERE key='fsTr'") { it.metin(0) })
            }
            // Geçici dosya kalmaz.
            assertFalse(File(klasor.root, "calisma").exists())
            assertEquals(listOf(zip.name), zip.parentFile.list()!!.toList())
        }
    }

    @Test fun kisiselYedekSayfasizVeKucuk() {
        val (dosya, v) = kutuphane()
        v.use {
            val (tam, tamZip) = al(YedekKapsami.TAM, dosya)
            val (m, zip) = al(YedekKapsami.KISISEL, dosya)
            assertEquals(tam.sayilar, m.sayilar) // sayılar kütüphanenin; deneme gösterimi için
            assertEquals(YedekKapsami.KISISEL, m.kapsam)
            // Şemadaki boş tablolar (v6 anlam dizini dahil) sabit birkaç KB ekler; kişisel yedek yine çok küçük.
            assertTrue("kişisel ${zip.length()} < tam ${tamZip.length()}", zip.length() * 2 < tamZip.length())
            Veritabani.ac(vtCikar(zip), salt = true).use { y ->
                assertEquals(0, y.tek("SELECT count(*) FROM page") { it.int(0) })
                assertEquals(0, y.tek("SELECT count(*) FROM toc") { it.int(0) })
                assertEquals(2, y.tek("SELECT count(*) FROM book") { it.int(0) })
                assertEquals(2, y.tek("SELECT count(*) FROM highlight") { it.int(0) })
                assertEquals(1, y.tek("SELECT count(*) FROM saved_passage") { it.int(0) })
                assertEquals(1, y.tek("SELECT count(*) FROM position") { it.int(0) })
            }
            assertEquals(m, dogrula(zip, File(klasor.root, "d")))
            // Kaynak veritabanına dokunulmadı.
            assertEquals(300, v.tek("SELECT count(*) FROM page") { it.int(0) })
        }
    }

    /** Hazırlık (v21) yalnız tam yedeğe girer (haftalık yedek küçük kalsın, 4.3.0); ondan kurulan dizin hiçbirine girmez. */
    @Test fun hazirlikYalnizTamYedegeGirer() {
        val (dosya, v) = kutuphane()
        v.use {
            val h = tr.mehaz.app.core.database.arama.Hazirlik(v)
            h.yaz(h.bekleyen(h.kitaplar().first(), 0, 1).single(), listOf("Mest nedir?"))
            while (v.tek("SELECT count(*) FROM ask_one") { it.int(0) } == 0) tr.mehaz.app.core.database.arama.AramaDizini(v).calis()
            for (k in YedekKapsami.entries) {
                val (_, zip) = al(k, dosya)
                Veritabani.ac(vtCikar(zip), salt = true).use { y ->
                    assertEquals(if (k == YedekKapsami.TAM) "Mest nedir?" else null, y.tek("SELECT body FROM page_ask") { it.metin(0) })
                    assertEquals(0, y.tek("SELECT count(*) FROM ask_one") { it.int(0) })
                }
                zip.delete()
            }
        }
    }

    /** 4.3.0 (K106): orijinal dosyalar tam yedekle gider ve telefonda olmayanlar geri gelir. */
    @Test fun orijinalDosyalarTamYedekteGiderGelir() {
        val (dosya, v) = kutuphane()
        v.use {
            val ic = (1..3).map { ByteArray(200_000) { b -> (b * it).toByte() } }
            val (x, y) = "a".repeat(64) to "b".repeat(64)
            val yollar = listOf("ozgun/$x.pdf", "ozgun/$x.json", "ozgun/$y.foto/0001")
            val ekler = yollar.mapIndexed { i, yol -> Yedek.Ek(yol, File(klasor.root, "ek$i").apply { writeBytes(ic[i]) }) }
            val (m, zip) = al(YedekKapsami.TAM, dosya, ekler = ekler)
            assertEquals(listOf(Yedek.VT_YOLU, Yedek.AYAR_YOLU) + yollar, m.dosyalar.map { it.yol })
            assertEquals(m, dogrula(zip, File(klasor.root, "d")))
            val yer = File(klasor.root, "ozgun")
            // İlki telefonda zaten var: dokunulmaz.
            fun getir(f: File) = zipAkisi(f) { Yedek.ekleriAl(it, m) { d -> if (d.yol.endsWith(".pdf")) null else File(yer, Yedek.ozgunAdi(d.yol)!!) } }
            assertEquals(2, getir(zip))
            assertEquals(listOf("$x.json", "$y.foto/0001"), yer.walkTopDown().filter { it.isFile }.map { it.relativeTo(yer).path }.sorted().toList())
            assertTrue(ic[2].contentEquals(File(yer, "$y.foto/0001").readBytes()))
            // Bir orijinali bozuk yedek hiç açılmaz, çıkarma da yarım dosya bırakmaz.
            val bozuk = File(klasor.root, "bozuk-ek.zip")
            yenidenYaz(zip, bozuk) { ad, b -> if (ad.endsWith("0001")) b.copyOf().also { it[5] = 9 } else b }
            hataBekle("özet tutmuyor") { dogrula(bozuk, File(klasor.root, "d")) }
            yer.deleteRecursively()
            hataBekle("özet tutmuyor") { getir(bozuk) }
            assertEquals(listOf("$x.json"), yer.walkTopDown().filter { it.isFile }.map { it.name }.toList())
            // Kişisel yedeğe orijinal dosya konmaz; yol dışarı çıkamaz.
            for (yol in listOf("ozgun/../x.pdf", "ozgun/$x.tmp", "ozgun/$x.foto/../../a", "veri/$x.pdf")) assertEquals(null, Yedek.ozgunAdi(yol))
            val sahte = m.copy(kapsam = YedekKapsami.KISISEL).json()
            hataBekle("izinsiz") { Yedek.manifestOku(sahte) }
        }
    }

    private fun <T> zipAkisi(f: File, is_: (java.io.InputStream) -> T): T = f.inputStream().use(is_)

    /** 4.2.1'in yedeği (manifest başta, sürüm 1) açılır. */
    @Test fun eskiBicimdekiYedekAcilir() {
        val (dosya, v) = kutuphane()
        v.use {
            for (k in YedekKapsami.entries) {
                val (m, zip) = al(k, dosya)
                assertEquals(m.copy(surum = 1), dogrula(eskiBicim(zip), File(klasor.root, "d-$k")))
            }
        }
    }

    /** Aynı manifestle, bir dosyası değiştirilmiş ZIP yeniden yazar. */
    private fun yenidenYaz(zip: File, hedef: File, ekle: Map<String, ByteArray> = emptyMap(), degistir: (String, ByteArray) -> ByteArray = { _, b -> b }) {
        ZipFile(zip).use { z ->
            ZipOutputStream(hedef.outputStream()).use { o ->
                for (e in z.entries()) {
                    o.putNextEntry(ZipEntry(e.name))
                    o.write(degistir(e.name, z.getInputStream(e).readBytes()))
                    o.closeEntry()
                }
                ekle.forEach { (ad, b) ->
                    o.putNextEntry(ZipEntry(ad))
                    o.write(b)
                    o.closeEntry()
                }
            }
        }
    }

    @Test fun bozukYedekReddedilir() {
        val (dosya, v) = kutuphane()
        v.use {
            val (_, zip) = al(YedekKapsami.KISISEL, dosya)
            val d = File(klasor.root, "d")
            // Veritabanında bir bayt değişti: özet tutmaz.
            val bozuk = File(klasor.root, "bozuk.zip")
            yenidenYaz(zip, bozuk) { ad, b -> if (ad == Yedek.VT_YOLU) b.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() } else b }
            hataBekle("özet tutmuyor") { dogrula(bozuk, d) }
            // Ayarlar değişti.
            val ayarBozuk = File(klasor.root, "ayar.zip")
            yenidenYaz(zip, ayarBozuk) { ad, b -> if (ad == Yedek.AYAR_YOLU) "{}".toByteArray() else b }
            hataBekle("doğrulanamadı") { dogrula(ayarBozuk, d) }
            // Fazladan dosya (ör. ../../ ile dışarı yazma denemesi).
            val fazla = File(klasor.root, "fazla.zip")
            yenidenYaz(zip, fazla, ekle = mapOf("../../disari.txt" to "x".toByteArray()))
            hataBekle("dosya listesi") { dogrula(fazla, d) }
            // Kesilmiş dosya (yarıda kalan kopya).
            val kesik = File(klasor.root, "kesik.zip")
            kesik.writeBytes(zip.readBytes().copyOf((zip.length() / 2).toInt()))
            hataBekle("bozuk ya da yarım") { dogrula(kesik, d) }
            // ZIP olmayan dosya.
            val metin = File(klasor.root, "metin.zip").apply { writeText("merhaba") }
            hataBekle("Me'haz yedeği değil") { dogrula(metin, d) }
            assertFalse(d.exists())
        }
    }

    @Test fun manifestDenetimi() {
        val (dosya, v) = kutuphane()
        val (m, _) = v.use { al(YedekKapsami.KISISEL, dosya) }
        val json = m.json()
        assertEquals(m, Yedek.manifestOku(json))
        hataBekle("daha yeni bir Me'haz") { Yedek.manifestOku(json.replace("\"surum\":2", "\"surum\":3")) }
        hataBekle("daha yeni bir Me'haz") { Yedek.manifestOku(json.replace("\"sema\":${KutuphaneSemasi.GECISLER.size}", "\"sema\":99")) }
        hataBekle("Me'haz yedeği değil") { Yedek.manifestOku(json.replace("mehaz-yedek", "baska")) }
        hataBekle("izinsiz dosya yolu") { Yedek.manifestOku(json.replace("veri/ayarlar.json", "../ayarlar.json")) }
        hataBekle("izinsiz dosya yolu") { Yedek.manifestOku(json.replace("veri/ayarlar.json", "/data/x")) }
        hataBekle("kapsam") { Yedek.manifestOku(json.replace("\"kisisel\"", "\"hepsi\"")) }
        hataBekle("özeti") { Yedek.manifestOku(json.replace(Regex("\"sha256\":\"[0-9a-f]{64}\""), "\"sha256\":\"zz\"")) }
        hataBekle("manifest okunamadı") { Yedek.manifestOku("{bozuk") }
        // Manifest ile içerik sürümü uyuşmazsa (sema yanlış yazılmış) veritabanı denetimi yakalar.
        val (_, zip) = Pair(null, File(klasor.root, "cikti/yedek-kisisel.zip"))
        val yanlis = File(klasor.root, "yanlis.zip")
        yenidenYaz(zip, yanlis) { ad, b -> if (ad == Yedek.MANIFEST) String(b).replace("\"sema\":${KutuphaneSemasi.GECISLER.size}", "\"sema\":${KutuphaneSemasi.GECISLER.size - 1}").toByteArray() else b }
        hataBekle("veritabanı sürümü manifestle uyuşmuyor") { dogrula(yanlis, File(klasor.root, "d")) }
        // Kişisel yedeğin kapsamı "tam" diye değiştirilirse (sayfasız "tam" yedek) içerik denetimi yakalar.
        val sahteTam = File(klasor.root, "sahte-tam.zip")
        yenidenYaz(zip, sahteTam) { ad, b -> if (ad == Yedek.MANIFEST) String(b).replace("\"kisisel\"", "\"tam\"").toByteArray() else b }
        hataBekle("türüyle (tam) uyuşmuyor") { ac(sahteTam, File(klasor.root, "acik")) }
        assertFalse(File(klasor.root, "acik/library.db").exists())
        // Açılacak veritabanı için yer yoksa açmadan önce reddedilir.
        hataBekle("yeterli boş yer yok") { ac(zip, File(klasor.root, "acik"), bosYer = 1000) }
    }

    /** Özetleri doğru ama içine yabancı öğe konmuş yedek (4.2.0, K104). */
    @Test fun gorunumluYedekReddedilir() {
        val (dosya, v) = kutuphane()
        v.use {
            val (_, zip) = al(YedekKapsami.TAM, dosya)
            fun dene(sql: String): File {
                val db = vtCikar(zip)
                Veritabani.ac(db).use { y -> y.calistir(sql) }
                val b = db.readBytes()
                val sha = java.security.MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
                val eski = Yedek.manifestOku(ZipFile(zip).use { z -> String(z.getInputStream(z.getEntry(Yedek.MANIFEST)).readBytes()) }).dosyalar.first { it.yol == Yedek.VT_YOLU }
                val f = File(klasor.root, "yabanci-${sql.hashCode()}.zip")
                yenidenYaz(zip, f) { ad, x -> if (ad == Yedek.VT_YOLU) b else if (ad == Yedek.MANIFEST) String(x).replace(eski.sha256, sha).replace("\"boyut\":${eski.boyut}", "\"boyut\":${b.size}").toByteArray() else x }
                return f
            }
            hataBekle("beklenmeyen") { dogrula(dene("CREATE VIEW gizli AS SELECT 1"), File(klasor.root, "d")) }
            // Zararsız bir ek yapılınca aynı yol geçerli yedek üretir: ret, görünümden kaynaklanır.
            dogrula(dene("UPDATE book SET title='Başka' WHERE id='k1'"), File(klasor.root, "d3"))
        }
    }

    @Test fun tamYedegeSayfaEklenirseReddedilir() {
        val (dosya, v) = kutuphane()
        v.use {
            val (_, zip) = al(YedekKapsami.TAM, dosya)
            ac(zip, File(klasor.root, "acik"))
            // Beyandaki sayfa sayısı içerikle tutmazsa.
            val yanlis = File(klasor.root, "sayfa.zip")
            yenidenYaz(zip, yanlis) { ad, b -> if (ad == Yedek.MANIFEST) String(b).replace(Regex("\"sayfa\":(\\d+)")) { "\"sayfa\":" + (it.groupValues[1].toInt() + 1) }.toByteArray() else b }
            hataBekle("türüyle (tam) uyuşmuyor") { dogrula(yanlis, File(klasor.root, "d2")) }
        }
    }

    @Test fun iptalVeYarimDosya() {
        val (dosya, v) = kutuphane()
        v.use {
            var sayac = 0
            try {
                Yedek.yaz(dosya, YedekKapsami.TAM, ayarlar, "0.13.0", File(klasor.root, "calisma"), java.io.ByteArrayOutputStream(), iptal = { ++sayac > 1 })
                fail("iptal bekleniyordu")
            } catch (e: IptalEdildi) {
                // beklenen
            }
            assertFalse(File(klasor.root, "calisma").exists())
            // Seçilen yerdeki dosya yazılandan farklıysa denetim yakalar.
            val (m, zip) = al(YedekKapsami.KISISEL, dosya)
            hataBekle("doğrulanamadı") { zipAkisi(zip) { Yedek.denetle(it, m.copy(zaman = 1)) } }
        }
    }

    @Test fun eskiSemadakiYedekDogrulanir() {
        // v3 (0.11.x) veritabanından alınmış yedek: pasaj tablosu yok, sayılar 0.
        val dosya = File(klasor.root, "eski/library.db")
        Veritabani.ac(dosya).use { v ->
            tr.mehaz.app.core.database.GecisYoneticisi.uygula(v, KutuphaneSemasi.GECISLER.take(3))
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            val (m, zip) = al(YedekKapsami.KISISEL, dosya)
            assertEquals(3, m.sema)
            assertEquals(0, m.sayilar.pasaj)
            assertEquals(m, dogrula(zip, File(klasor.root, "d")))
        }
    }
}
