package tr.mehaz.app.domain.hifz

/**
 * Kullanıcının eklediği tilavet dosyaları (Görev 5.2, HIFZ.md §2). İlk sürümde ayet ayet dosyalar:
 * `SSSAAA.uzantı` (ör. `002255.mp3` = 2. sure 255. ayet). Sure dosyası + zaman tablosu sonraki sürümdedir.
 * Yalnız insan tilaveti çalınır; uygulama ses üretmez.
 */
object TilavetDosyasi {
    /** Kabul edilen ses uzantıları. */
    val UZANTILAR = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")

    /** Tek dosya için üst sınır (bozuk veya yanlış seçilmiş büyük dosyaya karşı). */
    const val EN_BUYUK_BAYT = 50L * 1024 * 1024

    private val AD = Regex("^(\\d{3})(\\d{3})\\.([A-Za-z0-9]{2,4})$")

    data class Ayet(val sure: Int, val ayet: Int, val uzanti: String) {
        val sira: Int get() = MushafBilgisi.sira(sure, ayet)
        /** Uygulama alanındaki ad: her zaman `SSSAAA.uzantı` (küçük harf). */
        val dosyaAdi: String get() = "%03d%03d.%s".format(sure, ayet, uzanti)
    }

    /** Dosya adından sure ve ayet; ad kalıba uymuyor, uzantı ses değil veya ayet Mushaf'ta yoksa null. */
    fun coz(ad: String): Ayet? {
        val m = AD.matchEntire(ad.trim()) ?: return null
        val uzanti = m.groupValues[3].lowercase()
        if (uzanti !in UZANTILAR) return null
        val sure = m.groupValues[1].toInt()
        val ayet = m.groupValues[2].toInt()
        if (!MushafBilgisi.gecerliMi(sure, ayet)) return null
        return Ayet(sure, ayet, uzanti)
    }

    /**
     * Dosyanın ilk baytları bilinen bir ses biçimine mi benziyor: MP3 (ID3 veya çerçeve başı), AAC (ADTS),
     * Ogg (Vorbis/Opus), WAV, FLAC, MP4/M4A (`ftyp`). Yalnız biçim denetimidir; sesin içeriğine bakılmaz.
     */
    fun sesMi(bas: ByteArray): Boolean {
        fun b(i: Int) = if (i < bas.size) bas[i].toInt() and 0xFF else -1
        fun ascii(i: Int, s: String) = s.indices.all { b(i + it) == s[it].code }
        return when {
            ascii(0, "ID3") -> true
            b(0) == 0xFF && b(1) != -1 && (b(1) and 0xE0) == 0xE0 -> true // MPEG ses çerçevesi / ADTS
            ascii(0, "OggS") -> true
            ascii(0, "RIFF") && ascii(8, "WAVE") -> true
            ascii(0, "fLaC") -> true
            ascii(4, "ftyp") -> true
            else -> false
        }
    }
}
