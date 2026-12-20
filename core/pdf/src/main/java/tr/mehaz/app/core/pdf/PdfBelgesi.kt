package tr.mehaz.app.core.pdf

import java.io.Closeable
import java.io.File

/** PDF parola istiyor. */
class PdfParolali : Exception("PDF parolalı")

/** PDF açılamadı (bozuk ya da desteklenmeyen). */
class PdfAcilamadi(mesaj: String) : Exception(mesaj)

/**
 * Bir glif: pdfium'un verdiği ham değerler (PDF koordinatı, nokta; y yukarı doğru artar).
 * [kod] Unicode değeri (eşleme yoksa pdfium'un tahmini), [sira] sayfadaki çizim sırası.
 */
class Glif(
    val kod: Int,
    val sol: Float, val sag: Float, val alt: Float, val ust: Float,
    val x: Float, val y: Float,
    val boyut: Float,
    val aci: Float,
    val kalinlik: Int,
    val uretilmis: Boolean,
    val eslemeHatasi: Boolean,
    val yaziTipi: Int,
    val sira: Int,
    /** Geniş kutu: yatayda çıkış noktasından ilerleme (advance) genişliğine kadar; kelime arası bundan ölçülür. */
    val genisSol: Float = sol,
    val genisSag: Float = sag,
)

/** Bir sayfanın glifleri ve yazı tipi adları ([Glif.yaziTipi] bu listede sıradır; -1 bilinmiyor). */
class HamSayfa(val glifler: List<Glif>, val yaziTipleri: List<String>, val genislik: Float, val yukseklik: Float)

/** Gri tonlu görüntü: [piksel] satır satır, genişlik × yükseklik bayt (0 siyah, 255 beyaz). */
class GriGoruntu(val piksel: ByteArray, val genislik: Int, val yukseklik: Int)

/** PDF yer imi (İçindekiler). [sayfa] 0'dan başlar; -1 hedefsiz. */
data class YerImi(val duzey: Int, val baslik: String, val sayfa: Int)

/**
 * pdfium ile açılmış PDF (Paket A2, K74). pdfium iş parçacığı güvenli olmadığından bütün çağrılar tek kilitle
 * sıralanır. Ağ yok; dosya yalnız okunur.
 */
class PdfBelgesi private constructor(private var tutamac: Long) : Closeable {

    val sayfaSayisi: Int = kilitli { PdfYerel.sayfaSayisi(tutamac) }

    fun sayfa(no: Int): HamSayfa = kilitli {
        val s = PdfYerel.glifler(tutamac, no) ?: return@kilitli HamSayfa(emptyList(), emptyList(), 0f, 0f)
        val v = s[0] as FloatArray
        @Suppress("UNCHECKED_CAST")
        val adlar = (s[1] as Array<String?>).map { it ?: "" }
        val boyut = s[2] as FloatArray
        val n = v.size / ALAN
        val liste = ArrayList<Glif>(n)
        for (i in 0 until n) {
            val o = i * ALAN
            val bayrak = v[o + 10].toInt()
            liste += Glif(
                kod = v[o].toInt(), sol = v[o + 1], sag = v[o + 2], alt = v[o + 3], ust = v[o + 4],
                x = v[o + 5], y = v[o + 6], boyut = v[o + 7], aci = v[o + 8], kalinlik = v[o + 9].toInt(),
                uretilmis = bayrak and 1 != 0, eslemeHatasi = bayrak and 2 != 0, yaziTipi = v[o + 11].toInt(), sira = i,
                genisSol = minOf(v[o + 13], v[o + 14]), genisSag = maxOf(v[o + 13], v[o + 14]),
            )
        }
        HamSayfa(liste, adlar, boyut[0], boyut[1])
    }

    /** Basılı sayfa etiketi ("125", "iv"); yoksa null. */
    fun etiket(no: Int): String? = kilitli { PdfYerel.sayfaEtiketi(tutamac, no)?.trim()?.takeIf { it.isNotEmpty() } }

    fun yerImleri(): List<YerImi> = kilitli {
        val s = PdfYerel.yerImleri(tutamac) ?: return@kilitli emptyList()
        @Suppress("UNCHECKED_CAST")
        val basliklar = s[0] as Array<String?>
        val sayilar = s[1] as IntArray
        basliklar.indices.mapNotNull { i ->
            val b = basliklar[i]?.replace(Regex("\\s+"), " ")?.trim()
            if (b.isNullOrEmpty()) null else YerImi(sayilar[2 * i], b, sayilar[2 * i + 1])
        }
    }

    /** Sayfanın nokta cinsinden boyutu (genişlik, yükseklik); açılamazsa null. */
    fun boyut(no: Int): Pair<Float, Float>? = kilitli { PdfYerel.sayfaBoyutu(tutamac, no)?.let { it[0] to it[1] } }

    /**
     * Sayfa görüntüsü (OCR ve özgün sayfa görünümü için): [olcek] piksel/nokta; [kirp] verilirse yalnız o piksel
     * dikdörtgeni (sol, üst, genişlik, yükseklik; sayfanın sol üst köşesinden). Gri tonlu, satır satır.
     */
    fun goruntu(no: Int, olcek: Float, kirp: IntArray? = null): GriGoruntu? = kilitli {
        val (g, y) = PdfYerel.sayfaBoyutu(tutamac, no)?.let { it[0] to it[1] } ?: return@kilitli null
        val tamG = Math.round(g * olcek)
        val tamY = Math.round(y * olcek)
        val k = kirp ?: intArrayOf(0, 0, tamG, tamY)
        val sol = k[0].coerceIn(0, tamG)
        val ust = k[1].coerceIn(0, tamY)
        val gen = k[2].coerceAtMost(tamG - sol)
        val yuk = k[3].coerceAtMost(tamY - ust)
        if (gen <= 0 || yuk <= 0) return@kilitli null
        PdfYerel.goruntu(tutamac, no, olcek, sol, ust, gen, yuk)?.let { GriGoruntu(it, gen, yuk) }
    }

    override fun close() {
        kilitli {
            if (tutamac != 0L) PdfYerel.kapat(tutamac)
            tutamac = 0L
        }
    }

    companion object {
        private const val ALAN = 15
        private val KILIT = Any()
        private inline fun <T> kilitli(blok: () -> T): T = synchronized(KILIT) { blok() }

        // pdfium FPDF_ERR_*: 1 bilinmiyor, 2 dosya, 3 biçim, 4 parola, 5 güvenlik, 6 sayfa.
        fun ac(dosya: File, parola: String? = null): PdfBelgesi {
            PdfYerel.yukleGerekirse()
            val hata = IntArray(1)
            val t = kilitli { PdfYerel.ac(dosya.absolutePath, parola, hata) }
            if (t == 0L) {
                when (hata[0]) {
                    4 -> throw PdfParolali()
                    2 -> throw PdfAcilamadi("PDF dosyası okunamadı.")
                    5 -> throw PdfAcilamadi("PDF güvenlik ayarı desteklenmiyor.")
                    else -> throw PdfAcilamadi("PDF açılamadı; dosya bozuk ya da desteklenmeyen biçimde olabilir.")
                }
            }
            return PdfBelgesi(t)
        }
    }
}
