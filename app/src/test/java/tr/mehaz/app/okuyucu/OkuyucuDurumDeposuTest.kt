package tr.mehaz.app.okuyucu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OkuyucuDurumDeposuTest {
    @get:Rule val tmp = TemporaryFolder()

    private val gecerli = """{"prefs":{"theme":"sepia"},"pos":{"ornektr":2},"last":"ornektr","marks":[],"hls":[]}"""

    @Test
    fun writeThenReadReturnsSameState() {
        val depo = OkuyucuDurumDeposu(tmp.root)
        assertNull(depo.oku())
        assertTrue(depo.yaz(gecerli))
        assertEquals(gecerli, OkuyucuDurumDeposu(tmp.root).oku())
        assertFalse(File(tmp.root, "durum.json.yeni").exists())
    }

    @Test
    fun unreadableFileIsBackedUpNotOverwritten() {
        val bozuk = """{"prefs":{},"bilinmeyenAlan":[1,2,3]}"""
        File(tmp.root, "durum.json").writeText(bozuk)
        val depo = OkuyucuDurumDeposu(tmp.root, saat = { 1234L })
        assertNull(depo.oku())
        // Asıl içerik yedekte duruyor; yeni kayıt onu silmiyor.
        assertTrue(depo.yaz(gecerli))
        assertEquals(bozuk, File(tmp.root, "durum.json.bozuk-1234").readText())
        assertEquals(gecerli, depo.oku())
    }

    @Test
    fun leftoverTempFileDoesNotReplaceState() {
        val depo = OkuyucuDurumDeposu(tmp.root)
        assertTrue(depo.yaz(gecerli))
        File(tmp.root, "durum.json.yeni").writeText("{yarım")
        assertEquals(gecerli, depo.oku())
        assertFalse(File(tmp.root, "durum.json.yeni").exists())
    }
}
