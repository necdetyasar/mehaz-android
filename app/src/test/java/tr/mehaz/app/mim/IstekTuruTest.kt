package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IstekTuruTest {
    private fun t(s: String) = IstekTuru.coz(s)

    @Test fun tahric() {
        assertEquals(IstekTuru.Cozum(IstekTuru.TAHRIC, "إنما الأعمال بالنيات"), t("Tahric: إنما الأعمال بالنيات"))
        assertEquals(IstekTuru.Cozum(IstekTuru.TAHRIC, "إنما الأعمال بالنيات"), t("tahriç “إنما الأعمال بالنيات”"))
        assertEquals(IstekTuru.Cozum(IstekTuru.TAHRIC, "lâ salâte illâ bi-fâtihati'l-kitâb"), t("\"lâ salâte illâ bi-fâtihati'l-kitâb\" hangi kitaplarda geçiyor?"))
    }

    @Test fun gorusTaramaIstilah() {
        assertEquals(IstekTuru.GORUS, t("Mest üzerine mesh süresinde mezheplerin görüşleri").tur)
        assertEquals("Mest üzerine mesh süresinde", t("Mest üzerine mesh süresinde mezheplerin görüşleri").sorgu)
        assertEquals(IstekTuru.Cozum(IstekTuru.GORUS, "kunut duası"), t("Karşılaştır: kunut duası"))
        assertEquals(IstekTuru.Cozum(IstekTuru.TARAMA, "teyemmüm"), t("Konu taraması: teyemmüm"))
        assertEquals(IstekTuru.Cozum(IstekTuru.TARAMA, "misvak"), t("tara: misvak"))
        assertEquals(IstekTuru.Cozum(IstekTuru.ISTILAH, "istihaza"), t("Istılah: istihaza"))
        assertEquals(IstekTuru.Cozum(IstekTuru.ISTILAH, "Teyemmüm"), t("Teyemmüm nedir?"))
        assertEquals(IstekTuru.Cozum(IstekTuru.ISTILAH, "kulleteyn"), t("kulleteyn ne demek"))
    }

    @Test fun olaganSoru() {
        assertEquals(IstekTuru.Cozum(IstekTuru.SORU, "Abdestin farzları kaçtır?"), t("Abdestin farzları kaçtır?"))
        // Uzun cümle "nedir" ile bitse de olağan soru.
        assertEquals(IstekTuru.SORU, t("Mestler üzerine meshin mukim için süresi nedir?").tur)
        // Yalnız tetikleyici yazılırsa olağan soru (boş arama yok).
        assertEquals(IstekTuru.SORU, t("tahric:").tur)
    }

    /** Denetim 1.24.0: tetikleyici kelimenin parçası olan sözler tür sayılmaz; büyük İ/I tanınır. */
    @Test fun kelimeSiniri() {
        assertEquals(IstekTuru.Cozum(IstekTuru.SORU, "Tarifi nedir namazın?"), t("Tarifi nedir namazın?"))
        assertEquals(IstekTuru.SORU, t("Tahricin usulü nedir hocam bize anlat?").tur)
        assertEquals(IstekTuru.SORU, t("Karşılaştırmalı fıkıh dersinde ne okunur?").tur)
        assertEquals(IstekTuru.SORU, t("Istılahlar hakkında bilgi ver bana lütfen").tur)
        assertEquals(IstekTuru.Cozum(IstekTuru.ISTILAH, "istihaza"), t("İstılah: istihaza"))
        assertEquals(IstekTuru.Cozum(IstekTuru.ISTILAH, "istihaza"), t("ISTILAH istihaza"))
        assertEquals(IstekTuru.Cozum(IstekTuru.TAHRIC, "بسم الله"), t("TAHRİC بسم الله"))
        assertEquals(IstekTuru.SORU, t("Mest meshinin karşılaştırılması hakkında").tur)
    }

    @Test fun tarifPasaji() {
        assertTrue(IstekTuru.tarifMi("Teyemmüm lügatte kasıt demektir."))
        assertTrue(IstekTuru.tarifMi("Istılahta temiz toprağa yönelmeye denir."))
        assertTrue(IstekTuru.tarifMi("التيمم لغةً: القصد، وشرعاً: مسح الوجه واليدين"))
        assertFalse(IstekTuru.tarifMi("Teyemmüm su bulunmayınca yapılır."))
    }

    @Test fun siralamaEserBasinaVeOncelik() {
        fun k(no: Int, kitap: String, alinti: String, b: Double) =
            Tahkik.Kaynak(no, kitap, no, "Eser $kitap", null, null, alinti, null, emptyList(), benzerlik = b, kitapDili = "tr")
        val adaylar = listOf(
            k(1, "a", "Teyemmüm su bulunmadığı zaman toprakla yapılır.", 0.9),
            k(2, "a", "Teyemmüm iki darbe ile yüz ve kollara yapılır.", 0.85),
            k(3, "b", "Teyemmüm lügatte kasıt ve yönelmek demektir.", 0.5),
            k(4, "c", "Teyemmümün sahih olmasının birkaç şartı vardır.", 0.7),
        )
        val c = Tahkik.cozumle("teyemmüm")
        val gorus = Tahkik.sirala(adaylar, c, enCok = 8, kitapBasina = 1, dilKotasi = false).filterNot { it.elendi }
        assertEquals(listOf("a", "b", "c"), gorus.map { it.kitap }.sorted())
        assertEquals("a", gorus.first().kitap)
        val istilah = Tahkik.sirala(adaylar, c, oncelik = { IstekTuru.tarifMi(it.alinti) }).filterNot { it.elendi }
        assertEquals("b", istilah.first().kitap)
    }

    @Test fun turSozuIstilahDegil() {
        fun t(x: String) = IstekTuru.coz(x).tur
        assertEquals(IstekTuru.SORU, t("Meshin müddeti nedir?"))
        assertEquals(IstekTuru.SORU, t("Misvakın hükmü nedir?"))
        assertEquals(IstekTuru.SORU, t("Abdestin farzları nedir?"))
        assertEquals(IstekTuru.ISTILAH, t("Sünnet nedir?"))
        assertEquals(IstekTuru.ISTILAH, t("Teyemmüm nedir?"))
    }

    @Test fun terimTamlamasiIstilahKalir() {
        fun t(x: String) = IstekTuru.coz(x).tur
        assertEquals(IstekTuru.ISTILAH, t("Sünnet-i müekkede nedir?"))
        assertEquals(IstekTuru.ISTILAH, t("Farz-ı kifaye nedir?"))
        assertEquals(IstekTuru.ISTILAH, t("Hükmî temizlik nedir?"))
        assertEquals(IstekTuru.ISTILAH, t("Vakt-i kerahet nedir?"))
        assertEquals(IstekTuru.SORU, t("Hayzın süresi nedir?"))
    }
}
