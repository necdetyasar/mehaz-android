package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KirikManaTest {
    private val asil = "مَنْ كَتَبَ إِلَى جَارٍ رُقْعَةً مِنْ رُقَعِ السَّفَرِ، كَتَبَ الْجَارُ إِلَيْهِ"

    private fun butun(l: List<KirikMana.Satir>) = l.joinToString(" ") { it.arapca }

    @Test
    fun arapcaKitaptanGelirHarfYanlisiDuzelir() {
        // Modellerde görülen harf yer değiştirmesi: رقعة yerine رعقة.
        val r = KirikMana.hizala(asil, "من كتب إلى جار | Kim bir komşuya yazarsa\nرعقة من رقع السفر | yolculuk mektuplarından birini\nكتب الجار إليه | komşu da ona yazar")!!
        assertEquals(asil, butun(r))
        assertEquals(listOf("Kim bir komşuya yazarsa", "yolculuk mektuplarından birini", "komşu da ona yazar"), r.map { it.mana })
        assertEquals("رُقْعَةً مِنْ رُقَعِ السَّفَرِ،", r[1].arapca)
    }

    @Test
    fun atlananKelimeManasizGorunur() {
        val r = KirikMana.hizala(asil, "من كتب إلى جار | Kim bir komşuya yazarsa\nمن رقع السفر | yolculuk mektuplarından\nكتب الجار إليه | komşu da ona yazar")!!
        assertEquals(asil, butun(r))
        assertEquals("رُقْعَةً", r.single { it.mana == null }.arapca)
    }

    @Test
    fun modelinEkledigiAtilirIlgisizCiktiReddedilir() {
        val r = KirikMana.hizala(asil, "| من كتب إلى جار | Kim bir komşuya yazarsa |\nوالحمد لله رب العالمين | hamd\nرقعة من رقع السفر | mektuplarından\nكتب الجار إليه | komşu da yazar")!!
        assertEquals(asil, butun(r))
        assertTrue(r.none { it.mana == "hamd" })
        assertNull(KirikMana.hizala(asil, "Kim bir komşuya yazarsa"))
        assertNull(KirikMana.hizala(asil, "الحمد لله | Hamd Allah'adır"))
        assertNull(KirikMana.hizala("", "الحمد | hamd"))
    }

    @Test
    fun ayriYazilanVavSorunOlmaz() {
        val r = KirikMana.hizala("وسؤر الهرة مكروه (١)", "و سؤر الهرة | kedinin artığı\nمكروه | mekruhtur")!!
        assertEquals(listOf("وسؤر الهرة", "مكروه (١)"), r.map { it.arapca })
    }

    @Test
    fun uzunSecimCumleSonundanBolunur() {
        val k = List(70) { if (it == 24 || it == 50) "كلمة." else "كلمة" }
        val r = KirikMana.parcala(k.joinToString(" "))
        assertEquals(k.joinToString(" "), r.joinToString(" "))
        assertTrue(r.all { it.split(" ").size <= KirikMana.PARCA_KELIME })
        assertEquals(25, r[0].split(" ").size)
    }

    @Test
    fun kaybolanOlumsuzlukUyarilir() {
        assertNotNull(KirikMana.uyari("لَمْ يُفْطِرْ", "orucu bozulur"))
        assertNotNull(KirikMana.uyari("ولا يجوز", "caiz olur"))
        for (m in listOf("caiz olmaz", "caiz değildir", "bozulmadı", "yapmayan", "abdestsiz")) assertNull(m, KirikMana.uyari("ولا يجوز", m))
        assertNull(KirikMana.uyari("الصلاة", "namaz"))
    }

    @Test
    fun istisnaliHukumTaninir() {
        assertTrue(KirikMana.istisnaVar("ولا يَجُوزُ المسحُ إلَّا أنْ يَكُونَا مُنَعَّلَيْنِ"))
        assertTrue(!KirikMana.istisnaVar("ولا يجوز المسح"))
        assertTrue(!KirikMana.istisnaVar("الماء طاهر"))
    }

    @Test
    fun topluManaTurkceOlmali() {
        assertEquals("Su temizdir.", MimIstemleri.manayiDenetle("Toplu mana: Su\ntemizdir."))
        assertNull(MimIstemleri.manayiDenetle("الماء طاهر"))
        assertNull(MimIstemleri.manayiDenetle("  \n"))
        assertTrue(MimIstemleri.kirikMana("مَاءٌ", "su").last().second.contains("ماء"))
    }
}
