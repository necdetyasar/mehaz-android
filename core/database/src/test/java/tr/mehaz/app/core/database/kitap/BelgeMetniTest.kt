package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** TXT, Markdown ve PDF metninin kitap biçimine çevrilmesi (K73). Yalnız uydurma metin. */
class BelgeMetniTest {

    private fun metinler(ic: BelgeIcerigi) = ic.sayfalar.flatMap { s -> s.bloklar.map { it[1] } }

    @Test fun utf8VeTurkceWindowsCozulur() {
        assertEquals(BelgeMetni.CozulmusMetin("Şükür ılık", "UTF-8"), BelgeMetni.coz("Şükür ılık".toByteArray()))
        val w = BelgeMetni.coz("Şükür ılık".toByteArray(charset("windows-1254")))
        assertEquals("Şükür ılık", w.metin)
        assertTrue(w.kodlama.startsWith("Windows-1254"))
        assertEquals("Ağaç", BelgeMetni.coz(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "Ağaç".toByteArray()).metin)
        assertEquals("Ağaç", BelgeMetni.coz(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "Ağaç".toByteArray(Charsets.UTF_16LE)).metin)
        assertEquals("Uydurma metin", BelgeMetni.coz("Uydurma metin".toByteArray(Charsets.UTF_16LE)).metin)
    }

    @Test fun kurtceTaninir() {
        fun kod(s: String) = BelgeMetni.dilBul(s.repeat(8)).kod
        assertEquals("ku", kod("Uydurma nivîsek e; ew bi xwe xwendina pirtûkê ji me re dibêje û qenciyê dixwaze. "))
        assertEquals("tr", kod("Uydurma bir Türkçe metindir; kitabın okunması hâlinde faydası görülür, hikâye anlatılır. "))
        assertEquals(BelgeMetni.Dil("ar", true), BelgeMetni.dilBul("بنڤێ خودێ ئەڤ پەرتووکا مە یا کوردی یە و ژ خوە رە دخوینن ".repeat(8)))
        assertEquals("ar", kod("هذا كتاب مصنوع للتجربة وليس من كتب أهل العلم "))
        assertEquals("tr", BelgeMetni.dilBul("xw ê").kod)
    }

    @Test fun dilTespiti() {
        assertEquals("ar", BelgeMetni.dil("بسم الله الرحمن الرحيم abc"))
        assertEquals("tr", BelgeMetni.dil("Uydurma Türkçe metin, içinde الله geçse de."))
    }

    @Test fun baslikSezgisi() {
        assertTrue(BelgeMetni.baslikMi("BİRİNCİ BÖLÜM"))
        assertTrue(BelgeMetni.baslikMi("İkinci Bölüm: Namaz"))
        assertTrue(BelgeMetni.baslikMi("Giriş"))
        assertTrue(BelgeMetni.baslikMi("ÖNSÖZ"))
        assertFalse(BelgeMetni.baslikMi("Girişimcilik üzerine bir not"))
        assertTrue(BelgeMetni.baslikMi("باب الطهارة"))
        assertFalse(BelgeMetni.baslikMi("Bu bir cümledir."))
        assertFalse(BelgeMetni.baslikMi("123"))
        assertFalse(BelgeMetni.baslikMi("Ab"))
        assertFalse(BelgeMetni.baslikMi("x".repeat(81)))
    }

    @Test fun txtParagraflarKirikSatirlarVeTire() {
        val satir = "Bu satır kırık metin örneğidir ve yaklaşık elli karakteri geçer, keli-"
        val ic = BelgeMetni.txt("BİRİNCİ BÖLÜM\n\n$satir\nmeyi böler.\n\nİkinci paragraf.\n")
        assertEquals(1, ic.sayfalar.size)
        assertEquals(listOf("h2", "BİRİNCİ BÖLÜM"), ic.sayfalar[0].bloklar[0])
        assertEquals("Bu satır kırık metin örneğidir ve yaklaşık elli karakteri geçer, kelimeyi böler.", ic.sayfalar[0].bloklar[1][1])
        assertEquals("İkinci paragraf.", ic.sayfalar[0].bloklar[2][1])
        assertEquals(listOf(IcindekilerSatiri(1, "BİRİNCİ BÖLÜM", 1)), ic.icindekiler)
    }

