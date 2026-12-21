package tr.mehaz.app.kutuphane

import org.junit.Assert.assertEquals
import org.junit.Test

/** 3.0.0 (11.6): yalnız okunamayan parçanın OCR'ı satırdaki tek işaretin yerine yazılır, gerisi korunur. */
class ParcaYerlestirTest {
    @Test fun isaretinYerineYazilir() {
        assertEquals("قال المصنف رحمه الله تعالى", PdfOcr.parcaYerlestir("قال المصنف \uFFFC الله تعالى", " رحمه\n"))
        assertEquals("Mutlak su abdest", PdfOcr.parcaYerlestir("Mutlak \uFFFC abdest", "su"))
        assertEquals("Başta kelime", PdfOcr.parcaYerlestir("\uFFFC kelime", "Başta"))
    }
}
