package tr.mehaz.app.model.merkez

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class ModelKaydiTest {
    private val kok: File = Files.createTempDirectory("modeller").toFile()
    private val kayit = ModelKaydi(kok)

    @After
    fun temizle() {
        kok.deleteRecursively()
    }

    private fun ekle(ad: String, icerik: ByteArray = ad.toByteArray(), rol: String = "llm"): ModelKaydi.Kayitli {
        val g = kayit.geciciKlasor()
        val (n, sha) = ModelKaydi.kopyala(ByteArrayInputStream(icerik), File(g, "$ad.gguf"))
        val m = IceAktarmaDenetimi.manifest("$ad.gguf", n, sha, GgufOkuyucu.oku(ByteArrayInputStream(GgufYazici.gemmaBenzeri().bayt())))
            .let { if (rol == it.role) it else it.copy(role = rol) }
        return kayit.kaydet(g, m)
    }

    @Test
    fun kopyaOzetiDogru() {
        val veri = ByteArray(3 * 1024 * 1024 + 17) { (it * 31).toByte() }
        val hedef = File(kok, "x")
        val ilerleme = mutableListOf<Long>()
        val (n, sha) = ModelKaydi.kopyala(ByteArrayInputStream(veri), hedef, { ilerleme += it })
        assertEquals(veri.size.toLong(), n)
        assertEquals(ModelKaydi.hex(MessageDigest.getInstance("SHA-256").digest(veri)), sha)
        assertEquals(sha, ModelKaydi.ozet(hedef))
        assertEquals(veri.size.toLong(), ilerleme.last())
    }

    @Test(expected = IptalHatasi::class)
    fun kopyaIptalEdilir() {
        ModelKaydi.kopyala(ByteArrayInputStream(ByteArray(10)), File(kok, "y"), devam = { false })
    }

    @Test
    fun kayitAtomikVeListelenir() {
        val k = ekle("bir")
        assertTrue(k.dosya.isFile)
        assertTrue(File(k.klasor, ModelKaydi.MANIFEST).isFile)
        assertEquals(listOf(k.manifest.modelId), kayit.listele().modeller.map { it.manifest.modelId })
        assertEquals(k.manifest.modelId, kayit.ayniOzet(k.manifest.anaDosya.sha256)?.manifest?.modelId)
        // Geçici klasör kalmadı.
        assertFalse(kok.listFiles()!!.any { it.name.startsWith(ModelKaydi.GELEN) })
    }

    @Test
    fun yarimKayitGorunmezVeTemizlenir() {
        val g = kayit.geciciKlasor()
        File(g, "yarim.gguf").writeText("yarım")
        File(kok, ModelKaydi.DENEME).mkdirs()
        File(kok, ModelKaydi.DENEME + "/eski.gguf").writeText("deneme")
        val bozuk = File(kok, "bozuk-model").apply { mkdirs() }
        File(bozuk, ModelKaydi.MANIFEST).writeText("{bozuk")
        val l = kayit.listele()
        assertTrue(l.modeller.isEmpty())
        assertEquals(listOf("bozuk-model"), l.bozuk.map { it.name })
        kayit.artiklariTemizle()
        assertFalse(g.exists())
        assertTrue(File(kok, ModelKaydi.DENEME + "/eski.gguf").exists())
    }

    @Test
    fun dosyasiEksikModelBozukSayilir() {
        val k = ekle("eksik")
        k.dosya.delete()
        assertTrue(kayit.listele().modeller.isEmpty())
        assertEquals(1, kayit.listele().bozuk.size)
    }

    /** 1.24.0 (K66): Mana modeli kaldırılınca yuva boşalır, Mim'in modeli değişmez, model silinmez; rol boşaltılamaz. */
    @Test
    fun manaYuvasiBosaltilir() {
        val a = ekle("a").manifest.modelId
        val b = ekle("b").manifest.modelId
        kayit.etkinlestir("llm", a)
        kayit.etkinlestir(ModelKaydi.YUVA_TERCUME, b)
        kayit.yuvayiBosalt(ModelKaydi.YUVA_TERCUME)
        assertEquals(ModelKaydi.RolDurumu(null, b), kayit.rol(ModelKaydi.YUVA_TERCUME))
        assertEquals(ModelKaydi.RolDurumu(a, null), kayit.rol("llm"))
        assertTrue(kayit.bul(b) != null)
        try {
            kayit.yuvayiBosalt("llm")
            fail("rol boşaltılmamalı")
        } catch (e: IllegalArgumentException) {
            assertEquals(ModelKaydi.RolDurumu(a, null), kayit.rol("llm"))
        }
    }

    @Test
    fun aynYuvasiMimdenBagimsiz() {
        val a = ekle("a").manifest.modelId
        val b = ekle("b").manifest.modelId
        kayit.etkinlestir("llm", a)
        kayit.etkinlestir(ModelKaydi.YUVA_TERCUME, b)
        assertEquals(ModelKaydi.RolDurumu(a, null), kayit.rol("llm"))
        assertEquals(ModelKaydi.RolDurumu(b, null), kayit.rol(ModelKaydi.YUVA_TERCUME))
        // Yeniden okununca da (dosyadan) iki yuva ayrı kalır.
        assertEquals(ModelKaydi.RolDurumu(b, null), ModelKaydi(kayit.kok).rol(ModelKaydi.YUVA_TERCUME))
        // Tercüme modeli silinince yalnız tercüme yuvası boşalır.
        kayit.sil(b)
        assertEquals(ModelKaydi.RolDurumu(null, null), kayit.rol(ModelKaydi.YUVA_TERCUME))
        assertEquals(ModelKaydi.RolDurumu(a, null), kayit.rol("llm"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun tercumeYuvasinaAnlamModeliGirmez() {
        val e = ekle("e", rol = "embedding").manifest.modelId
        kayit.etkinlestir(ModelKaydi.YUVA_TERCUME, e)
    }

    @Test
    fun etkinOncekiVeGeriDonus() {
        val a = ekle("a").manifest.modelId
        val b = ekle("b").manifest.modelId
        assertEquals(ModelKaydi.RolDurumu(null, null), kayit.rol("llm"))
        kayit.etkinlestir("llm", a)
        assertEquals(ModelKaydi.RolDurumu(a, null), kayit.rol("llm"))
        kayit.etkinlestir("llm", b)
        assertEquals(ModelKaydi.RolDurumu(b, a), kayit.rol("llm"))
        assertTrue(kayit.geriDon("llm"))
        assertEquals(ModelKaydi.RolDurumu(a, b), kayit.rol("llm"))
        // Aynı model yeniden etkinleştirilince bir şey değişmez.
        kayit.etkinlestir("llm", a)
        assertEquals(ModelKaydi.RolDurumu(a, b), kayit.rol("llm"))
    }

    @Test
    fun etkinSilininceOncekiEtkinOlur() {
        val a = ekle("a").manifest.modelId
        val b = ekle("b").manifest.modelId
        kayit.etkinlestir("llm", a)
        kayit.etkinlestir("llm", b)
        kayit.sil(b)
        assertEquals(ModelKaydi.RolDurumu(a, null), kayit.rol("llm"))
        assertNull(kayit.bul(b))
        assertFalse(File(kok, b).exists())
        assertFalse(kok.listFiles()!!.any { it.name.startsWith(ModelKaydi.SILINECEK) })
        kayit.sil(a)
        assertEquals(ModelKaydi.RolDurumu(null, null), kayit.rol("llm"))
        assertFalse(kayit.geriDon("llm"))
    }

    @Test
    fun oncekiSilinirseGeriDonusYok() {
        val a = ekle("a").manifest.modelId
        val b = ekle("b").manifest.modelId
        kayit.etkinlestir("llm", a)
        kayit.etkinlestir("llm", b)
        kayit.sil(a)
        assertEquals(ModelKaydi.RolDurumu(b, null), kayit.rol("llm"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun denemeKlasoruSilinemez() = kayit.sil(ModelKaydi.DENEME)

    @Test
    fun bozukEtkinDosyasiBosSayilir() {
        kok.mkdirs()
        File(kok, ModelKaydi.ETKIN).writeText("{\"roller\":{\"llm\":{\"etkin\":\"../disari\"}}}")
        assertEquals(ModelKaydi.RolDurumu(null, null), kayit.rol("llm"))
        File(kok, ModelKaydi.ETKIN).writeText("bozuk")
        assertTrue(kayit.etkinler().isEmpty())
    }

    @Test
    fun yarimTasinanDosyaDenemeyeGeriKonur() {
        val g = kayit.geciciKlasor()
        ModelKaydi.atomikYaz(File(g, ModelKaydi.TASINAN), "asil.gguf")
        File(g, "asil.gguf").writeText("5 GB yerine")
        kayit.artiklariTemizle()
        assertFalse(g.exists())
        assertEquals("5 GB yerine", File(kok, ModelKaydi.DENEME + "/asil.gguf").readText())
    }

    @Test
    fun geriKonamayanTasinanDosyaSilinmez() {
        File(kok, ModelKaydi.DENEME).mkdirs()
        File(kok, ModelKaydi.DENEME + "/asil.gguf").writeText("başka")
        val g = kayit.geciciKlasor()
        ModelKaydi.atomikYaz(File(g, ModelKaydi.TASINAN), "asil.gguf")
        File(g, "asil.gguf").writeText("taşınan")
        kayit.artiklariTemizle()
        assertEquals("taşınan", File(g, "asil.gguf").readText())
    }

    @Test
    fun kayittanSonraIsaretKalmaz() {
        val g = kayit.geciciKlasor()
        ModelKaydi.atomikYaz(File(g, ModelKaydi.TASINAN), "a.gguf")
        val (n, sha) = ModelKaydi.kopyala(ByteArrayInputStream("abc".toByteArray()), File(g, "a.gguf"))
        val m = IceAktarmaDenetimi.manifest("a.gguf", n, sha, GgufOkuyucu.oku(ByteArrayInputStream(GgufYazici.gemmaBenzeri().bayt())))
        val k = kayit.kaydet(g, m)
        assertFalse(File(k.klasor, ModelKaydi.TASINAN).exists())
        kayit.artiklariTemizle()
        assertTrue(k.dosya.isFile)
    }

    @Test
    fun yuklemeSirasindaKapanmaHatirlanir() {
        val a = ekle("a").manifest.modelId
        assertNull(kayit.oncekiKapanmayiIsle())
        kayit.yuklemeIsaretiYaz(a, 4096)
        // Uygulama kapandı; yeni açılışta:
        assertEquals(a to 4096, kayit.oncekiKapanmayiIsle())
        assertEquals(4096, kayit.kapandiBaglam(a))
        kayit.yuklemeIsaretiYaz(a, 2048)
        kayit.oncekiKapanmayiIsle()
        assertEquals(2048, kayit.kapandiBaglam(a))
        // Normal bitişte işaret silinir; kayıt değişmez.
        kayit.yuklemeIsaretiYaz(a, 1024)
        kayit.yuklemeIsaretiniSil()
        assertNull(kayit.oncekiKapanmayiIsle())
        assertEquals(2048, kayit.kapandiBaglam(a))
        assertEquals(1, kayit.listele().modeller.size)
        kayit.kapanmaKaydiniSil(a)
        assertNull(kayit.kapandiBaglam(a))
    }
}
