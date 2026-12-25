package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.arama.AramaNormu
import java.io.InputStream

/** Şamile listesindeki kitap (3.8.0, K95). [vefat] hicrî, bilinmiyorsa 0; [cilt] ve [sayfa] bilinmiyorsa 0. */
class SamileKitabi(
    val no: Int,
    /** Arşivdeki dal numarası (1–40, [SamileListesi.DALLAR]). */
    val dal: Int,
    val ad: String,
    /** Bilinen eserin Türkçe adı; yoksa null. */
    val turkceAd: String?,
    val muellif: String?,
    val vefat: Int,
    val cilt: Int,
    val sayfa: Int,
    val tur: Int,
    private val yolEki: String?,
    /** Baskı kartı: yayınevi, muhakkik, basım yılı (satır satır). */
    val kart: List<String>,
) {
    /** Arama için bir kez hazırlanır. */
    internal val adKelimeleri = kelimeler(ad)
    internal val muellifKelimeleri = kelimeler(muellif ?: "")
    internal val turkceKelimeler = turkceAd?.let { AramaNormu.normallestir(it.replace('\'', ' ').replace('-', ' ')).split(' ') } ?: emptyList()

    /** Dosyanın arşivdeki yolu. */
    val yol: String get() = "%02d__%s/%d__%s/pages.jsonl".format(java.util.Locale.ROOT, dal, SamileListesi.DALLAR.getValue(dal).yol, no, yolEki ?: slug(ad))

    /** Uzunluk sırası için yaklaşık boy; bilinmeyen 0. */
    val boy: Int get() = maxOf(sayfa, cilt * 450)

    /** Kartta [etiketler]den biriyle başlayan ilk satırın değeri. */
    fun karttan(vararg etiketler: String): String? =
        kart.firstNotNullOfOrNull { s -> etiketler.firstOrNull { s.startsWith("$it:") || s.startsWith("$it :") }?.let { s.substringAfter(':').trim() } }?.ifEmpty { null }

    /** Kitap bilgilerindeki baskı satırı: yayınevi, basım. */
    val baski: String? get() = listOfNotNull(karttan("الناشر"), karttan("الطبعة", "عام النشر")).joinToString("، ").take(KitapBilgisi.EN_UZUN_BASKI).ifEmpty { null }

    internal companion object {
        private val AYRAC = Regex("[^\\p{L}\\p{N}_]+")
        fun slug(ad: String) = AYRAC.replace(ad, "-").trim('-')

        fun kelimeler(s: String): List<String> = AramaNormu.normallestir(s).split(' ').filter { it.isNotEmpty() }
            .map { if (it.length > 4 && it.startsWith("وال")) it.drop(3) else if (it.length > 3 && it.startsWith("ال")) it.drop(2) else if (it.length > 4 && it.startsWith("لل")) it.drop(2) else it }
    }
}

/** Şamile kitap listesi: okuma, Türkçe ya da Arapça harfle arama, süzme ve sıralama. Android'e bağlı değildir. */
class SamileListesi(val kitaplar: List<SamileKitabi>) {

    /** [yol]: arşivdeki klasör adı, [ad]: ekrandaki Türkçe ad, [dal]: kitabın Me'haz'daki ilim dalı. */
    class Dal(val yol: String, val ad: String, val dal: String)

    enum class Sira(val ad: String) { ILGI("İlgi"), AD("Ad"), VEFAT("Vefat yılı"), BOY("Kısa olan önce") }

    private val noya by lazy { kitaplar.associateBy { it.no } }
    fun bul(no: Int): SamileKitabi? = noya[no]

    /** Dal başına kitap sayısı. */
    val dalSayilari: Map<Int, Int> by lazy { kitaplar.groupingBy { it.dal }.eachCount() }

