package tr.mehaz.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LicensesTest {
    /** Her lisans dosyası APK varlıklarında gerçekten var (app veya designsystem). */
    @Test
    fun everyLicenseTextExists() {
        val roots = listOf("src/main/assets", "../core/designsystem/src/main/assets")
        Licenses.entries.forEach { entry ->
            assertTrue(
                "Lisans metni yok: ${entry.asset}",
                roots.any { File(it, entry.asset).isFile },
            )
        }
    }
}
