package tr.mehaz.app.core.database.kitap

/**
 * Kitabın basılı fihristinden İçindekiler (3.0.0, K76). PDF'in yer imi yoksa, kitabın sonundaki (ya da başındaki)
 * "başlık …… sayfa" satırları okunur ve basılı sayfa numarası PDF sayfasına çevrilir. Uydurma yok: başlık metni
 * fihristteki satırın kendisidir; sayfası bulunamayan satır alınmaz.
 *
 * Sayfa eşleme sırası: (1) PDF'in sayfa etiketleri (basılı numara) varsa onlarla; (2) yoksa ilk satırların başlık
 * metni kitabın sayfalarında aranır ve en çok tutan sabit kayma (PDF sırası − basılı numara) seçilir. İkisi de
 * tutmazsa boş liste döner (çağıran sezilen başlıklara düşer).
 */
object Fihrist {
    /** Fihrist sayfası sayılmak için sayfada en az bu kadar "başlık … sayı" satırı. */
    private const val EN_AZ_SATIR = 6
    /** En az bu kadar satır sayfasıyla eşlenmezse fihrist kullanılmaz. */
    private const val EN_AZ_KAYIT = 5
    private const val EN_COK_KAYIT = 3000

    /**
     * "başlık [nokta/tire/boşluk dizisi] sayı". Başta sayı olan satır alınmaz: dipnotlar "(1) …" diye başlar ve
     * fihrist sanılırdı.
     */
    private val SONDA_SAYI = Regex("^(.{2,140}?)[\\s.·…_\\-–—ـ]*\\(?([0-9٠-٩۰-۹]{1,4})\\)?$")
    /** Dipnot satırı: "(1) …", "1- …", "[1] …". */
    private val DIPNOT_BASI = Regex("^[(\\[]?[0-9٠-٩۰-۹]{1,3}[)\\]]?\\s*[-.]?\\s")
    private val FIHRIST_BASLIGI = Regex("(?:fihrist|içindekiler|icindekiler|فهرس|المحتويات|الفهرس)", RegexOption.IGNORE_CASE)

    internal data class Kayit(val baslik: String, val basili: Int)

    /**
     * [sayfalar]: her PDF sayfasının satırları (sayfa 1'den). [etiketler]: varsa her sayfanın basılı sayfa etiketi.
     * Döner: İçindekiler satırları (PDF sayfa numarasıyla), sayfa sırasında; bulunamazsa boş.
     */
    fun coz(sayfalar: List<List<String>>, etiketler: List<String>?): List<IcindekilerSatiri> {
        if (sayfalar.size < 8) return emptyList()
        val kayitlar = kayitlar(sayfalar)
        if (kayitlar.size < EN_AZ_KAYIT) return emptyList()
        val etiketHaritasi = etiketler?.takeIf { it.size == sayfalar.size }?.let { e ->
            HashMap<Int, Int>().also { h -> e.forEachIndexed { i, t -> sayi(t.trim())?.let { n -> h.putIfAbsent(n, i + 1) } } }
        }
        val etiketle = etiketHaritasi != null && etiketHaritasi.size >= sayfalar.size / 2
        val kaymaDegeri = if (etiketle) 0 else (kayma(kayitlar, sayfalar) ?: return emptyList())
        fun esle(n: Int): Int? = if (etiketle) etiketHaritasi!![n] else (n + kaymaDegeri).takeIf { it in 1..sayfalar.size }
        val sonuc = ArrayList<IcindekilerSatiri>()
        for (k in kayitlar) {
            val sayfa = esle(k.basili) ?: continue
            sonuc += IcindekilerSatiri(BelgeMetni.baslikDuzeyi(k.baslik), k.baslik, sayfa)
            if (sonuc.size >= EN_COK_KAYIT) break
        }
        if (sonuc.size < EN_AZ_KAYIT) return emptyList()
        return sonuc.sortedBy { it.sayfaNo }
    }

