package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.arama.AramaNormu
import java.io.File

class SozlukTest {
    private val ornek = listOf(
        "ibadet\tabdest\tabdest;vudû\tالوضوء;وضوء;توضأ\tŞâfiî",
        "ibadet\tabdest\tabdestin farzları\tفروض الوضوء;فرض الوضوء\t",
        "ibadet\tmesh\tmesh müddeti;mesh süresi\tمدة المسح;مدته\t",
        "ibadet\tmesh\tmesh;meshetmek\tالمسح;مسح\t",
        "ibadet\tmesh\tmest;mestler\tالخف;خفين;الخفين\t",
        "ibadet\ttahâret\tkaplar;kap\tالأواني;إناء\tfasıl ?",
        "ibadet\ttahâret\tsu\tالماء\t",
        "soru\tsüre\tne kadar;müddet\tمدة;المدة\t",
        "bozuk satır",
        "ibadet\t-\t\tالحدث\t",
    ).joinToString("\n")

    private val s = Sozluk.oku(ornek)

    @Test fun bozukVeKisaSatirlarAtlanir() {
        // "su" yalnız kısa kelime: atlanır; bozuk ve Türkçesi boş satır atlanır.
        assertEquals(7, s.boyut)
        assertTrue(s.eslestir("Su ile abdest").none { it.turkce == "su" })
    }

    @Test fun uzunIfadeOnceVeOrtusmeYok() {
        val e = s.eslestir("Abdestin farzları kaçtır?")
        assertEquals(listOf("abdestin farzları"), e.map { it.turkce })
        assertEquals(AramaNormu.normallestir("فروض الوضوء"), e.single().arapca.first())
    }

    @Test fun meshMuddetiVeMest() {
        val e = s.eslestir("Mestler üzerine meshin müddeti ne kadardır?")
        val t = e.map { it.turkce }
        assertTrue(t.toString(), "mest" in t)
        // "meshin müddeti" iki kelimelik satırla eşleşir, tek "mesh" satırı ayrıca alınmaz.
        assertTrue(t.toString(), "mesh müddeti" in t && "mesh" !in t)
        // Sıra sorudaki yere göre.
        assertEquals(e.sortedBy { it.bas }, e)
    }

    @Test fun temkinliYalnizBaskasiYoksa() {
        assertEquals(listOf("kaplar"), s.eslestir("kaplar").map { it.turkce })
        assertTrue(s.eslestir("kaplar").single().temkinli)
        assertEquals(listOf("abdest"), s.eslestir("abdest kaplar").map { it.turkce })
    }

    @Test fun ozgunYazimAyniSirada() {
        // Arama için ة/ى birleşir; yazım ayarı için özgün yazım (hareke yok, ة korunur) aynı sırada tutulur.
        val e = s.eslestir("Abdestin farzları").single()
        assertEquals(e.arapca.size, e.arapcaOzgun.size)
        assertEquals(Tahkik.yazimNormu("فروض الوضوء"), e.arapcaOzgun.first())
        val m = Sozluk.oku("ibadet\tnamaz\tnamaz\tالصلاة;صلاة\t").eslestir("namaz").single()
        assertTrue(m.arapcaOzgun.toString(), m.arapcaOzgun.first().endsWith("ة"))
        assertTrue(m.arapca.first().endsWith("ه"))
    }

    @Test fun eslesmeYoksaBos() {
        assertTrue(s.eslestir("Bugün hava nasıl?").isEmpty())
        assertTrue(s.eslestir("").isEmpty())
    }

    @Test fun enCokDortSatir() {
        val e = s.eslestir("abdest mesh mest kaplar müddet abdestin farzları ne kadar", enCok = 4)
        assertTrue(e.count { !it.soru } <= 4 && e.count { it.soru } <= Sozluk.EN_COK_SORU)
    }

    /** Uygulamadaki varlık, araştırma klasöründeki sözlükle aynı (elle kopyalandı; ikisi ayrışmasın). */
    @Test fun varlikArastirmaSozluguyleAyni() {
        val kok = generateSequence(File("").absoluteFile) { it.parentFile }.firstOrNull { File(it, "docs/arastirma/sozluk").isDirectory } ?: return
        val a = File(kok, "docs/arastirma/sozluk/sozluk_birlesik.tsv").readText()
        val b = File(kok, "app/src/main/assets/sozluk/${Sozluk.VARLIK.substringAfter('/')}").readText()
        assertEquals(a, b)
        val gercek = Sozluk.oku(b)
        assertTrue(gercek.boyut > 6000)
        val e = gercek.eslestir("Abdestin farzları kaçtır?")
        assertTrue(e.toString(), e.any { m -> m.arapca.any { it.contains(AramaNormu.normallestir("فروض")) } })
        val m = gercek.eslestir("Mest üzerine mesh müddeti ne kadardır?")
        assertTrue(m.toString(), m.any { x -> x.arapca.contains(AramaNormu.normallestir("مدة المسح")) })
    }

    /** Denetim 1.24.1: genel kelimeler alakasız bab satırına düşmez; ünlü düşmesi; soru satırı konu satırından önce. */
    @Test fun genelKelimeVeUnluDusmesi() {
        val t = Sozluk.oku(listOf(
            "yargi\tşehâdet\tşahit sayısı;dört;bir\tمراتب الشهادة;أربعة\t",
            "muamelat\ticâre\tkira süresi;müddet\tالمدة;مدة الإجارة\t",
            "soru\tsüre\tne kadar;müddet\tمدة;المدة\t",
            "ibadet\thayız\thayız;hayz\tالحيض;حيض\t",
            "ibadet\tabdest\tabdest\tالوضوء\t",
        ).joinToString("\n"))
        assertEquals(listOf("abdest"), t.eslestir("Bir kimse abdest alırken").map { it.turkce })
        val h = t.eslestir("Hayzın müddeti ne kadardır?")
        assertTrue(h.toString(), h.any { it.turkce == "hayız" && !it.soru })
        assertTrue(h.toString(), h.none { it.arapca.contains(AramaNormu.normallestir("مدة الإجارة")) })
        assertTrue(h.toString(), h.any { it.soru })
    }
}