    @Test fun txtBosSatirsizHerSatirParagraf() {
        val ic = BelgeMetni.txt((1..30).joinToString("\n") { "Uydurma paragraf $it, uzunca bir satır olarak yazılmıştır ve tek başına durur." })
        assertEquals(30, metinler(ic).size)
    }

    @Test fun txtUzunMetinSayfalaraBolunurMetinKaybolmaz() {
        val paragraflar = (1..40).map { "Paragraf $it. " + "kelime ".repeat(60).trim() }
        val ic = BelgeMetni.txt(paragraflar.joinToString("\n\n"))
        assertTrue(ic.sayfalar.size > 5)
        assertEquals((1..ic.sayfalar.size).toList(), ic.sayfalar.map { it.no })
        ic.sayfalar.forEach { s -> assertTrue(s.bloklar.sumOf { it[1].length } <= BelgeMetni.HEDEF_SAYFA + 500) }
        assertEquals(paragraflar, metinler(ic))
    }

    @Test fun cokUzunParagrafCumleSonundanBolunur() {
        val cumle = "Uydurma cümle burada biter. "
        val p = cumle.repeat(400).trim()
        val parcalar = BelgeMetni.bolunmus(p)
        assertTrue(parcalar.size > 1)
        parcalar.forEach { assertTrue(it.length <= BelgeMetni.EN_UZUN_PARAGRAF) }
        assertTrue(parcalar.dropLast(1).all { it.endsWith(".") })
        assertEquals(p.replace(" ", ""), parcalar.joinToString("").replace(" ", ""))
    }

    @Test fun formFeedSayfaAyraci() {
        val ic = BelgeMetni.txt("bir\u000Ciki\u000C\u000Cdört\u000C")
        assertEquals(4, ic.sayfalar.size)
        assertEquals(listOf("M", BelgeMetni.BOS_METIN_SAYFASI), ic.sayfalar[2].bloklar[0])
        assertFalse(ic.sayfalar[2].aranabilir)
        assertTrue(ic.sayfalar[3].aranabilir)
    }

    @Test fun markdownBasliklarListelerVeSatirIci() {
        val ic = BelgeMetni.md(
            "# Uydurma Eser\n\nBu **kalın** ve *eğik* [bağ](http://ornek) metin\nikinci satır.\n\n- madde\n2. sıralı\n\n---\n\n" +
                "Alt Başlık\n==========\n\n## İkinci\n\n```\n# kod değil başlık\n```\n\n> alıntı satırı\n\n<b>etiket</b> \\*yıldız\\*\n",
        )
        val b = ic.sayfalar.flatMap { it.bloklar }
        assertEquals(listOf("h1", "Uydurma Eser"), b[0])
        assertEquals(listOf("p", "Bu \u0001kalın\u0002 ve eğik bağ metin ikinci satır."), b[1])
        assertEquals(listOf("p", "• madde"), b[2])
        assertEquals(listOf("p", "2. sıralı"), b[3])
        assertEquals(listOf("r", ""), b[4])
        assertEquals(listOf("h1", "Alt Başlık"), b[5])
        assertEquals(listOf("h2", "İkinci"), b[6])
        assertEquals(listOf("p", "# kod değil başlık"), b[7])
        assertEquals(listOf("p", "alıntı satırı"), b[8])
        assertEquals(listOf("p", "etiket *yıldız*"), b[9])
        assertEquals("Uydurma Eser", ic.ilkBaslik)
        assertEquals(listOf(1, 1, 2), ic.icindekiler.map { it.duzey })
        assertTrue(metinler(ic).none { it.contains("http") })
    }

    @Test fun markdownBirinciDuzeyBaslikYeniSayfaBaslatir() {
        val govde = "kelime ".repeat(120).trim()
        val ic = BelgeMetni.md("# Bir\n\n$govde\n\n# İki\n\n$govde\n")
        assertEquals(2, ic.sayfalar.size)
        assertEquals(listOf(IcindekilerSatiri(1, "Bir", 1), IcindekilerSatiri(1, "İki", 2)), ic.icindekiler)
    }

