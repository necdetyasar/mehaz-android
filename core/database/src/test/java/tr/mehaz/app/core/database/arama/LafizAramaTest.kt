package tr.mehaz.app.core.database.arama

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.IceAktarici
import tr.mehaz.app.core.database.kitap.Kitaplik
import tr.mehaz.app.core.database.kitap.UydurmaKutuphane
import java.io.File
import java.security.MessageDigest

/** Görev 3.2: Lafız araması, sayım, sayfalama (imleç) ve pasaj boyaması. Bütün metinler uydurmadır. */
class LafizAramaTest {
    @get:Rule val klasor = TemporaryFolder()

    private val tam = AramaNormu.Kip.TAM_IFADE
    private val tum = AramaNormu.Kip.TUM_KELIMELER

    private val kitaplar = listOf(
        // 60 sayfa; her sayfada "namaz" geçer, 3'e bölünen sayfalarda "Kur’ân" de; 7. sayfa aranmaz (ns).
        UydurmaKutuphane.Kitap(
            id = "fikih", baslik = "Fıkıh Kitabı", nums = (1..60).toList(), ch = 25, ns = listOf(7),
            sayfa = { no ->
                listOf(
                    listOf("h1", "Bölüm $no"),
                    listOf("p", "Bu sayfada NAMAZ ve abdest anlatılır." + if (no % 3 == 0) " Kur’ân okunur." else ""),
                    listOf("M", "künye namaz"),
                )
            },
        ),
        UydurmaKutuphane.Kitap(
            id = "arapca", baslik = "Kitâbü's-Salât", nums = (560..564).toList(), ch = 4, lang = "ar",
            sayfa = { no -> listOf(listOf("p", "بَابُ الصَّلاةِ وَالزَّكَاةِ ${no}")) },
        ),
        UydurmaKutuphane.Kitap(
            id = "zengin", baslik = "Zengin", nums = listOf(1, 2), ch = 2,
            sayfa = { no ->
                if (no == 1) listOf(listOf("H", "<p>Vakit <b>na</b>maz için<sup>1</sup> şarttır &amp; farzdır.</p>"))
                else listOf(listOf("p", "oruç \u0001ve\u0002 zekât"))
            },
        ),
    )