    /** Fihrist sayfalarının satırları: art arda gelen fihrist sayfaları, kitabın ilk %15'inde ya da son %30'unda. */
    internal fun kayitlar(sayfalar: List<List<String>>): List<Kayit> {
        val n = sayfalar.size
        val adaylar = sayfalar.indices.filter { i -> i < maxOf(3, n * 15 / 100) || i >= n - maxOf(5, n * 30 / 100) }
        // Fihrist sayfası: en az 6 kayıt, satırların yarısından çoğu kayıt ve sayfa numaraları çoğunlukla artan.
        val fihristSayfasi = adaylar.filter { i ->
            val k = sayfaKayitlari(sayfalar[i])
            val dolu = sayfalar[i].count { it.isNotBlank() }
            k.size >= EN_AZ_SATIR && k.size * 2 > dolu && artan(k)
        }.toSet()
        if (fihristSayfasi.isEmpty()) return emptyList()
        // En uzun ardışık fihrist dizisi (araya bir boş/başlık sayfası girebilir).
        var enIyi = emptyList<Int>()
        var dizi = ArrayList<Int>()
        for (i in fihristSayfasi.sorted()) {
            if (dizi.isNotEmpty() && i - dizi.last() > 2) {
                if (dizi.size > enIyi.size) enIyi = dizi
                dizi = ArrayList()
            }
            dizi += i
        }
        if (dizi.size > enIyi.size) enIyi = dizi
        return enIyi.flatMap { sayfaKayitlari(sayfalar[it]) }
    }

    /** Ardışık kayıtların en az %70'inde sayfa numarası azalmıyor. */
    private fun artan(k: List<Kayit>): Boolean {
        if (k.size < 2) return false
        val iyi = (1 until k.size).count { k[it].basili >= k[it - 1].basili }
        return iyi * 10 >= (k.size - 1) * 7
    }

    private fun sayfaKayitlari(satirlar: List<String>): List<Kayit> {
        val r = ArrayList<Kayit>()
        for (ham in satirlar) {
            val s = ham.replace("\u0001", "").replace("\u0002", "").trim()
            if (s.length < 3 || DIPNOT_BASI.containsMatchIn(s)) continue
            val m = SONDA_SAYI.matchEntire(s) ?: continue
            val baslik = m.groupValues[1]
            val no = m.groupValues[2]
            val t = baslik.trim().trimEnd('.', '·', '…', '_', '-', 'ـ', ' ').trim()
            val harf = t.count { it.isLetter() }
            val sayfa = sayi(no) ?: continue
            if (harf < 2 || sayfa < 1 || FIHRIST_BASLIGI.matches(t)) continue
            r += Kayit(t.take(200), sayfa)
        }
        return r
    }

    /**
     * Sabit kayma: ilk 25 kaydın başlığı (harekesiz, normalize) kitapta basılı sayfa + kayma'da geçiyor mu?
     * −60..+60 arası denenir; en az 3 ve kayıtların en az %30'u tutmalı.
     */
    internal fun kayma(kayitlar: List<Kayit>, sayfalar: List<List<String>>): Int? {
        val normSayfa = HashMap<Int, String>()
        fun sayfaMetni(i: Int): String = normSayfa.getOrPut(i) { norm(sayfalar[i - 1].joinToString(" ")) }
        val ornek = kayitlar.filter { norm(it.baslik).length >= 4 }.take(25)
        if (ornek.size < 3) return null
        var enIyi: Int? = null
        var enIyiSayi = 0
        for (k in -60..60) {
            var tutan = 0
            for (o in ornek) {
                val i = o.basili + k
                if (i < 1 || i > sayfalar.size) continue
                val b = norm(o.baslik).take(40)
                if (b in sayfaMetni(i)) tutan++
            }
            if (tutan > enIyiSayi) { enIyiSayi = tutan; enIyi = k }
        }
        return enIyi.takeIf { enIyiSayi >= 3 && enIyiSayi * 10 >= ornek.size * 3 }
    }

    private fun norm(s: String): String = tr.mehaz.app.core.database.arama.AramaNormu.normallestir(s)

    private fun sayi(s: String): Int? {
        if (s.isEmpty() || s.length > 5) return null
        var n = 0
        for (c in s) {
            val d = when (c) {
                in '0'..'9' -> c - '0'
                in '٠'..'٩' -> c - '٠'
                in '۰'..'۹' -> c - '۰'
                else -> return null
            }
            n = n * 10 + d
        }
        return n
    }
}
