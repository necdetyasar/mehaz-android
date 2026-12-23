package tr.mehaz.app.ses

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.mim.SesKurulumu
import java.io.File

/** 3.4.1 (K91): Mim'in sesi; ilk seçili ses Erkek 1, modelde olmayan numara ilk sese döner. */
class SesSecimiTest {
    private val sesli = ((MiniJson.oku(File("src/main/assets/mim/tarifler.json").readText()) as Map<*, *>)["sesli"] as List<*>).map { it as Map<*, *> }
    private val model = SesKurulumu.sesler(sesli.single { it["sesler"] != null })

    @Test
    fun onSesVarIlkiErkek1() {
        assertEquals(10, model.adlar.toSet().size)
        assertEquals("Erkek 1", model.adlar[model.gecerli(null)])
        assertEquals("Kadın 3", model.adlar[model.gecerli(2)])
        assertEquals("Erkek 1", model.adlar[model.gecerli(40)])
    }

    @Test
    fun taninmayanModeldeSecimYok() {
        val m = SesKurulumu.sesler(null as Map<*, *>?)
        assertEquals(emptyList<String>(), m.adlar)
        assertEquals(0, m.gecerli(5))
    }
}
