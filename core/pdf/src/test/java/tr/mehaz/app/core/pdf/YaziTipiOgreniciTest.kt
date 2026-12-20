package tr.mehaz.app.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Görev 11.4 (yazı tipi öğrenme) için pdfium'suz testler. Glifler ve metin uydurmadır; "OCR" öğretmeni gerçek metni
 * küçük hatalarla (harf değişimi, hemze düşürme) verir. Ölçülen: öğrenilen tablo PDF'in kendi glifinden doğru metni
 * kuruyor mu, sağlam yazı tipine dokunulmuyor mu, umutsuz yazı tipi OCR'a bırakılıyor mu.
 */
class YaziTipiOgreniciTest {

    private val CUMLELER = listOf(
        "قال المصنف رحمه الله تعالى باب المياه لا يجوز رفع الحدث إلا بالماء المطلق",
        "وهو ما يقع عليه اسم ماء بلا قيد فإن تغير بشيء طاهر فهو طاهر غير مطهر",
        "والصلاة والسلام على سيدنا محمد وعلى آله وصحبه أجمعين في كل وقت وحين",
        "فصل في بيان أحكام الطهارة وما يتعلق بها من المسائل التي يحتاج إليها الطالب",
        "قال الشيخ رضي الله عنه ومن شك في الطهارة بنى على اليقين وهذا أصل كبير",
        "مسألة إذا اجتمع الحيض والجنابة كفى غسل واحد لهما عند أكثر أهل العلم",
        "وذكر في الكتاب أن السواك سنة مؤكدة عند كل صلاة وعند تغير الفم",
        "باب التيمم وهو القصد إلى الصعيد الطيب لمسح الوجه واليدين بنية مخصوصة",
    )
    private val HAREKELI = listOf("كَتَبَ", "عِلْمٌ", "مُحَمَّدٌ", "الْحَمْدُ", "بِسْمِ", "قُلْ", "رَبِّ", "اللَّهِ")

    private class Kurulan(val sayfalar: List<HamSayfa>, val ocr: List<List<OgretmenSatiri>>, val dogru: List<List<String>>)

