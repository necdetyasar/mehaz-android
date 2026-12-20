package tr.mehaz.app.nuqta

import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.nuqta.NuqtaBoyut
import java.io.Closeable
import java.io.File
import java.security.MessageDigest

/** llama.cpp + mtmd köprüsü (mehaz_nuqta.cpp). Aynı anda tek model; çağrılar yerel tarafta kilitlidir. */
internal object NuqtaYerel {
    init { System.loadLibrary("mehaz_nuqta") }
    external fun ac(model: String, mmproj: String, isParcacigi: Int, gorselEnCokBelirtec: Int, arkaUcKlasoru: String): Boolean
    external fun oku(rgb: ByteArray, w: Int, h: Int, istem: String, enCokBelirtec: Int, seritli: Boolean): ByteArray?
    external fun durdur()
    external fun kapat()
    external fun dongu(): Boolean
    external fun sonHata(): ByteArray
}

/**
 * Nuqta-Arabic-OCR 0.8B (Apache-2.0) ile Arapça sayfa okuma, "hassas" kip (3.0.0, K76). Model yalnız görüntüdeki
 * yazıyı yazar; açgözlü çözüm, sabit istem, düşünme kapalı. Döngüye giren çıktı kesilir ve [Sonuc.dongu] işaretlenir.
 * Sonuç "OCR – kontrol edilmedi" sayılır. Model dosyaları kullanıcının eklediği dosyalardır; ağ yok.
 */
class Nuqta private constructor() : Closeable {

    class Sonuc(val metin: String, val dongu: Boolean)

    class NuqtaHatasi(mesaj: String) : Exception(mesaj)

    /** [g] sayfası; [piksel] NuqtaBoyut.HASSAS ya da HIZLI. */
    fun oku(g: GriGoruntu, piksel: Int = NuqtaBoyut.HASSAS): Sonuc {
        val (rgb, w, h) = NuqtaBoyut.rgb(g, piksel)
        val b = NuqtaYerel.oku(rgb, w, h, ISTEM, EN_COK_BELIRTEC, true)
            ?: throw NuqtaHatasi(String(NuqtaYerel.sonHata(), Charsets.UTF_8))
        val metin = String(b, Charsets.UTF_8).replace(Regex("^\\s*<think>\\s*</think>\\s*"), "").trim()
        return Sonuc(metin, NuqtaYerel.dongu())
    }

    fun durdur() = NuqtaYerel.durdur()

    override fun close() = NuqtaYerel.kapat()

    /** Nuqta dosyası: ad ve SHA-256 (Hugging Face SalahALHaismawi/Nuqta-Arabic-OCR-0.8B-GGUF). */
    enum class Dosya(val ad: String, val ozet: String, val bayt: Long, val gorsel: Boolean) {
        Q4("nuqta-ocr-0.8b-Q4_K_M.gguf", "e68f6da1531330fa499e30f4b8d240936299ee6e1e2865dd01aa8ec482960f07", 559_595_520, false),
        Q8("nuqta-ocr-0.8b-Q8_0.gguf", "9e668a31aaaa0262134737262298d53f8240f390004f5ff72270334acc90532c", 872_607_744, false),
        MMPROJ("nuqta-ocr-0.8b-mmproj-f16.gguf", "ca24aaf3a572147676411ba661f754eeadb66aa1daf8d133dc001e556370ed41", 204_986_688, true),
    }

    companion object {
        const val ISTEM = "Transcribe the Arabic text in this image exactly as written. Include only the diacritics (tashkeel) that are visible in the image."
        private const val EN_COK_BELIRTEC = 4096
        private const val GORSEL_EN_COK_BELIRTEC = 4096

        fun ozet(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { g ->
                val t = ByteArray(1 shl 20)
                while (true) { val n = g.read(t); if (n < 0) break; md.update(t, 0, n) }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        /** Dosyanın boyuna göre hızlı ön tanıma (özet ayrıca denetlenir). */
        fun boyutaGore(bayt: Long): Dosya? = Dosya.entries.firstOrNull { it.bayt == bayt }

        /** Modeli açar. [arkaUcKlasoru]: uygulamanın yerel kütüphane klasörü (CPU türevleri oradan yüklenir). */
        fun ac(model: File, mmproj: File, isParcacigi: Int, arkaUcKlasoru: String): Nuqta {
            if (!NuqtaYerel.ac(model.absolutePath, mmproj.absolutePath, isParcacigi, GORSEL_EN_COK_BELIRTEC, arkaUcKlasoru)) {
                throw NuqtaHatasi(String(NuqtaYerel.sonHata(), Charsets.UTF_8))
            }
            return Nuqta()
        }
    }
}