    /**
     * [sorgu]nun her kelimesi adda ya da müellifte geçmelidir. Sıra [Sira.ILGI] iken ad müelliften, tam kelime ön
     * ekten, kısa ad uzun addan öncedir; sorgu boşsa Türkçe adı bilinen eserler başta gelir.
     */
    fun ara(sorgu: String, dal: Int? = null, sira: Sira = Sira.ILGI, iptalMi: () -> Boolean = { false }): List<SamileKitabi> {
        val q = Sorgu(sorgu)
        var puanli = ArrayList<Pair<SamileKitabi, Int>>()
        val tamlar = ArrayList<Pair<SamileKitabi, Int>>()
        for (k in kitaplar) {
            if (iptalMi()) return emptyList()
            if (dal != null && k.dal != dal) continue
            val p = if (q.bos) (if (k.turkceAd != null) 1 else 0) else q.puan(k)
            if (p >= 0) { puanli += k to p; if (!q.bos && q.tam) tamlar += k to p }
        }
        // Kelimenin tamamı geçen kitap varsa yalnız başı benzeyenler gösterilmez.
        if (tamlar.isNotEmpty()) puanli = tamlar
        val ilgi = compareByDescending<Pair<SamileKitabi, Int>> { it.second }.thenBy { it.first.ad.length }.thenBy { it.first.no }
        val s: Comparator<Pair<SamileKitabi, Int>> = when (sira) {
            Sira.ILGI -> ilgi
            Sira.AD -> compareBy<Pair<SamileKitabi, Int>> { it.first.adKelimeleri.joinToString(" ") }.thenBy { it.first.no }
            Sira.VEFAT -> compareBy<Pair<SamileKitabi, Int>> { if (it.first.vefat == 0) Int.MAX_VALUE else it.first.vefat }.then(ilgi)
            Sira.BOY -> compareBy<Pair<SamileKitabi, Int>> { if (it.first.boy == 0) Int.MAX_VALUE else it.first.boy }.then(ilgi)
        }
        return puanli.sortedWith(s).map { it.first }
    }

    private class Sorgu(ham: String) {
        private class Kelime(val metin: String, val arapca: Boolean, val latin: List<String>)

        private val kelimeler: List<Kelime> = AramaNormu.normallestir(ham.replace('\'', ' ').replace('’', ' ').replace('-', ' ')).split(' ')
            .filter { it.isNotEmpty() && it !in ATLA }
            .map { s ->
                if (s.any(BelgeMetni::arapcaHarf)) Kelime(SamileKitabi.kelimeler(s).firstOrNull() ?: s, true, emptyList())
                else Kelime(s, false, HarfEsleme.bicimler(s))
            }
        val bos = kelimeler.isEmpty()

        /** Son [puan] çağrısında her kelime tam mı tuttu (yalnız başı tutan yok). */
        var tam = false
            private set

        fun puan(k: SamileKitabi): Int {
            var toplam = 0
            tam = true
            for (w in kelimeler) {
                val turkce = !w.arapca && w.metin.length >= 2 && k.turkceKelimeler.any { t -> t.startsWith(w.metin) || (t.length >= 5 && w.metin.endsWith('l') && t == w.metin.dropLast(1)) }
                val ad = eslesme(w, k.adKelimeleri)
                val muellif = eslesme(w, k.muellifKelimeleri)
                val p = maxOf(if (turkce) 7 else 0, if (ad > 0) 3 * (ad + 1) / 2 else 0, muellif)
                if (p == 0) return -1
                if (!turkce && ad < 2 && muellif < 2) tam = false
                toplam += p
            }
            return toplam * 2 + (if (k.turkceAd != null) 7 else 0)
        }

        /** 3: tam kelime, 2: iki kelime birleşik, 1: ön ek, 0: yok. */
        private fun eslesme(w: Kelime, l: List<String>): Int {
            var iyi = 0
            for ((i, a) in l.withIndex()) {
                val p = if (w.arapca) (if (a == w.metin) 3 else if (a.startsWith(w.metin)) 1 else 0)
                else w.latin.maxOf { HarfEsleme.esle(a, it) }
                if (p == 3) return 3
                if (p > iyi) iyi = p
                // "Nureddin", "Abdulkadir": Arapçada iki kelimedir.
                if (!w.arapca && iyi < 2 && w.metin.length >= 6 && i + 1 < l.size && a.length <= 5 && w.latin.any { HarfEsleme.esle(a + l[i + 1], it) == 3 || HarfEsleme.esle(a + "ل" + l[i + 1], it) == 3 }) iyi = 2
            }
            return iyi
        }

        private companion object {
            val ATLA = setOf("el", "ul", "l", "u", "i", "fi", "li", "ve", "s", "n", "t", "d", "r", "yi", "yı", "il")
        }
    }