    private fun hazir(dizinle: Boolean = true): Veritabani {
        val f = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(kitaplar)) }
        val ozet = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        val vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))
        IceAktarici(vt).aktar(f, ozet)
        if (dizinle) assertEquals(AramaDizini.Sonuc.HAZIR, AramaDizini(vt).calis())
        return vt
    }

    private fun sorgu(m: String, kip: AramaNormu.Kip = tam) = LafizSorgusu.olustur(m, kip)!!

    @Test fun soruEkleriAtilir() {
        val t = AramaNormu.Kip.TUM_KELIMELER
        val f = AramaNormu.Kip.TAM_IFADE
        assertEquals(listOf("hayizli", "kadin", "kuran", "okuyabilir"), LafizSorgusu.olustur("Hayızlı kadın Kur'an okuyabilir mi?", t)!!.terimler.map { AramaNormu.normallestir(it) })
        assertEquals(listOf("caiz", "degil"), LafizSorgusu.olustur("Caiz midir değil mi", t)!!.terimler.map { AramaNormu.normallestir(it) })
        // Tam ifadede yalnız sondan.
        assertEquals(AramaNormu.normallestir("caiz mi degil"), LafizSorgusu.olustur("caiz mi değil mü", f)!!.ifade)
        assertEquals(AramaNormu.normallestir("namaz kilinir"), LafizSorgusu.olustur("namaz kılınır mı", f)!!.ifade)
        // Yalnız ekten oluşan sorgu aynen kalır; ekle başlayan başka kelimeler atılmaz.
        assertEquals(AramaNormu.normallestir("mi"), LafizSorgusu.olustur("mi", t)!!.ifade)
        assertEquals(AramaNormu.normallestir("misafir mizan"), LafizSorgusu.olustur("misafir mizan", t)!!.ifade)
        assertTrue(AramaNormu.normallestir("müdür") in LafizSorgusu.SORU_EKLERI)
        // "müdür" ortada isimdir, sonda soru eki ("caiz müdür").
        assertEquals(AramaNormu.normallestir("medrese mudur hoca"), LafizSorgusu.olustur("medrese müdür hoca", t)!!.ifade)
        assertEquals(AramaNormu.normallestir("caiz"), LafizSorgusu.olustur("caiz müdür", t)!!.ifade)
    }

    @Test fun sorguNormalizeEdilirVeKisaSorguReddedilir() {
        assertNull(LafizSorgusu.olustur("a", tam))
        assertNull(LafizSorgusu.olustur(" ;; ' ", tam))
        assertEquals(listOf("kuran i kerim"), sorgu("Kur'ân-ı Kerîm").terimler)
        assertEquals(listOf("namaz", "abdest"), sorgu("NAMAZ abdest namaz", tum).terimler)
        // Tek harfli kelime, başka kelime varken atılır (bütün dizini taramasın).
        assertEquals(listOf("ebu", "kasim"), sorgu("Ebu l Kasım", tum).terimler)
        assertEquals(listOf("a", "b"), sorgu("a b", tum).terimler)
        assertEquals(listOf("الصلاه"), sorgu("الصَّلاة").terimler)
    }

    @Test fun tamIfadeKitapKitapSayilir() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            val o = a.ozet(sorgu("namaz"), null)
            // fikih: 60 sayfa - aranmaz 1 = 59 (M bloğu aranmaz); zengin: 1 (H içinde etiketler atılarak "namaz").
            assertEquals(listOf(LafizArama.KitapSayisi("fikih", 59), LafizArama.KitapSayisi("zengin", 1)), o.kitaplar)
            assertEquals(60, o.toplamSayfa)
            assertFalse(o.kismi)
            assertEquals(20, a.ozet(sorgu("kuran okunur"), null).toplamSayfa)
            assertEquals(0, a.ozet(sorgu("okunur kuran"), null).toplamSayfa)
            assertEquals(0, a.ozet(sorgu("künye"), null).toplamSayfa)
        }
    }

    @Test fun tumKelimelerSirasizVeKisaKelimeyle() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            assertEquals(20, a.ozet(sorgu("okunur kuran", tum), null).toplamSayfa)
            assertEquals(20, a.ozet(sorgu("okunur abdest kuran", tum), null).toplamSayfa)
            // İki harfli kelime LIKE ile: "ve" + "kuran".
            assertEquals(20, a.ozet(sorgu("ve kuran", tum), null).toplamSayfa)
            assertEquals(0, a.ozet(sorgu("oruç namaz", tum), null).toplamSayfa)
            // Kalın yazı imi kelimeyi bölmez: "oruç ve zekât" tam ifade bulunur.
            assertEquals(1, a.ozet(sorgu("oruc ve zekat"), null).toplamSayfa)
        }
    }

    @Test fun arapcaAramaHarekeVeElifFarkiOlmadan() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            assertEquals(listOf(LafizArama.KitapSayisi("arapca", 5)), a.ozet(sorgu("الصلاة والزكاة"), null).kitaplar)
            val b = a.bulgular(sorgu("الصلاه"), "arapca", -1, 3)
            assertEquals(listOf(560, 561, 562), b.map { it.sayfaNo })
            val p = b.first().pasaj
            assertEquals("الصَّلاةِ", p.metin.substring(p.vurgular.first().first, p.vurgular.first().last + 1))
        }
    }

    /** 3.0.0 (K76): Arapça hadis metni Tam ifade ve Tüm kelimelerle; lafzatullahın üç yazımı (اللَّه، ٱللَّه، ﷲ) aynıdır. */
    @Test fun arapcaHadisVeLafzatullah() {
        val hadis = listOf(
            UydurmaKutuphane.Kitap(
                id = "hadis", baslik = "Hadis", nums = listOf(1, 2, 3), ch = 3, lang = "ar",
                sayfa = { no ->
                    when (no) {
                        1 -> listOf(listOf("p", "قَالَ رَسُولُ اللَّهِ صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ: إِنَّمَا الْأَعْمَالُ بِالنِّيَّاتِ"))
                        2 -> listOf(listOf("p", "قال رسول \uFDF2 في الصلاة"))
                        else -> listOf(listOf("p", "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"))
                    }
                },
            ),
        )
        val f = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(hadis)) }
        val ozet = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        KutuphaneSemasi.ac(File(klasor.root, "hadis.db"), File(klasor.root, "yedek2")).use { vt ->
            IceAktarici(vt).aktar(f, ozet)
            assertEquals(AramaDizini.Sonuc.HAZIR, AramaDizini(vt).calis())
            val a = LafizArama(vt)
            fun sayfalar(q: String, kip: AramaNormu.Kip = tam) = a.bulgular(sorgu(q, kip), "hadis", -1, 10).map { it.sayfaNo }
            assertEquals(listOf(1), sayfalar("انما الاعمال بالنيات"))
            assertEquals(listOf(1), sayfalar("إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ"))
            assertEquals(listOf(1), sayfalar("بالنيات الاعمال", tum))
            assertEquals(listOf(1, 2), sayfalar("رسول الله"))
            assertEquals(listOf(1, 2, 3), sayfalar("الله"))
            assertEquals(listOf(3), sayfalar("بسم الله الرحمن الرحيم"))
        }
    }

    @Test fun kapsamSeciliKitaplar() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            assertEquals(listOf(LafizArama.KitapSayisi("zengin", 1)), a.ozet(sorgu("namaz"), listOf("zengin")).kitaplar)
            assertEquals(emptyList<LafizArama.KitapSayisi>(), a.ozet(sorgu("namaz"), listOf("arapca")).kitaplar)
            assertEquals(emptyList<LafizArama.KitapSayisi>(), a.ozet(sorgu("namaz"), emptyList()).kitaplar)
        }
    }

    /** Görev 4.5: arşivdeki kitap hiçbir kapsamda aranmaz, eksik dizin sayılmaz; geri alınınca yine bulunur. */
    @Test fun arsivdekiKitapAranmaz() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            val once = a.ozet(sorgu("namaz"), null).kitaplar.map { it.kitap }
            assertTrue("zengin" in once)
            val k = Kitaplik(vt)
            assertTrue(k.arsivle("zengin", true))
            assertFalse("zengin" in a.ozet(sorgu("namaz"), null).kitaplar.map { it.kitap })
            assertEquals(emptyList<LafizArama.KitapSayisi>(), a.ozet(sorgu("namaz"), listOf("zengin")).kitaplar)
            assertTrue(k.arsivle("zengin", false))
            assertEquals(once, a.ozet(sorgu("namaz"), null).kitaplar.map { it.kitap })
        }
    }

    @Test fun arsivdekiKitapEksikDizinSayilmaz() {
        hazir(dizinle = false).use { vt ->
            Kitaplik(vt).arsivle("arapca", true)
            assertEquals(listOf("fikih", "zengin"), LafizArama(vt).ozet(sorgu("namaz"), null).eksikKitaplar)
        }
    }

    /** ARAMA.md 5: ilk üç, sonra 20'şer; aynı sayfa iki kez görünmez; sayfa bağlantıları doğru. */
    @Test fun ilkUcSonra20serTekrarsizVeDogruSayfa() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            val s = sorgu("namaz")
            val ilk = a.bulgular(s, "fikih", -1, 3)
            assertEquals(listOf(1, 2, 3), ilk.map { it.sayfaNo })
            val gorulen = ilk.toMutableList()
            while (true) {
                val devam = a.bulgular(s, "fikih", gorulen.last().sira, 20)
                if (devam.isEmpty()) break
                assertTrue(devam.size <= 20)
                gorulen += devam
            }
            assertEquals(59, gorulen.size)
            assertEquals(gorulen.size, gorulen.map { it.sayfaNo }.toSet().size)
            assertFalse(7 in gorulen.map { it.sayfaNo })
            // Sayfa numarası sayfanın kendi metniyle tutarlı (bölüm başlığı "Bölüm N").
            gorulen.forEach { assertTrue(it.pasaj.metin, it.pasaj.vurgular.isNotEmpty()) }
            assertEquals("Başlık", ilk.first().bolum)
        }
    }

    @Test fun pasajEslesmeyiOzgunMetindeBoyar() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            val p = a.bulgular(sorgu("kuran"), "fikih", -1, 1).single().pasaj
            assertEquals(3, a.bulgular(sorgu("kuran"), "fikih", -1, 1).single().sayfaNo)
            val v = p.vurgular.single()
            assertEquals("Kur’ân", p.metin.substring(v.first, v.last + 1))
            assertEquals(1, p.gecis)
            // H bloğu: etiket ve dipnot numarası atılmış metinde "namaz" (iki etiket arasına bölünmüş) boyanır.
            val h = a.bulgular(sorgu("namaz için"), "zengin", -1, 3).single().pasaj
            assertEquals("namaz için", h.metin.substring(h.vurgular.single().first, h.vurgular.single().last + 1))
            assertTrue(h.metin, "&" in h.metin && "<" !in h.metin)
            // Kalın yazı imleri pasajda görünmez.
            val k = a.bulgular(sorgu("oruc ve zekat"), "zengin", -1, 3).single().pasaj
            assertEquals("oruç ve zekât", k.metin)
            assertEquals(0..12, k.vurgular.single())
        }
    }

    @Test fun uzunSayfadaKesitVeGecisSayisi() {
        val kelimeler = (1..400).joinToString(" ") { if (it % 50 == 0) "Hedefİfade" else "dolgu$it" }
        val e = AramaNormu.esle(kelimeler)
        assertEquals(AramaNormu.normallestir(kelimeler), e.metin)
        val p = Pasaj.olustur(kelimeler, sorgu("hedefifade"), arapca = false)
        assertTrue(p.basKesik && p.sonKesik)
        assertTrue(p.metin.length in 100..220)
        assertEquals("Hedefİfade", p.metin.substring(p.vurgular.first().first, p.vurgular.first().last + 1))
        assertEquals(8, p.gecis)
        assertTrue(p.metin.first() != ' ' && p.metin.startsWith("dolgu"))
    }

    /** Boyama için eşleme, normalizasyonun kendisiyle aynı metni üretir (Yunanca son sigma dışında). */
    @Test fun eslemeNormalizasyonlaAyni() {
        val ornekler = listOf(
            "Kur'an-ı Kerîm’de “İMAN” ve IŞIK; ğüşiöç ÂLİM", "  كِتَابُ الصَّلاةِ  ـــ ١٢٣ ", "ﻛﺘﺎﺏ ﷲ", "a´lâ ʿİlm ʾ",
            "Straße ǅ ﬁ ½ ²", "x\u0001kalın\u0002y", "", " ;; ",
        )
        for (o in ornekler) assertEquals(o, AramaNormu.normallestir(o), AramaNormu.esle(o).metin)
        val vakalar = MiniJson.oku(File(System.getProperty("mehaz.arama.vakalar")).readText()) as List<*>
        val farkli = vakalar.map { (it as List<*>)[0] as String }
            .filter { 'Σ' !in it }
            .filter { AramaNormu.esle(it).metin != AramaNormu.normallestir(it) }
        assertEquals(farkli.take(3).toString(), 0, farkli.size)
        // Her normalize karakterin özgün yeri metnin içinde ve sıralı.
        val e = AramaNormu.esle("Kur’ân-ı  Kerîm")
        assertEquals("kuran i kerim", e.metin)
        assertEquals("Kur’ân", "Kur’ân-ı  Kerîm".substring(e.bas[0], e.son[4]))
        assertEquals("Kerîm", "Kur’ân-ı  Kerîm".substring(e.bas[8], e.son[12]))
    }

    /** İşlenmemiş kitap yüzünden "sonuç yok" denmez: dizini bitmemiş kitaplar bildirilir. */
    @Test fun dizinEksikseKismiBildirilir() {
        hazir(dizinle = false).use { vt ->
            val a = LafizArama(vt)
            val o = a.ozet(sorgu("namaz"), null)
            assertTrue(o.kismi)
            assertEquals(listOf("fikih", "arapca", "zengin"), o.eksikKitaplar)
            assertEquals(listOf("zengin"), a.ozet(sorgu("namaz"), listOf("zengin")).eksikKitaplar)
            vt.calistir("DELETE FROM word_todo")
            AramaDizini(vt).calis(parti = 10, iptalMi = object : () -> Boolean {
                var n = 0
                override fun invoke() = n++ >= 2
            })
            val yarim = a.ozet(sorgu("namaz"), null)
            assertTrue(yarim.kismi)
            assertEquals(listOf(LafizArama.KitapSayisi("fikih", 20)), yarim.kitaplar)
            AramaDizini(vt).calis()
            assertFalse(a.ozet(sorgu("namaz"), null).kismi)
        }
    }

    /** Pasaj hazırlama hızlı olmalı: 2.500 harflik Türkçe sayfa için eşleme (önbellekle) birkaç ms. */
    @Test fun eslemeHizli() {
        val sayfa = "Şâfiî fıkhında namazın şartları ve rükünleri; ğüşıöç ÂLİM Kur’ân-ı Kerîm. ".repeat(35)
        repeat(20) { AramaNormu.esle(sayfa) }
        val bas = System.nanoTime()
        repeat(50) { AramaNormu.esle(sayfa) }
        val ms = (System.nanoTime() - bas) / 1_000_000.0 / 50
        assertTrue("sayfa başı $ms ms", ms < 20)
        assertEquals(AramaNormu.normallestir(sayfa), AramaNormu.esle(sayfa).metin)
    }

    /** Kelime sınırı ve iki harfli kelime dizinde aranır (K97); metnin kopyası tutulmaz. */
    @Test fun ikiHarfliKelimeVeSinir() {
        hazir().use { vt ->
            val a = LafizArama(vt)
            assertEquals(1, a.ozet(sorgu("ve"), listOf("zengin")).toplamSayfa)
            assertEquals(0, a.ozet(sorgu("ek", tam), null).toplamSayfa)
            assertEquals(1, a.ozet(sorgu("at", tum), listOf("zengin")).toplamSayfa) // "zekat" sonunda
            assertEquals(0, a.ozet(sorgu("ruc", tam), null).toplamSayfa)
            assertEquals(1, a.ozet(sorgu("ruc", tum), null).toplamSayfa)
        }
    }

    /** Sayımlar `book_stat`'tan gelir; satır eksikse sayfalardan, sonuç aynıdır. */
    @Test fun kitapSayilariEksikkenDeAyni() {
        hazir().use { vt ->
            val l = Kitaplik(vt).liste()
            assertEquals(3, vt.tek("SELECT count(*) FROM book_stat") { it.int(0) })
            val o = LafizArama(vt).ozet(sorgu("namaz"), null)
            vt.calistir("DELETE FROM book_stat")
            assertEquals(l, Kitaplik(vt).liste())
            assertEquals(o, LafizArama(vt).ozet(sorgu("namaz"), null))
            vt.calistir("UPDATE page SET ocr=1 WHERE book_id='zengin' AND no=1")
            assertEquals(1, Kitaplik(vt).kitap("zengin")!!.ocrSayfa)
            tr.mehaz.app.core.database.kitap.KitapSayilari.tamamla(vt)
            assertEquals(1, Kitaplik(vt).kitap("zengin")!!.ocrSayfa)
            assertEquals(3, vt.tek("SELECT count(*) FROM book_stat") { it.int(0) })
        }
    }
}
