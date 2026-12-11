package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import java.io.File

class OkuyucuVerisiTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun vt(): Veritabani = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))

    private fun durum(json: String) = MiniJson.oku(json) as Map<*, *>

    private val tamAyar = """{"theme":"sepia","fsTr":20,"fsAr":32,"lh":1.85,"mx":"l","al":"justify","wt":450,"swipe":false,"swap":true,"cite":false,"wake":true}"""

    @Test fun bosVeritabaniBosDurum() {
        vt().use { v ->
            assertEquals("""{"prefs":{},"marks":[],"hls":[]}""", OkuyucuVerisi(v).oku())
        }
    }

    @Test fun ayarlarKaydedilirVeUygulamaYenidenAcilincaKalir() {
        vt().use { v -> OkuyucuVerisi(v).yaz("""{"prefs":$tamAyar,"marks":[],"hls":[]}""") }
        vt().use { v ->
            val p = durum(OkuyucuVerisi(v).oku())["prefs"] as Map<*, *>
            assertEquals(durum(tamAyar), p)
            assertEquals(11, v.tek("SELECT count(*) FROM pref") { it.int(0) })
        }
    }

    /** OKUYUCU.md tablosu: aralık ve adım dışı değer ile bilinmeyen ayar saklanmaz (okuyucu varsayılanı kullanır). */
    @Test fun gecersizAyarSaklanmaz() {
        vt().use { v ->
            val o = OkuyucuVerisi(v)
            o.yaz("""{"prefs":{"theme":"mor","fsTr":31,"fsAr":19,"lh":1.33,"wt":310,"mx":"xl","al":"center","swipe":"evet","kod":"<script>","cite":true}}""")
            assertEquals(mapOf("cite" to true), o.ayarlar())
            // Sınır değerleri geçerli.
            o.yaz("""{"prefs":{"fsTr":14,"fsAr":48,"lh":2.4,"wt":600}}""")
            assertEquals(mapOf("fsAr" to 48.0, "fsTr" to 14.0, "lh" to 2.4, "wt" to 600.0), o.ayarlar())
        }
    }

    /** K30: "varsayılanlara döndür" yalnız ayarları değiştirir; işaretler kalır. */
    @Test fun ayarDegisimiIsaretlereDokunmaz() {
        vt().use { v ->
            val o = OkuyucuVerisi(v)
            o.yaz("""{"prefs":$tamAyar,"marks":[{"id":1700000000000,"bk":"k","n":5,"ts":1700000000000}],"hls":[]}""")
            o.yaz("""{"prefs":{"theme":"auto"},"marks":[{"id":1700000000000,"bk":"k","n":5,"ts":1700000000000}],"hls":[]}""")
            assertEquals(mapOf("theme" to "auto"), o.ayarlar())
            assertEquals(1, o.yerImleri().size)
        }
    }

    @Test fun yerImiEkleKaldirKimlikSayiOlarakDoner() {
        vt().use { v ->
            val o = OkuyucuVerisi(v)
            o.yaz("""{"marks":[{"id":1700000000001,"bk":"k","n":5,"ts":1700000000001},{"id":1700000000002,"bk":"k","n":560,"ts":1700000000002}]}""")
            val marks = durum(o.oku())["marks"] as List<*>
            assertEquals(listOf(1.700000000001E12, 1.700000000002E12), marks.map { (it as Map<*, *>)["id"] })
            assertEquals(listOf(5.0, 560.0), marks.map { (it as Map<*, *>)["n"] })
            // Biri kaldırıldı.
            o.yaz("""{"marks":[{"id":1700000000002,"bk":"k","n":560,"ts":1700000000002}]}""")
            assertEquals(listOf(560), o.yerImleri().map { it.sayfa })
            // Aynı sayfaya yeni kimlikle yeniden eklendi (önce kaldırıldıysa): çakışma yok.
            o.yaz("""{"marks":[{"id":1700000000003,"bk":"k","n":560,"ts":1700000000003}]}""")
            assertEquals(listOf("1700000000003"), o.yerImleri().map { it.id })
        }
    }

    @Test fun vurguVeNotKaydedilirGuncellenirSilinir() {
        vt().use { v ->
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,text_revision,added_at) VALUES('k','K','tr','00',3,1)")
            val o = OkuyucuVerisi(v)
            val h = """{"id":"h1700000000000","bk":"k","n":12,"b":2,"s":4,"e":19,"c":2,"t":"alıntı \"metni\" ﷺ","note":"","ts":1700000000000}"""
            o.yaz("""{"hls":[$h]}""")
            val ilk = o.vurgular().single()
            assertEquals(OkuyucuVerisi.Vurgu("h1700000000000", "k", 12, 2, 4, 19, 2, "alıntı \"metni\" ﷺ", "", 1700000000000), ilk)
            assertEquals(3, v.tek("SELECT text_revision FROM highlight") { it.int(0) })
            // Not eklendi, renk değişti.
            o.yaz("""{"hls":[${h.replace("\"note\":\"\"", "\"note\":\"Satır 1\\nSatır 2\"").replace("\"c\":2", "\"c\":3")}]}""")
            assertEquals("Satır 1\nSatır 2", o.vurgular().single().not)
            assertEquals(3, o.vurgular().single().renk)
            // Gidiş-dönüş: okuyucuya giden biçim aynı alanları taşır.
            val geri = (durum(o.oku())["hls"] as List<*>).single() as Map<*, *>
            assertEquals("h1700000000000", geri["id"])
            assertEquals(listOf("id", "bk", "n", "b", "s", "e", "c", "t", "note", "ts"), geri.keys.toList())
            o.yaz("""{"hls":[]}""")
            assertTrue(o.vurgular().isEmpty())
        }
    }

    @Test fun gecersizIsaretYazilmaz() {
        vt().use { v ->
            val o = OkuyucuVerisi(v)
            o.yaz(
                """{"marks":[{"id":"../x","bk":"k","n":1},{"id":1,"bk":"k y","n":1},{"id":2,"bk":"k","n":1.5}],
                "hls":[{"id":"a","bk":"k","n":1,"b":0,"s":5,"e":5,"c":1},{"id":"b","bk":"k","n":1,"b":0,"s":0,"e":3,"c":4},
                {"id":"c","bk":"k","n":1,"b":-1,"s":0,"e":3,"c":1},{"id":"d","bk":"k","n":1,"b":0,"s":0,"e":3,"c":1,"note":"${"x".repeat(OkuyucuVerisi.EN_UZUN_NOT + 1)}"}]}""",
            )
            assertTrue(o.yerImleri().isEmpty())
            // Çok uzun not reddedilmez, kesilir.
            assertEquals(listOf("d"), o.vurgular().map { it.id })
            assertEquals(OkuyucuVerisi.EN_UZUN_NOT, o.vurgular().single().not.length)
        }
    }

    /** Geçersiz gelen öğe yazılmaz ama var olan satırı da silinmez (denetçi bulgusu: not kaybı). */
    @Test fun gecersizGelenOgeVarOlaniSilmez() {
        vt().use { v ->
            val o = OkuyucuVerisi(v)
            o.yaz("""{"marks":[{"id":1,"bk":"k","n":1,"ts":1}],"hls":[{"id":"h","bk":"k","n":1,"b":0,"s":0,"e":3,"c":1,"t":"abc","note":"değerli not","ts":1}]}""")
            o.yaz("""{"marks":[{"id":1,"bk":"k","n":"bozuk"}],"hls":[{"id":"h","bk":"k","n":1,"b":0,"s":0,"e":3,"c":9,"t":"abc","note":"x","ts":1}]}""")
            assertEquals(1, o.yerImleri().size)
            assertEquals("değerli not", o.vurgular().single().not)
        }
    }

    @Test fun guncellemedeMetinSurumuVeZamanKorunur() {
        vt().use { v ->
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,text_revision,added_at) VALUES('k','K','tr','00',1,1)")
            val o = OkuyucuVerisi(v, saat = { 999L })
            o.yaz("""{"hls":[{"id":"h","bk":"k","n":1,"b":0,"s":0,"e":3,"c":1,"t":"abc","note":"","ts":5}]}""")
            v.calistir("UPDATE book SET text_revision=2")
            o.yaz("""{"hls":[{"id":"h","bk":"k","n":1,"b":0,"s":0,"e":3,"c":2,"t":"abc","note":"n"}]}""")
            assertEquals(1, v.tek("SELECT text_revision FROM highlight") { it.int(0) })
            assertEquals(5L, o.vurgular().single().zaman)
            assertEquals(2, o.vurgular().single().renk)
        }
    }

    /** Sıfırlama (okuyucu boş durum gönderir): yer imi, vurgu, not, ayar silinir. */
    @Test fun sifirlamaHepsiniSiler() {
        vt().use { v ->
            val o = OkuyucuVerisi(v)
            o.yaz("""{"prefs":$tamAyar,"marks":[{"id":1,"bk":"k","n":1,"ts":1}],"hls":[{"id":"h","bk":"k","n":1,"b":0,"s":0,"e":3,"c":1,"t":"abc","note":"not","ts":1}]}""")
            o.yaz("""{"prefs":{"theme":"auto","fsTr":18,"fsAr":28,"lh":1.75,"mx":"m","al":"start","wt":400,"swipe":true,"swap":false,"cite":true,"wake":false},"marks":[],"hls":[]}""")
            assertTrue(o.yerImleri().isEmpty())
            assertTrue(o.vurgular().isEmpty())
            assertEquals("auto", o.ayarlar()["theme"])
        }
    }

    @Test fun kitapSilinseDeIsaretlerKalir() {
        vt().use { v ->
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            val o = OkuyucuVerisi(v)
            o.yaz("""{"marks":[{"id":1,"bk":"k","n":1,"ts":1}],"hls":[{"id":"h","bk":"k","n":1,"b":0,"s":0,"e":3,"c":1,"t":"abc","note":"","ts":1}]}""")
            v.calistir("DELETE FROM book WHERE id='k'")
            assertEquals(1, o.yerImleri().size)
            assertEquals(1, o.vurgular().size)
        }
    }

    /** Eski durum.json (2.1–2.3) bir kez taşınır; var olanın üzerine yazmaz, tekrar çağrılması zararsızdır. */
    @Test fun eskiDosyadanTasima() {
        val eski = """{"prefs":$tamAyar,"pos":{"k":5},"last":"k","marks":[{"id":1700000000000,"bk":"k","n":5,"ts":1700000000000}],
            "hls":[{"id":"h1","bk":"k","n":5,"b":0,"s":0,"e":3,"c":1,"t":"abc","note":"önemli","ts":1700000000000}]}"""
        vt().use { v ->
            val o = OkuyucuVerisi(v)
            assertEquals(1 to 1, o.dosyadanTasi(eski))
            assertEquals("sepia", o.ayarlar()["theme"])
            assertEquals("önemli", o.vurgular().single().not)
            // Kullanıcı sonra notu değiştirdi; taşıma yeniden çalışsa da üzerine yazmaz.
            o.yaz("""{"hls":[{"id":"h1","bk":"k","n":5,"b":0,"s":0,"e":3,"c":1,"t":"abc","note":"yeni","ts":1700000000000}]}""")
            o.yaz("""{"prefs":{"theme":"night"}}""")
            assertEquals(0 to 0, o.dosyadanTasi(eski))
            assertEquals("yeni", o.vurgular().single().not)
            assertEquals("night", o.ayarlar()["theme"])
            assertNull(o.ayarlar()["fsTr"])
            assertTrue(o.tasindiMi())
        }
    }

    /** Taşımada ayarlar anahtar anahtar: veritabanında olan korunur, eksik olan alınır. */
    @Test fun tasimaAyarlariTekTekTamamlar() {
        vt().use { v ->
            val o = OkuyucuVerisi(v)
            o.yaz("""{"prefs":{"theme":"night"}}""")
            o.dosyadanTasi("""{"prefs":{"theme":"sepia","fsTr":22}}""")
            assertEquals(mapOf("fsTr" to 22.0, "theme" to "night"), o.ayarlar())
        }
    }
}
