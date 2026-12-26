package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Test

class AyniEserTest {
    private var no = 0
    private fun k(ad: String, muellif: String?, dil: String, arapca: String? = null, ayni: String? = null, id: String = "k${no++}") = KitapKaydi(
        id = id, baslik = ad, arapcaBaslik = arapca, muellif = muellif, dil = dil, birim = null, dal = "cat-04", cilt = null,
        sayfaSayisi = 1, ilkSayfa = 1, sonSayfa = 1, eklenme = 0, konum = null, konumSirasi = null, konumZamani = null, ayniEser = ayni,
    )
    private fun ayni(a: KitapKaydi, b: KitapKaydi) = AyniEser.kumeler(listOf(a, b)).isNotEmpty().also { assertEquals(it, AyniEser.kumeler(listOf(b, a)).isNotEmpty()) }

    private val minhac = k("منهاج الطالبين وعمدة المفتين في الفقه", "النووي", "ar")
    private val samileMinhac = k("Minhâcü't-Tâlibîn", "النووي", "ar", arapca = "منهاج الطالبين وعمدة المفتين في الفقه")

    @Test fun adlardanBulunur() {
        for (m in listOf(minhac, samileMinhac)) {
            assertEquals(true, ayni(m, k("Minhâcü't-Tâlibîn Tercümesi", "İmam Nevevî", "tr")))
            assertEquals(true, ayni(m, k("Minhâc", "Nevevî", "tr")))
            assertEquals(true, ayni(m, k("Nevevî Minhâcü't-Tâlibîn 1. Cilt", null, "tr")))
        }
        assertEquals(true, ayni(k("رياض الصالحين", "النووي", "ar"), k("Riyâzü's-Sâlihîn", null, "tr")))
        assertEquals(true, ayni(k("مختصر القدوري في الفقه الحنفي", "القدوري", "ar"), k("Kudûrî Tercümesi", "Kudûrî", "tr")))
        assertEquals(true, ayni(k("مختصر القدوري في الفقه الحنفي", "القدوري", "ar"), k("Muhtasaru'l-Kudûrî", null, "tr")))
    }

    @Test fun baskaEserKarismaz() {
        assertEquals(false, ayni(minhac, k("Riyâzü's-Sâlihîn", "Nevevî", "tr")))
        // Müellif bilinmiyorsa tek kelime yetmez; müellif tutmuyorsa hiç.
        assertEquals(false, ayni(minhac, k("Minhâc", null, "tr")))
        assertEquals(false, ayni(minhac, k("Minhâcü't-Tâlibîn", "Gazâlî", "tr")))
        // Şerh, eserin kendisi değildir.
        assertEquals(false, ayni(k("شرح رياض الصالحين", "ابن عثيمين", "ar"), k("Riyâzü's-Sâlihîn", null, "tr")))
        assertEquals(false, ayni(k("مختصر منهاج القاصدين", "ابن قدامة", "ar"), k("Minhâc", "İbn Kudâme", "tr")))
        assertEquals(false, ayni(k("Minhâc", "Nevevî", "tr"), k("Minhâc", "Nevevî", "tr")))
    }

    @Test fun kullanicininSecimiGecerlidir() {
        val tr = k("Fıkıh Dersleri", null, "tr", ayni = minhac.id)
        assertEquals(true, ayni(minhac, tr))
        assertEquals(false, ayni(minhac, k("Minhâcü't-Tâlibîn", "Nevevî", "tr", ayni = "")))
        assertEquals(false, ayni(minhac.copy(ayniEser = ""), tr))
        assertEquals(minhac.id, AyniEser.oneri(k("Minhâcü't-Tâlibîn", "Nevevî", "tr"), listOf(k("رياض الصالحين", "النووي", "ar"), minhac))?.id)
    }

    @Test fun arapcasiOnceYanYanaGelir() {
        val tr = k("Minhâcü't-Tâlibîn Tercümesi", "Nevevî", "tr")
        val a = k("Büyük İslam İlmihali", "Ömer Nasuhi Bilmen", "tr")
        val b = k("رياض الصالحين", "النووي", "ar")
        fun sira(vararg l: KitapKaydi) = AyniEser.yanYana(l.toList(), AyniEser.kumeler(l.toList())) { it }
        assertEquals(listOf(minhac, tr, a, b), sira(tr, a, b, minhac))
        assertEquals(listOf(a, minhac, tr, b), sira(a, minhac, b, tr))
        assertEquals(listOf(tr, a), sira(tr, a))
    }

    /** Kullanıcının kütüphanesi binlerce Arapça kitap olabilir. */
    @Test fun buyukKutuphanedeUzunSurmez() {
        val l = SamileListesi.oku(java.io.File("../../app/src/main/assets/samile/liste.tsv").inputStream()).kitaplar
        val hepsi = l.map { k(it.ad, it.muellif, "ar") } + l.filter { it.turkceAd != null }.map { k(it.turkceAd!!, null, "tr") }
        val t = System.nanoTime()
        AyniEser.kumeler(hepsi)
        val ms = (System.nanoTime() - t) / 1_000_000
        println("KUME $ms ms, ${hepsi.size} kitap")
        assertEquals("$ms ms", true, ms < 5000)
    }

    /** Uygulamadaki Şamile listesinin Türkçe adlarıyla: her ad kendi Arapça kitabını bulmalı, başkasını bulmamalı. */
    @Test fun samileListesindeOlculur() {
        val f = java.io.File("../../app/src/main/assets/samile/liste.tsv")
        val l = SamileListesi.oku(f.inputStream()).kitaplar
        val ar = l.map { AyniEser.Eser(k(it.ad, it.muellif, "ar")) }
        val adli = l.withIndex().filter { it.value.turkceAd != null }
        var dogru = 0; var yanlis = 0
        for ((i, s) in adli) {
            val t = AyniEser.Eser(k(s.turkceAd!!.substringBefore(" ("), s.turkceAd!!.substringAfter("(", "").removeSuffix(")").ifEmpty { null }, "tr"))
            if (AyniEser.adlardan(t, ar[i])) dogru++
            yanlis += ar.indices.count { it != i && l[it].turkceAd != s.turkceAd && AyniEser.adlardan(t, ar[it]) }
        }
        // 8 bin kitapta 160 ad: 115 doğru, 73 yanlış çift (4.2.0). Kötüleşirse durur.
        assertEquals("doğru $dogru, yanlış $yanlis", true, dogru >= 115 && yanlis <= 75)
    }
}