    @Test fun pdfUstAltBilgiVeSayfaNumarasiAyiklanir() {
        val govde = { n: Int -> (1..12).joinToString("\n") { i -> "Sayfa $n gövde satırı ${"abcdefghijkl"[i - 1]} olan uydurma ve epeyce uzun bir cümledir; kenar bilgisinden uzundur" } }
        val sayfalar = (1..6).map { "UYDURMA ESER ADI\n${govde(it)}\n- $it -" } + listOf("", "Tek satır\n7")
        val r = BelgeMetni.pdf(sayfalar)
        val ic = r.icerik
        assertEquals(8, ic.sayfalar.size)
        assertEquals((1..8).toList(), ic.sayfalar.map { it.no })
        val ilk = metinler(BelgeIcerigi(listOf(ic.sayfalar[0]), emptyList())).joinToString(" ")
        assertFalse(ilk.contains("UYDURMA ESER ADI"))
        assertFalse(ilk.contains("- 1 -"))
        assertTrue(ilk.contains("gövde satırı a "))
        assertTrue(ilk.contains("gövde satırı l "))
        assertFalse(ic.sayfalar[6].aranabilir)
        // Uygulamanın notu kitap metni değil: künye bloğu (aramaya ve alıntıya girmez).
        assertEquals(listOf(listOf("M", BelgeMetni.BOS_SAYFA_NOTU)), ic.sayfalar[6].bloklar)
        assertEquals(listOf(listOf("p", "Tek satır")), ic.sayfalar[7].bloklar)
        assertEquals(1, r.bosSayfa)
        assertEquals(13, r.atilanSatir)
    }

    @Test fun azSayfadaGecenSayiIcerikSayilir() {
        val govde = "Uydurma gövde satırı epeyce uzun bir cümledir ve kenar bilgisi sayılmaz, kalır."
        val sayfalar = listOf("1453\n$govde\n$govde\n$govde", "$govde\n$govde\n$govde\nSon cümle.", "$govde\n$govde\n$govde\nSon cümle.", "$govde\n$govde\n$govde\nSon.")
        val r = BelgeMetni.pdf(sayfalar)
        assertEquals("1453", r.icerik.sayfalar[0].bloklar[0][1].take(4))
        assertEquals(0, r.atilanSatir)
    }

    /** 3.0.1: satır sonunda kapanan ara söz tiresi kelime bölmez. */
    @Test fun araSozTiresiKelimeyiBirlestirmez() {
        assertEquals("Uydurma söz -vakte uyarak- burada sürer", BelgeMetni.satirlariBirlestir(listOf("Uydurma söz -vakte uyarak-", "burada sürer")))
        assertEquals("Uydurma keli -ara söz- ve kelimeyi böler", BelgeMetni.satirlariBirlestir(listOf("Uydurma keli -ara söz- ve keli-", "meyi böler")))
    }

    @Test fun pdfTireVeParagrafSonu() {
        val satirlar = listOf(
            "Uydurma bir paragrafın ilk satırı burada uzunca devam ediyor ve keli-",
            "meyi bölüyor, sonra ikinci satır da aynı genişlikte sürüp gidiyor.",
            "Kısa son satır.",
            "Yeni paragraf burada başlıyor ve yine uzunca devam eden bir satır olur.",
            "BÖLÜM BAŞLIĞI",
        )
        val b = BelgeMetni.pdfBloklari(satirlar.map { BelgeMetni.PdfSatiri(it) })
        assertEquals("p", b[0][0])
        assertTrue(b[0][1].contains("kelimeyi bölüyor"))
        assertTrue(b[0][1].endsWith("Kısa son satır."))
        assertEquals("Yeni paragraf burada başlıyor ve yine uzunca devam eden bir satır olur.", b[1][1])
        assertEquals(listOf("h2", "BÖLÜM BAŞLIĞI"), b[2])
    }

    // ---------------------------------------------------------------- Paket A2: PDF okuyucu ipuçları

    private fun st(m: String, b: Boolean = false, p: Boolean = false) = BelgeMetni.PdfSatiri(m, b, p)

