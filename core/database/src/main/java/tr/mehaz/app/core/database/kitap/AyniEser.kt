package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Aynı eserin Arapçası ve Türkçesi (4.2.0, K104). Kullanıcı kitabın bilgilerinde seçtiyse o geçerlidir; seçmediyse adlardan bulunur:
 * Türkçe addaki her kelime Arapça adda (ya da müellifte) harf harf karşılık bulmalıdır ([HarfEsleme]; sözlük yoktur).
 */
object AyniEser {
    /** Eserin adından sayılmayan kelimeler. */
    private val ATLA = setOf(
        "el", "ul", "l", "u", "i", "fi", "li", "ve", "s", "n", "t", "d", "r", "yi", "il", "es", "et", "en", "er", "ed", "ez", "imam", "hz",
        "tercume", "tercumesi", "terceme", "tercemesi", "ceviri", "cevirisi", "turkce", "turkcesi", "meal", "meali", "arapca", "metin", "metni", "cilt", "tam", "kitabi", "kitabu", "kitabut", "kitab", "kitap",
    )
    /** Eserin kendisi değil, üzerine yazılan kitap. */
    private val UZERINE_TR = listOf("serh", "suruh", "hasiye", "ihtisar", "talik", "tehzib", "izah", "acikla", "tahric", "zevaid", "nazm")
    private val UZERINE_AR = setOf("شرح", "حاشيه", "تعليق", "تهذيب", "تخريج", "زوايد", "شروح", "حواشي", "اختصار", "نظم")
    /** Arapça adın başında, eserin adından önce gelebilen kelimeler. */
    private val BAS_AR = setOf("كتاب", "متن", "مختصر", "تفسير", "امام")
    private val SAYI = Regex("[0-9]+")

    private fun kelimeler(s: String) = AramaNormu.normallestir(s.replace('\'', ' ').replace('’', ' ').replace('-', ' ')).split(' ').filter { it.isNotEmpty() && !SAYI.matches(it) }
    private fun arapcaMi(s: String) = s.any(BelgeMetni::arapcaHarf)

    /** Karşılaştırmaya hazır kitap. */
    class Eser(val kitap: KitapKaydi) {
        internal val latin = listOfNotNull(kitap.baslik, kitap.arapcaBaslik).firstOrNull { !arapcaMi(it) }?.let(::kelimeler).orEmpty()
        internal val latinAd = latin.filter { it !in ATLA && it.length > 1 }.map(HarfEsleme::bicimler)
        internal val arapca = listOfNotNull(kitap.arapcaBaslik, kitap.baslik).firstOrNull(::arapcaMi)?.substringBefore(" - ")?.let(SamileKitabi::kelimeler).orEmpty()
        /** Eserin adı bunlardan biriyle başlar ("kitap", "tefsir" gibi öndeki kelimeden sonraki de sayılır). */
        internal val ilkler = (arapca.take(1) + arapca.dropWhile { it in BAS_AR }.take(1)).distinct()
        internal val latinMuellif = kitap.muellif?.takeUnless(::arapcaMi)?.let(::kelimeler).orEmpty().filter { it.length >= 4 && it !in ATLA }.map(HarfEsleme::bicimler)
        internal val arapcaMuellif = kitap.muellif?.takeIf(::arapcaMi)?.let(SamileKitabi::kelimeler).orEmpty()
        internal val uzerine = latin.any { w -> UZERINE_TR.any(w::startsWith) } || arapca.firstOrNull() in UZERINE_AR
        internal val muhtasar = latin.any { it.startsWith("muhtasar") } || "مختصر" in arapca
    }

    private fun bul(w: List<String>, l: List<String>) = l.any { a -> a.length >= 3 && w.any { HarfEsleme.esle(a, it) >= 2 } }