    /**
     * Sayfaları kurar. [kod]: (harf, kelimedeki konum 0 tek/1 baş/2 orta/3 son) → PDF kodu. "الله" ve "لا" bağ glifiyle,
     * harekeler küçük ayrı gliflerle çizilir.
     */
    private fun kur(
        sayfaSayisi: Int, yt: String, rnd: Random, harekeli: Boolean = true,
        kod: (Char, Int) -> Int, bag: (String) -> Int?, harekeKodu: (Char) -> Int,
        ocrHata: Double = 0.02, hemzeDusur: Double = 0.3,
    ): Kurulan {
        val sayfalar = ArrayList<HamSayfa>()
        val ocrlar = ArrayList<List<OgretmenSatiri>>()
        val dogrular = ArrayList<List<String>>()
        var sira = 0
        for (p in 0 until sayfaSayisi) {
            val glifler = ArrayList<Glif>()
            val ocr = ArrayList<OgretmenSatiri>()
            val dogru = ArrayList<String>()
            for (r in 0 until 18) {
                val y = 760f - r * 24f
                val kelimeler = CUMLELER[(p * 18 + r) % CUMLELER.size].split(' ').toMutableList()
                if (harekeli && r % 2 == 0) kelimeler[rnd.nextInt(kelimeler.size)] = HAREKELI[rnd.nextInt(HAREKELI.size)]
                val satirMetni = kelimeler.joinToString(" ")
                dogru += satirMetni
                var sag = 560f
                val bas = sag
                for (k in kelimeler) {
                    // Kelimeyi birimlere ayır: bağ (الله, لا) ya da tek harf + harekeleri.
                    val birimler = ArrayList<Pair<String, String>>() // (harf(ler), harekeler)
                    var i = 0
                    while (i < k.length) {
                        val c = k[i]
                        if (Yazi.isaretMi(c.code)) { birimler[birimler.size - 1] = birimler.last().first to birimler.last().second + c; i++; continue }
                        val sade = k.substring(i).filter { !Yazi.isaretMi(it.code) }
                        val b = listOf("الله", "لا").firstOrNull { sade.startsWith(it) && bag(it) != null }
                        if (b != null) {
                            // Bağın harekeleri: bağın içindeki harekeler bağ birimine yazılır.
                            var n = 0
                            var j = i
                            val har = StringBuilder()
                            while (j < k.length && n < b.length) { if (Yazi.isaretMi(k[j].code)) har.append(k[j]) else n++; j++ }
                            while (j < k.length && Yazi.isaretMi(k[j].code)) { har.append(k[j]); j++ }
                            birimler += b to har.toString()
                            i = j
                        } else {
                            birimler += c.toString() to ""
                            i++
                        }
                    }
                    birimler.forEachIndexed { bi, (h, har) ->
                        val w = if (h.length > 1) 11f else 6f
                        val sol = sag - w
                        val konum = when { birimler.size == 1 -> 0; bi == 0 -> 1; bi == birimler.size - 1 -> 3; else -> 2 }
                        val kd = if (h.length > 1) bag(h)!! else kod(h[0], konum)
                        glifler += Glif(kd, sol, sag, y - 2f, y + 10f, sag, y, 14f, 0f, 400, false, false, 0, sira++, sol, sag)
                        for (m in har) {
                            val alt = m in "\u0650\u064D"
                            val (a, u) = if (alt) (y - 6f) to (y - 3f) else (y + 12f) to (y + 15f)
                            glifler += Glif(harekeKodu(m), sol + 1.5f, sag - 1.5f, a, u, sol + 1.5f, y, 14f, 0f, 400, false, false, 0, sira++, sol + 1.5f, sag - 1.5f)
                        }
                        sag = sol
                    }
                    sag -= 4f
                }
                // Öğretmen: gerçek metin, küçük hatalarla.
                val bozuk = buildString {
                    for (c in satirMetni) {
                        when {
                            c in "أإ" && rnd.nextDouble() < hemzeDusur -> append('ا')
                            Character.isLetter(c) && rnd.nextDouble() < ocrHata -> append("بتثنيسشصض"[rnd.nextInt(9)])
                            else -> append(c)
                        }
                    }
                }
                ocr += OgretmenSatiri(bozuk, sag - 2f, y - 7f, bas + 2f, y + 16f)
            }
            sayfalar += HamSayfa(glifler, listOf(yt), 600f, 800f)
            ocrlar += ocr
            dogrular += dogru
        }
        return Kurulan(sayfalar, ocrlar, dogrular)
    }

    private fun coz(k: Kurulan, ogretmen: Boolean = true) = PdfCozucu(
        object : PdfCozucu.Kaynak {
            override val sayfaSayisi get() = k.sayfalar.size
            override fun sayfa(no: Int) = k.sayfalar[no]
            override fun etiket(no: Int): String? = null
            override fun yerImleri(): List<YerImi> = emptyList()
        },
        if (ogretmen) Ogretmen { k.ocr[it] } else null,
    ).coz()

    /** Harf hata oranı (harf uzayında, katlamasız: hemze ve te merbuta da doğru olmalı). */
    private fun hata(k: Kurulan, s: PdfCozucu.Sonuc): Double {
        var harf = 0
        var uz = 0
        s.sayfalar.forEachIndexed { i, p ->
            val c = YaziTipiOgrenici.harfler(p.satirlar.joinToString(" ") { it.metin })
            val d = YaziTipiOgrenici.harfler(k.dogru[i].joinToString(" "))
            harf += d.length
            uz += YaziTipiOgrenici.uzaklik(c, d)
        }
        return uz.toDouble() / harf
    }

    private val ALFABE = "ابتثجحخدذرزسشصضطظعغفقكلمنهويءآأإؤئىة"
    private val HAREKE = "\u064B\u064C\u064D\u064E\u064F\u0650\u0651\u0652"

