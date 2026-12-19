package tr.mehaz.app.mim

import tr.mehaz.app.core.database.MiniJson

/**
 * Arama ölçümü (1.24.1, K67): kullanıcının soruları ve beklenen kitap/sayfaları; her soru üç yöntemle aranır
 * (1.24.0, yeni sıralama, yeni + sözlük) ve doğru pasajın kaçıncı geldiği, Arapça pasaj ve ilk kayıp noktası
 * gösterilir. Saf mantık (Android'den bağımsız); arama ve ekran [AramaOlcumuIsi] ve Ayarlar'da.
 *
 * Sorular cihazda saklanır (kullanıcının girdiği set; depoya girmez). Sonuçlar saklanmaz.
 */
object AramaOlcumu {
    /** Beklenen yer: kitap kimliği ve sayfa numaraları (kitaptaki sayfa no; okuyucunun gösterdiği). */
    data class Beklenen(val kitap: String, val sayfalar: Set<Int>)

    /** Ölçüm sorusu; [beklenen] boşsa kontrol sorusudur (cevabı kütüphanede yok: kart seçilmemeli). */
    data class Soru(val soru: String, val beklenen: List<Beklenen>)

    enum class Yontem(val ad: String, val yeni: Boolean, val sozluk: Boolean) {
        /** K65 sıralaması (1.24.0'ın arama yolu; 1.24.1'deki "… nedir" düzeltmesi bunda da geçerli). */
        ESKI("Eski sıralama", false, false),
        YENI("Yeni sıralama", true, false),
        SOZLUK("Yeni + sözlük", true, true),
    }

    /**
     * Bir sorunun bir yöntemdeki sonucu. [sira]: beklenen yerdeki ilk kartın sırası (1'den; seçilenler önce, sonra
     * "Diğer"); yoksa null. [secilen]: seçilen (numaralı) kart sayısı; [arapca]: seçilenlerde Arapça kart; [adayda]:
     * beklenen yer aday listesinde var mı; [iz]: arama izi (kısa); [sureMs]: süre.
     */
    data class Sonuc(
        val sira: Int?,
        val secilen: Int,
        val arapca: Int,
        val adayda: Boolean,
        val iz: String = "",
        val sureMs: Long = 0,
        val hata: String? = null,
    ) {
        val ilkBeste: Boolean get() = sira != null && sira <= ILK

        /** İlk kayıp noktası (ekranda): beklenen yer hiç aday olmadıysa arama/eşik/kapı, aday olup gerideyse sıralama. */
        fun kayip(kontrol: Boolean): String = when {
            hata != null -> "Hata: $hata"
            kontrol -> if (secilen == 0) "Kontrol: kart seçilmedi (doğru)." else "Kontrol: $secilen kart seçildi (0 beklenirdi)."
            ilkBeste -> "İlk $ILK içinde ($sira. sırada)."
            adayda && sira != null -> "Adaylarda var ama sıralamada geride ($sira. sırada)."
            else -> "Aday listesinde yok: arama, eşik ya da kanıt kapısında kaldı."
        }
    }

    const val ILK = 5

    /** "10", "111-112", "73, 75" → sayfalar; anlaşılmazsa null. En çok 50 sayfa. */
    fun sayfalar(yazi: String): Set<Int>? {
        val s = HashSet<Int>()
        for (p in yazi.split(',', ';', ' ').map { it.trim() }.filter { it.isNotEmpty() }) {
            val ar = p.split('-', '–')
            if (ar.size == 2) {
                val a = ar[0].trim().toIntOrNull() ?: return null
                val b = ar[1].trim().toIntOrNull() ?: return null
                if (a < 1 || b < a || b - a > 50) return null
                s += a..b
            } else {
                s += p.toIntOrNull()?.takeIf { it >= 1 } ?: return null
            }
        }
        return s.takeIf { it.isNotEmpty() && it.size <= 50 }
    }

