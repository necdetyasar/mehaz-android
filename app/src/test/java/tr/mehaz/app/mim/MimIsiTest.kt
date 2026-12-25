package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tr.mehaz.app.core.database.kitap.KitapBulucu
import tr.mehaz.app.mim.MimIsi.Tekrar
import java.time.LocalDateTime
import java.time.ZoneId

/** Mim'in işleri (3.8.0, K95). Şimdi: 6 Ocak 2027 çarşamba 10.00. */
class MimIsiTest {
    private val bolge = ZoneId.of("Europe/Istanbul")
    private fun ms(g: Int, s: Int, d: Int = 0) = LocalDateTime.of(2027, 1, g, s, d).atZone(bolge).toInstant().toEpochMilli()
    private val simdi = ms(6, 10)
    private fun coz(s: String) = MimIsKurali.coz(s, simdi, bolge)
    private fun h(ne: String, an: Long, t: Tekrar = Tekrar.YOK, u: Boolean = false) = MimIsi.Hatirlat(ne, an, t, u)

    @Test fun hatirlatma() {
        for ((s, b) in listOf(
            "Sabah yediye ezber için beni uyandır" to h("Ezber", ms(7, 7), u = true),
            "Akşam dokuz buçukta kitap okumayı hatırlat" to h("Kitap okuma", ms(6, 21, 30)),
            "Öğleden sonra üçte ilacımı hatırlat" to h("İlacımı", ms(6, 15)),
            "Beni yarın 5:30'da kaldırır mısın" to h("", ms(7, 5, 30), u = true),
            "20 dakika sonra çayı hatırlat" to h("Çayı", ms(6, 10, 20)),
            "Yarım saat sonra derse başlamayı hatırlat" to h("Derse başlama", ms(6, 10, 30)),
            "Bir buçuk saat sonra beni uyandır" to h("", ms(6, 11, 30), u = true),
            "Her sabah altıda beni uyandır" to h("", ms(7, 6), Tekrar.GUNLUK, true),
            "Her cuma saat onda Kehf okumayı hatırlat" to h("Kehf okuma", ms(8, 10), Tekrar.HAFTALIK),
            "Yarın sekize çeyrek kala toplantıyı hatırlat" to h("Toplantıyı", ms(7, 7, 45)),
            "Dokuzu on geçe annemi aramayı hatırlat" to h("Annemi arama", ms(6, 21, 10)),
            "Pazartesi 14.00'te randevuyu hatırlatır mısın" to h("Randevuyu", ms(11, 14)),
            "Saat 11'de hatırlat" to h("", ms(6, 11)),
            "Gece on ikide hatırlat" to h("", ms(7, 0)),
            "Yedi kırk beşte virdimi hatırlat" to h("Virdimi", ms(6, 19, 45)),
            "Yarın sabah on bire alarm kur" to h("", ms(7, 11), u = true),
            "Sabah namazına altıda uyandır" to h("Sabah namazına", ms(7, 6), u = true),
            "Beşte 3 sayfa okumayı hatırlat" to h("3 sayfa okuma", ms(6, 17)),
        )) assertEquals(s, b, coz(s))
        assertEquals(MimIsi.SaatSor("Kitap okuma", false), coz("Kitap okumayı hatırlat"))
        assertEquals(MimIsi.SaatSor("", true), coz("Beni yarın uyandır"))
        assertEquals(h("Kitap", ms(6, 19)), MimIsKurali.saatCevabi("7", MimIsi.SaatSor("Kitap", false), simdi, bolge))
        assertEquals(h("", ms(7, 6, 30), u = true), MimIsKurali.saatCevabi("altı buçuk olsun", MimIsi.SaatSor("", true), simdi, bolge))
        assertNull(MimIsKurali.saatCevabi("boş ver", MimIsi.SaatSor("", true), simdi, bolge))
    }