    companion object {
        /** Listenin çıkarıldığı arşiv sürümü; bağlantılar bu sürüme gider, sonradan değişmez. */
        const val SURUM = "07554bee488a12955dd5231d08487ae7ce767d1e"
        private const val KOK = "https://huggingface.co/datasets/AuthenticIlm/Shamela4_Full_DB/resolve/$SURUM/"
        /** Kitabın kütüphanedeki kaynak adı: hangi kitabın eklendiği buradan bilinir. */
        const val KAYNAK = "Şamile "

        fun kaynakAdi(no: Int) = KAYNAK + no
        fun kaynakNo(ad: String?): Int? = ad?.takeIf { it.startsWith(KAYNAK) }?.removePrefix(KAYNAK)?.toIntOrNull()

        /** Tarayıcının indireceği adres. */
        fun adres(k: SamileKitabi): String =
            KOK + k.yol.split('/').joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") } + "?download=true"

        fun oku(girdi: InputStream): SamileListesi = SamileListesi(
            girdi.bufferedReader(Charsets.UTF_8).useLines { satirlar ->
                satirlar.filter { it.isNotEmpty() }.map { s ->
                    val a = s.split('\t')
                    require(a.size == 11) { "liste satırı: ${a.size}" }
                    SamileKitabi(
                        a[0].toInt(), a[1].toInt(), a[2], a[3].ifEmpty { null }, a[4].ifEmpty { null }, a[5].toInt(), a[6].toInt(), a[7].toInt(), a[8].toInt(),
                        a[9].ifEmpty { null }, a[10].split('¦').filter { it.isNotEmpty() },
                    )
                }.toList()
            },
        )

        val DALLAR: Map<Int, Dal> = listOf(
            Dal("العقيدة", "Akaid", "cat-05"), Dal("الفرق-والردود", "Fırkalar", "cat-05-05"), Dal("التفسير", "Tefsir", "cat-02"),
            Dal("علوم-القرآن-وأصول-التفسير", "Kur’an ilimleri", "cat-01-03"), Dal("التجويد-والقراءات", "Kıraat ve tecvid", "cat-01-04"),
            Dal("كتب-السنة", "Hadis", "cat-03"), Dal("شروح-الحديث", "Hadis şerhleri", "cat-03-03"), Dal("التخريج-والأطراف", "Tahric", "cat-03"),
            Dal("العلل-والسؤلات-الحديثية", "Hadis illetleri", "cat-03-05"), Dal("علوم-الحديث", "Hadis usulü", "cat-03-05"),
            Dal("أصول-الفقه", "Fıkıh usulü", "cat-04"), Dal("علوم-الفقه-والقواعد-الفقهية", "Fıkıh kaideleri", "cat-04"), Dal("المنطق", "Mantık", "cat-09-04"),
            Dal("الفقه-الحنفي", "Hanefî fıkhı", "cat-04-01"), Dal("الفقه-المالكي", "Mâlikî fıkhı", "cat-04-03"), Dal("الفقه-الشافعي", "Şâfiî fıkhı", "cat-04-02"),
            Dal("الفقه-الحنبلي", "Hanbelî fıkhı", "cat-04-04"), Dal("الفقه-العام", "Genel fıkıh", "cat-04"), Dal("مسائل-فقهية", "Fıkıh meseleleri", "cat-04"),
            Dal("السياسة-الشرعية-والقضاء", "Siyaset ve kaza", "cat-04"), Dal("الفرائض-والوصايا", "Ferâiz", "cat-04"), Dal("الفتاوى", "Fetva", "cat-04-06"),
            Dal("الرقائق-والآداب-والأذكار", "Zühd, âdâb, zikir", "cat-08"), Dal("السيرة-النبوية", "Siyer", "cat-06-01"), Dal("التاريخ", "Tarih", "cat-07"),
            Dal("التراجم-والطبقات", "Biyografi", "cat-11"), Dal("الأنساب", "Nesepler", "cat-11"), Dal("البلدان-والرحلات", "Seyahat, coğrafya", "cat-07"),
            Dal("كتب-اللغة", "Arap dili", "cat-09"), Dal("الغريب-والمعاجم", "Sözlük", "cat-10-01"), Dal("النحو-والصرف", "Nahiv ve sarf", "cat-09"),
            Dal("الأدب", "Edebiyat", "cat-09-05"), Dal("العروض-والقوافي", "Aruz", "cat-09-05"), Dal("الشعر-ودواوينه", "Şiir", "cat-09-05"), Dal("البلاغة", "Belâgat", "cat-09-03"),
            Dal("الجوامع", "Külliyat ve dergi", "cat-12"), Dal("فهارس-الكتب-والأدلة", "Fihristler", "cat-12"), Dal("الطب", "Tıp", "cat-12"),
            Dal("كتب-عامة", "Genel", "cat-12"), Dal("علوم-أخرى", "Diğer ilimler", "cat-12"),
        ).mapIndexed { i, d -> i + 1 to d }.toMap()
    }
}
