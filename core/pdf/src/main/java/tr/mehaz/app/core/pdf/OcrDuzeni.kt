package tr.mehaz.app.core.pdf

import kotlin.math.max
import kotlin.math.min

/**
 * OCR motorunun verdiği bir satır (Paket B, K75). Koordinatlar görüntü pikselidir, y aşağı doğru artar.
 * [guven] motorun 0–100 güven puanı (satırdaki kelimelerin ortalaması), [paragrafBasi] motor yeni paragraf dedi.
 */
data class OcrSatiri(
    val metin: String,
    val guven: Float,
    val sol: Int,
    val ust: Int,
    val sag: Int,
    val alt: Int,
    val paragrafBasi: Boolean = false,
) {
    val yukseklik get() = alt - ust
}

/**
 * OCR satırlarını kitap satırına çevirir (Paket B). Motora, dile ya da belirli bir kitaba bağlı ayar yoktur; her
 * karar sayfanın kendi satırlarından ölçülür:
 *
 * - Gövde satır yüksekliği: harfli ve güvenli satırların harf ağırlıklı ortancası.
 * - Hareke gürültüsü: harekeli Arapçada motor harekeleri bazen ayrı, kısa boylu ve düşük güvenli "satır" sanır
 *   (`سم >< م2 ...`). Gövdenin yarısından kısa olup ya güveni düşük ya da daha boylu bir satıra yapışık duran satır
 *   atılır. Harfi olmayan satır ve güveni çok düşük satır da atılır.
 * - Başlık: gövdeden belirgin boylu, kısa ve tek başına duran satır.
 * - Paragraf başı: motorun paragraf işareti ya da tipik satır aralığının belirgin üstündeki boşluk.
 *
 * Sonuç metni hiçbir zaman doğrulanmış sayılmaz; sayfa "OCR – kontrol edilmedi" etiketini taşır.
 */
object OcrDuzeni {

    /** Düzenlenmiş sayfa: satırlar ve harf ağırlıklı ortalama güven (0–100; satır yoksa 0). */
    data class Sayfa(val satirlar: List<PdfCozucu.PdfSatiri>, val guven: Int, val atilanSatir: Int) {
        val harf get() = satirlar.sumOf { s -> s.metin.count { it.isLetter() } }
    }

    private const val EN_DUSUK_GUVEN = 25f
    private const val GUVENLI = 50f

    fun duzenle(ham: List<OcrSatiri>): Sayfa {
        val adaylar = ham.map { it.copy(metin = temizle(it.metin)) }.filter { s -> s.metin.any { it.isLetter() } && s.yukseklik > 0 }
        if (adaylar.isEmpty()) return Sayfa(emptyList(), 0, ham.size)
        val govde = govdeYuksekligi(adaylar)
        val kalan = adaylar.filter { s ->
            if (s.guven < EN_DUSUK_GUVEN) return@filter false
            if (s.yukseklik >= govde * 0.5f) return@filter true
            // Kısa boylu satır: hareke ya da leke. Ancak güveni yüksek ve tek başına duruyorsa (dipnot, küçük
            // puntolu not) kalır.
            val yapisik = adaylar.any { o ->
                o !== s && o.yukseklik >= govde * 0.8f && dikeyMesafe(s, o) < govde * 0.6f && yataydaOrtusur(s, o)
            }
            !yapisik && s.guven >= 65f
        }
        // Sıra motorun okuma sırasıdır (blok blok: sütunlar, metin–hâşiye). Yalnız üst kenara göre dizmek iki sütunlu
        // sayfada satırları iç içe geçirirdi (denetçi, K75). Yeni blok motorun paragraf işaretiyle başlar.
        val araliklar = kalan.zipWithNext { a, b -> b.ust - a.ust }.filter { it > 0 }.sorted()
        val tipik = if (araliklar.isEmpty()) govde * 1.5f else araliklar[araliklar.size / 2].toFloat()
        val satirlar = kalan.mapIndexed { i, s ->
            val once = kalan.getOrNull(i - 1)
            val aralik = if (once == null) 0f else (s.ust - once.ust).toFloat()
            val paragraf = i == 0 || s.paragrafBasi || aralik > tipik * 1.6f
            val sonraki = kalan.getOrNull(i + 1)
            val tekBasina = paragraf && (sonraki == null || sonraki.paragrafBasi || (sonraki.ust - s.ust) > tipik * 1.6f)
            val baslik = s.yukseklik >= govde * 1.3f && s.metin.length in 2..90 && tekBasina
            PdfCozucu.PdfSatiri(s.metin, baslik, paragraf)
        }
        val harf = kalan.sumOf { s -> s.metin.count { it.isLetter() } }
        val guven = if (harf == 0) 0 else Math.round(kalan.sumOf { s -> s.guven.toDouble() * s.metin.count { it.isLetter() } } / harf).toInt()
        return Sayfa(satirlar, guven.coerceIn(0, 100), ham.size - kalan.size)
    }

    /**
     * OCR dili: örnek sayfaların metnindeki harf yazısına göre. Arapça harf payı küçükse yalnız Türkçe (daha hızlı ve
     * Latin harflerde daha isabetli), Latin payı küçükse yalnız Arapça, ikisi de varsa ikisi birlikte.
     */
    fun dilSec(ornek: String): String {
        var arap = 0
        var latin = 0
        var i = 0
        while (i < ornek.length) {
            val c = ornek.codePointAt(i)
            i += Character.charCount(c)
            if (Yazi.arapHarfMi(c)) arap++ else if (Yazi.latinHarfMi(c)) latin++
        }
        val toplam = arap + latin
        if (toplam == 0) return TURKCE_ARAPCA
        return when {
            arap.toDouble() / toplam < 0.03 -> TURKCE
            latin.toDouble() / toplam < 0.03 -> ARAPCA
            else -> TURKCE_ARAPCA
        }
    }

    const val TURKCE = "tur"
    const val ARAPCA = "ara"
    const val TURKCE_ARAPCA = "tur+ara"

    /** Motor çıktısının son hali: yön işaretleri ve görünmez karakterler atılır, sunum biçimleri katlanır, NFC. */
    fun temizle(s: String): String = Yazi.sonHal(s.replace('\n', ' ').replace('\t', ' '))

    private fun govdeYuksekligi(l: List<OcrSatiri>): Float {
        val guvenli = l.filter { it.guven >= GUVENLI && it.metin.count { c -> c.isLetter() } >= 3 }.ifEmpty { l }
        val agirlikli = guvenli.flatMap { s -> List(min(max(s.metin.count { it.isLetter() }, 1), 200)) { s.yukseklik } }.sorted()
        return agirlikli[agirlikli.size / 2].toFloat()
    }

    /** İki satır kutusu arasındaki dikey boşluk (örtüşüyorsa 0). */
    private fun dikeyMesafe(a: OcrSatiri, b: OcrSatiri): Float = max(0, max(a.ust, b.ust) - min(a.alt, b.alt)).toFloat()

    private fun yataydaOrtusur(a: OcrSatiri, b: OcrSatiri): Boolean = min(a.sag, b.sag) - max(a.sol, b.sol) > 0
}