    @Test fun bilinmeyenKodlamaOgrenilir() {
        // Her harfin dört biçimi özel alanda rastgele bir koda konmuş; PDF metni hiç okunamıyor.
        val rnd = Random(11)
        val kodlar = (0xE000 until 0xE000 + ALFABE.length * 4 + 20).shuffled(rnd)
        val k = kur(12, "Bozuk", rnd,
            kod = { c, f -> kodlar[ALFABE.indexOf(c) * 4 + f] },
            bag = { b -> if (b == "الله") kodlar[ALFABE.length * 4] else kodlar[ALFABE.length * 4 + 1] },
            harekeKodu = { m -> kodlar[ALFABE.length * 4 + 2 + HAREKE.indexOf(m)] },
        )
        val onceki = coz(k, ogretmen = false)
        assertTrue("öğretmensiz okunmamalıydı: ${hata(k, onceki)}", hata(k, onceki) > 0.5)
        val s = coz(k)
        val h = hata(k, s)
        assertTrue("öğrenilen tablo: hata $h\n${s.rapor.ogrenmeKaydi}\n${s.sayfalar[3].satirlar.take(3).joinToString("\n") { it.metin }}", h < 0.01)
        assertEquals(listOf("Bozuk"), s.rapor.ogrenilenYaziTipleri)
        val metin = s.sayfalar.joinToString("\n") { p -> p.satirlar.joinToString("\n") { it.metin } }
        assertTrue(metin, metin.contains("الله"))
        // Harekeler de öğrenildi (şedde, fetha); okunamadı işareti kalmadı.
        assertTrue(metin, metin.contains("مُحَمَّدٌ") || metin.contains("رَبِّ") || metin.contains("كَتَبَ"))
        assertFalse(metin, metin.contains(Yazi.OKUNAMADI))
    }

    @Test fun saglamYaziTipineDokunulmaz() {
        // Unicode harfli düzgün yazı tipi: öğretmen hatalı olsa da (hemze düşürür) metin katmanı aynen kalır.
        val rnd = Random(5)
        val k = kur(8, "Amiri", rnd, harekeli = false, kod = { c, _ -> c.code }, bag = { null }, harekeKodu = { it.code }, hemzeDusur = 0.8)
        val s = coz(k)
        assertTrue(s.rapor.ogrenmeKaydi.toString(), s.rapor.ogrenilenYaziTipleri.isEmpty())
        assertTrue(s.rapor.okunamazYaziTipleri.isEmpty())
        assertTrue(hata(k, s) < 0.005)
    }

    @Test fun yanlisLafzatullahDuzeltilir() {
        // Unicode yazı tipi, ama "الله" bağ glifi PDF'te yanlış bildiriliyor (yalnız "ه"): 2.6.0'daki "اله" şikâyeti.
        val rnd = Random(3)
        val k = kur(9, "Naskh", rnd, harekeli = false, kod = { c, _ -> c.code }, bag = { b -> if (b == "الله") 0x0647 else null }, harekeKodu = { it.code })
        val once = coz(k, ogretmen = false)
        assertTrue(hata(k, once) > 0.01)
        val s = coz(k)
        // "ه" kodu hem gerçek ه hem bağ için kullanıldığından tek kodla ayrılamaz: tablo tutmaz, yazı tipi OCR'a bırakılır
        // ya da (ه çoğunlukla gerçek ه ise) aynen kalır. Sessizce yanlış "tablo" kurulmamalı.
        assertFalse(s.rapor.ogrenmeKaydi.toString(), s.rapor.ogrenilenYaziTipleri.contains("Naskh") && hata(k, s) > hata(k, once))
    }

    @Test fun umutsuzYaziTipiOcrBirakilir() {
        // Bütün harfler tek koda düşmüş: hiçbir tablo tutmaz; yazı tipi okunamaz sayılır (satırları OCR okur).
        val rnd = Random(9)
        val k = kur(8, "Tek", rnd, harekeli = false, kod = { _, _ -> 0xE123 }, bag = { 0xE123 }, harekeKodu = { 0xE124 })
        val s = coz(k)
        assertTrue(s.rapor.ogrenmeKaydi.toString(), "Tek" in s.rapor.okunamazYaziTipleri)
        assertTrue(s.rapor.ogrenilenYaziTipleri.isEmpty())
    }

    @Test fun ayirVeUzaklik() {
        val (h, i) = YaziTipiOgrenici.ayir("بِسْمِ \uFDF2 ﻻ")
        assertEquals("بسمالله" + "لا", h)
        assertEquals("\u0650", i[0])
        assertEquals("\u0652", i[1])
        assertEquals(1, YaziTipiOgrenici.uzaklik("كتاب", "كتب"))
    }
}
