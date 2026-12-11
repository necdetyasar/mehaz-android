package tr.mehaz.app.okuyucu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OkuyucuDurumDeposuTest {
    @get:Rule val tmp = TemporaryFolder()

    private val gecerli = """{"prefs":{"theme":"sepia"},"pos":{"ornektr":2},"last":"ornektr","marks":[],"hls":[]}"""

    @Test
    fun oldFileIsReadThenKeptAsBackupAfterMove() {
        File(tmp.root, "durum.json").writeText(gecerli)
        val depo = OkuyucuDurumDeposu(tmp.root, saat = { 7L })
        assertEquals(gecerli, depo.oku())
        depo.tasindi()
        assertNull(depo.oku())
        assertEquals(gecerli, File(tmp.root, "durum.json.tasindi-7").readText())
    }

    @Test
    fun noFileNoState() {
        assertNull(OkuyucuDurumDeposu(tmp.root).oku())
    }

    @Test
    fun unreadableFileIsBackedUpNotDeleted() {
        val bozuk = """{"prefs":{},"bilinmeyenAlan":[1,2,3]}"""
        File(tmp.root, "durum.json").writeText(bozuk)
        val depo = OkuyucuDurumDeposu(tmp.root, saat = { 1234L })
        assertNull(depo.oku())
        assertEquals(bozuk, File(tmp.root, "durum.json.bozuk-1234").readText())
        assertFalse(File(tmp.root, "durum.json").exists())
    }

    @Test
    fun leftoverTempFileIsIgnored() {
        File(tmp.root, "durum.json").writeText(gecerli)
        File(tmp.root, "durum.json.yeni").writeText("{yarım")
        assertEquals(gecerli, OkuyucuDurumDeposu(tmp.root).oku())
        assertFalse(File(tmp.root, "durum.json.yeni").exists())
    }
}