    @Test fun digerIsler() {
        for ((s, b) in listOf<Pair<String, MimIsi>>(
            "Arapça çalışalım" to MimIsi.Ders(false), "İngilizce derse devam" to MimIsi.Ders(true), "Hadi Arapça dersine başlayalım mı" to MimIsi.Ders(false), "Arapça dersini aç" to MimIsi.Ders(false),
            "Ezberime bakayım" to MimIsi.EzberAc, "Ezber defterini aç" to MimIsi.EzberAc,
            "Sabırla ilgili yer bul" to MimIsi.Ara("Sabır"), "Kitaplarımda sabırla ilgili yer bulur musun" to MimIsi.Ara("Sabır"), "Tevekkül hakkında bir şeyler bul" to MimIsi.Ara("Tevekkül"),
            "Kitaplarda mest üzerine mesh ara" to MimIsi.Ara("Mest üzerine mesh"),
            "Hidaye'nin 45. sayfasını aç" to MimIsi.KitapAc("Hidaye'nin", 45, null, true), "Mültekayı aç" to MimIsi.KitapAc("Mültekayı", null, null, false),
            "Hidaye 2. cilt 120. sayfayı açar mısın" to MimIsi.KitapAc("Hidaye", 120, 2, true), "Kaldığım yerden devam edelim" to MimIsi.KitapAc(null, null, null, true),
        )) assertEquals(s, b, coz(s))
    }

    @Test fun sohbetIsSayilmaz() {
        for (s in listOf(
            "Dün Arapça dersi çok zordu, bıktım", "Hatırlatma kurmayı hiç sevmiyorum", "Bugün canım çok sıkkın", "Selam nasılsın", "Yarın sınavım var, heyecanlıyım", "Ezberim çok kötü gidiyor",
            "Bana verdiğim sözü hatırlat", "Bu şarkı bana çocukluğumu hatırlatıyor", "Annem beni yedide uyandırdı", "Beni sakın uyandırma", "Arapça çalışmak zor geliyor", "Kitapları çok seviyorum",
            "Ona ne diyeceğimi bilmiyorum", "Yarın sabah yedide kalkacağım", "Oruçluyken diş fırçalamak orucu bozar mı",
        )) assertNull(s, coz(s))
        // Kütüphanede yoksa sohbet sayılır.
        assertEquals(false, (coz("Telefonu aç") as MimIsi.KitapAc).kesin)
    }

    @Test fun vakitYazisiVeTekrar() {
        assertEquals("Yarın 07.00", MimIsKurali.vakitYazisi(ms(7, 7), Tekrar.YOK, simdi, bolge))
        assertEquals("Bugün 21.30", MimIsKurali.vakitYazisi(ms(6, 21, 30), Tekrar.YOK, simdi, bolge))
        assertEquals("Her cuma 10.00", MimIsKurali.vakitYazisi(ms(8, 10), Tekrar.HAFTALIK, simdi, bolge))
        assertEquals("20 Ocak 10.00", MimIsKurali.vakitYazisi(ms(20, 10), Tekrar.YOK, simdi, bolge))
        assertEquals(ms(7, 7), MimIsKurali.sonraki(ms(1, 7), Tekrar.GUNLUK, simdi, bolge))
        assertEquals(ms(8, 10), MimIsKurali.sonraki(ms(1, 10), Tekrar.HAFTALIK, simdi, bolge))
        assertNull(MimIsKurali.sonraki(ms(1, 10), Tekrar.YOK, simdi, bolge))
    }

    @Test fun kitapKodlaBulunur() {
        fun k(id: String, ad: String, ar: String? = null, m: String? = null, c: String? = null) = KitapBulucu.Kitap(id, ad, ar, m, c)
        val l = listOf(
            k("h1", "el-Hidâye", "الهداية في شرح بداية المبتدي", "المرغيناني", "1. cilt"), k("h2", "el-Hidâye", "الهداية في شرح بداية المبتدي", "المرغيناني", "2. cilt"),
            k("m", "ملتقى الأبحر", null, "إبراهيم الحلبي"), k("r", "Riyâzü's-Sâlihîn", null, "Nevevî"), k("i", "حاشية ابن عابدين", null, "ابن عابدين"),
        )
        fun b(s: String, c: Int? = null) = KitapBulucu.bul(s, l, c).map { it.id }
        assertEquals(listOf("h1", "h2"), b("Hidaye'nin"))
        assertEquals(listOf("h2"), b("Hidaye", 2))
        assertEquals(listOf("m"), b("Mültekayı"))
        assertEquals(listOf("r"), b("Riyazüs salihini"))
        assertEquals(listOf("i"), b("ibni abidini"))
        assertEquals(emptyList<String>(), b("Telefonu"))
        assertEquals(emptyList<String>(), b("perdeyi"))
    }
}
