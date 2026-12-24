package tr.mehaz.app.core.database.anlam

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Anlam dizini parçalaması (3.1.0, K81): sayfanın aranan metni (SayfaMetni.cikar) [KELIME] kelimelik pencerelere
 * bölünür, pencere [ADIM] kelime kayar. Binlerce kitapta tarama süresi parça sayısıyla arttığı için pencere 3.7.0'da
 * (K94) 40'tan 80 kelimeye çıktı; ince eleme artık Eleyici'nindir. Parça sayfayı aşmaz; gösterilen
 * metin her zaman veritabanındaki kitap metnidir, [Parca.bas]–[Parca.son] oradaki yeridir.
 */
object Parcalayici {
    /** Kurallar değişirse artar; dizin yeni kuşakla yeniden kurulur. 5: 80 kelimelik pencere ve kısa iz (K94). */
    const val SURUM = 5
    const val KELIME = 80
    const val ADIM = 70

    /** [bas], [son]: sayfa metninde karakter aralığı, son hariç. */
    data class Parca(val sira: Int, val bas: Int, val son: Int, val dil: String)

    fun parcala(metin: String): List<Parca> {
        val kelimeler = ArrayList<IntArray>()
        var i = 0
        while (i < metin.length) {
            while (i < metin.length && ayirici(metin[i])) i++
            val b = i
            while (i < metin.length && !ayirici(metin[i])) i++
            if (i > b) kelimeler += intArrayOf(b, i)
        }
        val l = ArrayList<Parca>()
        var k = 0
        while (k < kelimeler.size) {
            val z = minOf(kelimeler.size, k + KELIME)
            val bas = kelimeler[k][0]
            val son = kelimeler[z - 1][1]
            // Yalnız sayı ve işaretten oluşan pencere (boş tablo, süs) aranacak bir şey taşımaz.
            dil(metin, bas, son)?.let { l += Parca(l.size, bas, son, it) }
            if (z == kelimeler.size) break
            k += ADIM
        }
        return l
    }

    private fun ayirici(c: Char) = c.isWhitespace() || c == '\u0001' || c == '\u0002'

    /** Parçada çoğunlukta olan yazı: "ar" ya da "tr"; harf yoksa null. */
    fun dil(metin: String, bas: Int = 0, son: Int = metin.length): String? {
        var ar = 0
        var diger = 0
        for (i in bas until son) {
            val c = metin[i]
            if (!c.isLetter()) continue
            if (Character.UnicodeScript.of(c.code) == Character.UnicodeScript.ARABIC) ar++ else diger++
        }
        return if (ar + diger < 2) null else if (ar > diger) "ar" else "tr"
    }

    /**
     * Modele giden kopya: kalın yazı işaretleri, Arapça hareke, Kur'an işaretleri ve tatvil silinir (K63). Kitabın
     * metni ve aralıklar değişmez. Soruya da uygulanır (dizinle aynı biçim).
     */
    fun modelMetni(metin: String): String {
        val sb = StringBuilder(metin.length)
        for (c in metin) if (c != '\u0001' && c != '\u0002' && !hareke(c)) sb.append(c)
        return sb.toString()
    }

    private fun hareke(c: Char) = c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED' || c == '\u0640'

    /**
     * Okuyucuda parçanın yerini boyamak için normalize ifadeler: her biri en çok [adim] kelime. Uzun tek ifade yerine
     * kısa parçalar, araya dipnot ya da satır girince de yerin bulunmasını sağlar.
     */
    fun boyamaTerimleri(metin: String, adim: Int = 5): List<String> =
        AramaNormu.normallestir(metin).split(' ').filter { it.isNotEmpty() }.chunked(adim)
            .filter { it.size > 1 }.map { it.joinToString(" ") }.filter { it.length <= 200 }.take(20)
}
