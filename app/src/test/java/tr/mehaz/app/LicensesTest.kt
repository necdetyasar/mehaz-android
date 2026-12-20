package tr.mehaz.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LicensesTest {
    /**
     * Her lisans dosyası APK varlıklarında gerçekten var (app, designsystem, database ya da pdf). pdfium'un lisans
     * dosyası derlemede ikiliyle gelen metinlerden kurulur (core:pdf preBuild → pdfiumIndir).
     */
    @Test
    fun everyLicenseTextExists() {
        val roots = listOf("src/main/assets", "../core/designsystem/src/main/assets", "../core/database/src/main/assets", "../core/pdf/build/pdfium/assets")
        Licenses.entries.forEach { entry ->
            assertTrue(
                "Lisans metni yok: ${entry.asset}",
                roots.any { File(it, entry.asset).isFile },
            )
        }
    }
}