    /** Adlardan: [tr] Türkçe, [ar] Arapça kitap aynı eser mi. */
    fun adlardan(tr: Eser, ar: Eser): Boolean {
        if (tr.kitap.dil != "tr" || ar.kitap.dil != "ar" || tr.uzerine != ar.uzerine || tr.latinAd.isEmpty()) return false
        val muellifTutar = if (tr.latinMuellif.isEmpty() || (ar.arapcaMuellif.isEmpty() && ar.latinMuellif.isEmpty())) null
        else tr.latinMuellif.any { w -> bul(w, ar.arapcaMuellif) || ar.latinMuellif.any { m -> m.any { it in w } } }
        if (muellifTutar == false) return false
        var ad = 0
        for (w in tr.latinAd) {
            if (bul(w, ar.arapca) || ar.latinAd.any { a -> a.any { it in w } }) ad++
            else if (!bul(w, ar.arapcaMuellif)) return false
        }
        // Eser üzerine yazılan kitapların adında da eserin adı geçer ("... في صحيح مسلم"): Arapça ad eserin adıyla başlamalıdır.
        if (ar.ilkler.isNotEmpty() && tr.latinAd.none { bul(it, ar.ilkler) }) return false
        // "Kudûrî", "Muhtasaru'l-Kudûrî"dir ama "Minhâc", Minhâc'ın muhtasarı değildir: adında müellifi geçmelidir.
        if (tr.muhtasar != ar.muhtasar && tr.latinAd.none { w -> bul(w, ar.arapcaMuellif) || tr.latinMuellif.any { m -> m.any { it in w } } }) return false
        // Tek kelimelik ad ("Hidâye") birçok eserde geçer; müellif de tutmalıdır.
        return ad >= 2 || ad == 1 && muellifTutar == true
    }

    /** [kitap] için uygulamanın kendi bulduğu öbür dildeki kitap. */
    fun oneri(kitap: KitapKaydi, digerleri: List<KitapKaydi>): KitapKaydi? {
        if (kitap.kurtce) return null
        val e = Eser(kitap)
        return digerleri.firstOrNull { d -> d.dil != kitap.dil && !d.kurtce && d.id != kitap.id && Eser(d).let { if (kitap.dil == "tr") adlardan(e, it) else adlardan(it, e) } }
    }

    /** Aynı eser olan kitaplar: kitap → kümesinin adı. Eşi olmayan kitap yoktur. Büyük kütüphanede saniyeler sürebilir; arka planda çağrılır. */
    fun kumeler(kitaplar: List<KitapKaydi>): Map<String, String> {
        val ust = HashMap<String, String>()
        fun bas(id: String): String { var x = id; while (ust.getOrDefault(x, x) != x) x = ust.getValue(x); return x }
        fun bagla(a: String, b: String) { val (x, y) = bas(a) to bas(b); if (x != y) ust[x] = y }
        val kayit = kitaplar.associateBy { it.id }
        // Öbür kitapta "Yok" denmişse bağ kalkar.
        for (k in kitaplar) k.ayniEser?.let { es -> if ((kayit[es] ?: return@let).ayniEser != "") bagla(k.id, es) }
        // Seçilmemiş kitaplar adlarından; Arapçalar adın ilk kelimesine göre toplanır, tutmayan ada hiç bakılmaz.
        val bos = kitaplar.filter { it.ayniEser == null && !it.kurtce }
        val arapca = bos.filter { it.dil == "ar" }.map(::Eser)
        val ilkler = arapca.groupBy { it.ilkler }
        for (t in bos.filter { it.dil == "tr" }.map(::Eser)) for ((w, l) in ilkler) {
            if (w.isNotEmpty() && t.latinAd.none { bul(it, w) }) continue
            for (a in l) if (adlardan(t, a)) bagla(t.kitap.id, a.kitap.id)
        }
        val kume = HashMap<String, String>()
        for (id in ust.keys.toList() + ust.values.toList()) kume[id] = bas(id)
        return kume
    }

    /** Aynı kümedeki kitapları ilkinin yerinde peş peşe getirir, önce Arapçası; gerisinin sırası değişmez. */
    fun <T> yanYana(l: List<T>, kumeler: Map<String, String>, kitap: (T) -> KitapKaydi): List<T> {
        if (kumeler.isEmpty()) return l
        val yer = HashMap<String, Int>()
        l.forEachIndexed { i, x -> yer.putIfAbsent(kumeler[kitap(x).id] ?: kitap(x).id, i) }
        return l.sortedWith(compareBy({ yer.getValue(kumeler[kitap(it).id] ?: kitap(it).id) }, { if (kitap(it).dil == "ar") 0 else 1 }))
    }
}