    @Test fun ipucluBaslikVeParagrafBasi() {
        val uzun = "Uydurma gövde satırı epeyce uzun bir cümledir ve sayfanın genişliğini doldurur"
        val sayfa = listOf(
            st("Birinci kısım", b = true), st("ve iki satıra taşan başlığı", b = true),
            st(uzun, p = true), st(uzun), st("ilk paragrafın sonu"),
            st(uzun, p = true), st("ikinci paragraf"),
        )
        val r = BelgeMetni.pdf(BelgeMetni.PdfGirdisi(listOf(sayfa)))
        val b = r.icerik.sayfalar[0].bloklar
        assertEquals(listOf("h2", "Birinci kısım ve iki satıra taşan başlığı"), b[0])
        assertEquals("p", b[1][0])
        assertTrue(b[1][1].endsWith("ilk paragrafın sonu"))
        assertEquals("$uzun ikinci paragraf", b[2][1])
        assertEquals(3, b.size)
        assertEquals(listOf(IcindekilerSatiri(1, "Birinci kısım ve iki satıra taşan başlığı", 1)), r.icerik.icindekiler)
        assertFalse(r.icindekilerYerImlerinden)
    }

    @Test fun yerImleriIcindekilerOlurVeEtiketSayfaBasligiOlur() {
        val sayfalar = (1..3).map { listOf(st("Uydurma sayfa $it metni burada yer alıyor.")) }
        val yerImleri = listOf(IcindekilerSatiri(1, "  Önsöz ", 1), IcindekilerSatiri(5, "Derin", 3), IcindekilerSatiri(1, "Taşan", 9), IcindekilerSatiri(1, " ", 2))
        val r = BelgeMetni.pdf(BelgeMetni.PdfGirdisi(sayfalar, yerImleri, listOf("iv", "", "1")))
        assertEquals(listOf(IcindekilerSatiri(1, "Önsöz", 1), IcindekilerSatiri(3, "Derin", 3)), r.icerik.icindekiler)
        assertTrue(r.icindekilerYerImlerinden)
        assertEquals(listOf("s. iv", null, "s. 1"), r.icerik.sayfalar.map { it.baslik })
        // Sayısı tutmayan etiket listesi yok sayılır.
        assertEquals(listOf(null, null, null), BelgeMetni.pdf(BelgeMetni.PdfGirdisi(sayfalar, etiketler = listOf("1"))).icerik.sayfalar.map { it.baslik })
    }

    @Test fun okunamayanYaziIsaretlenir() {
        val r = BelgeMetni.pdf(BelgeMetni.PdfGirdisi(listOf(listOf(st("Önce \uFFFC \uFFFC, \uFFFC sonra \uFFFC.")))))
        assertEquals(listOf("p", "Önce ${BelgeMetni.OKUNAMADI_ISARETI} sonra ${BelgeMetni.OKUNAMADI_ISARETI}."), r.icerik.sayfalar[0].bloklar[0])
        assertEquals(2, r.okunamayanParca)
    }

    @Test fun uzunIpucluBaslikParagrafOlur() {
        val kalin = (1..5).map { st("Kalın dizilmiş metnin $it. satırı burada uzunca sürüp gidiyor", b = true) }
        val b = BelgeMetni.pdf(BelgeMetni.PdfGirdisi(listOf(kalin))).icerik.sayfalar[0].bloklar
        assertEquals(listOf("p"), b.map { it[0] })
    }

    /** 3.0.3: satır sonunda bölünen tamlamanın tiresi kalır; kelime bölen tire yine kalkar. */
    @Test fun satirSonundaTamlamaTiresiKalir() {
        fun b(vararg s: String) = BelgeMetni.satirlariBirlestir(s.toList())
        assertEquals("Bu farz-ı kifâyedir.", b("Bu farz-", "ı kifâyedir."))
        assertEquals("ehl-i sünnet", b("ehl-", "i sünnet"))
        assertEquals("gazâ-yı ekber", b("gazâ-", "yı ekber"))
        assertEquals("kapıyı açtı", b("kapı-", "yı açtı"))
        assertEquals("kelime ikinci", b("keli-", "me ikinci"))
        assertEquals("evin içinde", b("ev-", "in içinde"))
    }
}