    fun sayfaYazisi(s: Set<Int>): String {
        val l = s.sorted()
        val parca = ArrayList<String>()
        var i = 0
        while (i < l.size) {
            var j = i
            while (j + 1 < l.size && l[j + 1] == l[j] + 1) j++
            parca += if (j > i) "${l[i]}–${l[j]}" else "${l[i]}"
            i = j + 1
        }
        return parca.joinToString(", ")
    }

    /** [sirali]: sıralamanın çıktısı (seçilenler numara sırasıyla, sonra elenenler); [adaylar]: sıralamaya giren adaylar. */
    fun degerlendir(s: Soru, sirali: List<Tahkik.Kaynak>, adaylar: List<Tahkik.Kaynak>, iz: String = "", sureMs: Long = 0): Sonuc {
        fun uyar(k: Tahkik.Kaynak) = s.beklenen.any { b -> b.kitap == k.kitap && k.sayfaNo in b.sayfalar }
        val duz = sirali.filterNot { it.elendi }.sortedBy { it.no } + sirali.filter { it.elendi }
        val i = duz.indexOfFirst { uyar(it) }
        return Sonuc(
            sira = if (i >= 0) i + 1 else null,
            secilen = sirali.count { !it.elendi },
            arapca = sirali.count { !it.elendi && it.arapcaKaynak },
            adayda = adaylar.any { uyar(it) },
            iz = iz,
            sureMs = sureMs,
        )
    }

    /** Yöntemin özeti: beklenenli sorularda ilk 5'te bulunan, Arapça kart gelen soru sayısı ve kontrol doğruları. */
    data class Ozet(val ilkBes: Int, val beklenenli: Int, val arapcaGelen: Int, val kontrolDogru: Int, val kontrol: Int)

    fun ozet(sorular: List<Soru>, sonuclar: List<Sonuc?>): Ozet {
        var ilk = 0; var bek = 0; var ar = 0; var kd = 0; var k = 0
        for ((i, s) in sorular.withIndex()) {
            val r = sonuclar.getOrNull(i) ?: continue
            if (r.hata != null) continue
            if (s.beklenen.isEmpty()) { k++; if (r.secilen == 0) kd++ } else { bek++; if (r.ilkBeste) ilk++ }
            if (r.arapca > 0) ar++
        }
        return Ozet(ilk, bek, ar, kd, k)
    }

    /**
     * En iyi yöntem: önce ilk 5'te bulunan çok olan, eşitse kontrol doğrusu çok olan, eşitse Arapça kart gelen çok
     * olan; yine eşitse daha eski (az değişiklik) yöntem. Hiç ölçülmemişse null.
     */
    fun enIyi(ozetler: Map<Yontem, Ozet>): Yontem? =
        ozetler.entries.sortedWith(
            compareByDescending<Map.Entry<Yontem, Ozet>> { it.value.ilkBes }
                .thenByDescending { it.value.kontrolDogru }
                .thenByDescending { it.value.arapcaGelen }
                .thenBy { it.key.ordinal },
        ).firstOrNull()?.key

    fun yaz(l: List<Soru>): String = MiniJson.yaz(
        l.map { s ->
            mapOf(
                "soru" to s.soru,
                "beklenen" to s.beklenen.map { b -> mapOf("kitap" to b.kitap, "sayfalar" to b.sayfalar.sorted().map { it.toDouble() }) },
            )
        },
    )

    fun oku(json: String?): List<Soru> {
        if (json.isNullOrBlank()) return emptyList()
        val l = runCatching { MiniJson.oku(json) as? List<*> }.getOrNull() ?: return emptyList()
        return l.mapNotNull { o ->
            val m = o as? Map<*, *> ?: return@mapNotNull null
            val soru = (m["soru"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val bek = (m["beklenen"] as? List<*>).orEmpty().mapNotNull { b ->
                val bm = b as? Map<*, *> ?: return@mapNotNull null
                val kitap = bm["kitap"] as? String ?: return@mapNotNull null
                val sayfa = (bm["sayfalar"] as? List<*>).orEmpty().mapNotNull { (it as? Double)?.toInt() }.toSet()
                if (sayfa.isEmpty()) null else Beklenen(kitap, sayfa)
            }
            Soru(soru, bek)
        }
    }
}
