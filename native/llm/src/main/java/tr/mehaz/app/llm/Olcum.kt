package tr.mehaz.app.llm

/** Yüklü modelin özeti; değerler modelin kendi dosyasından (GGUF) gelir, uydurulmaz. Bilinmeyen alan boş kalır. */
data class ModelOzeti(
    val dosyaAdi: String,
    val aciklama: String,
    val mimari: String,
    val ad: String,
    val bayt: Long,
    val parametre: Long,
    val egitimBaglami: Int,
    val baglam: Int,
    val sablonVar: Boolean,
) {
    companion object {
        /** mehaz_llm.cpp modelOzeti(): sekmeyle ayrılmış 8 alan. */
        fun coz(satir: String, dosyaAdi: String): ModelOzeti {
            val a = satir.split('\t')
            fun s(i: Int) = a.getOrNull(i)?.trim().orEmpty()
            return ModelOzeti(
                dosyaAdi = dosyaAdi,
                aciklama = s(0),
                mimari = s(1),
                ad = s(2),
                bayt = s(3).toLongOrNull() ?: 0,
                parametre = s(4).toLongOrNull() ?: 0,
                egitimBaglami = s(5).toIntOrNull() ?: 0,
                baglam = s(6).toIntOrNull() ?: 0,
                sablonVar = s(7) == "1",
            )
        }
    }
}

/** Tek cevabın ölçümü. Süreler milisaniye. */
data class UretimOlcumu(
    val soruBelirteci: Int,
    val uretilenBelirtec: Int,
    /** Sorunun gönderilmesinden ilk cevap belirtecine kadar (soru işleme dahil); belirteç yoksa null. */
    val ilkBelirtecMs: Long?,
    val toplamMs: Long,
    val metin: String,
    val iptal: Boolean,
    /** İlk belirteçten sonuncuya. */
    val uretimMs: Long = 0,
    val soruIslemeMs: Long = 0,
    /** Cevap sınıra (en çok belirteç ya da bağlam) dayanıp kesildi. */
    val sinirdaKesildi: Boolean = false,
    /** Çok turlu sohbette bağlama sığmadığı için modele verilmeyen eski mesaj sayısı. */
    val atilanMesaj: Int = 0,
    /** Sohbette önceki işlemden bellekte kalıp yeniden işlenmeyen belirteç sayısı (KV önbelleği, 1.14.2). */
    val yenidenKullanilan: Int = 0,
) {
    /** Üretim hızı: ilk belirteçten sonraki belirteçler / süre. Ölçülemiyorsa null. */
    val belirtecSaniye: Double?
        get() = if (uretilenBelirtec >= 2 && uretimMs > 0) (uretilenBelirtec - 1) * 1000.0 / uretimMs else null

    /** Soru işleme hızı (belirteç/sn). */
    val soruSaniye: Double?
        get() = if (soruBelirteci > 0 && soruIslemeMs > 0) soruBelirteci * 1000.0 / soruIslemeMs else null
}

/** GGUF dosyası mı: ilk dört bayt "GGUF" ve sürüm 2 ya da 3. */
object Gguf {
    fun basligiDogru(ilkBaytlar: ByteArray): Boolean {
        if (ilkBaytlar.size < 8) return false
        if (ilkBaytlar[0] != 'G'.code.toByte() || ilkBaytlar[1] != 'G'.code.toByte() ||
            ilkBaytlar[2] != 'U'.code.toByte() || ilkBaytlar[3] != 'F'.code.toByte()
        ) {
            return false
        }
        val surum = (ilkBaytlar[4].toInt() and 0xFF) or
            ((ilkBaytlar[5].toInt() and 0xFF) shl 8) or
            ((ilkBaytlar[6].toInt() and 0xFF) shl 16) or
            ((ilkBaytlar[7].toInt() and 0xFF) shl 24)
        return surum == 2 || surum == 3
    }
}

/**
 * Yüklemeden önce bellek denetimi (MODELLER.md "Güvenli bellek planlaması"nın 6.1 için sade hâli).
 * mmap sıfır RAM demek değildir: ağırlıkların tamamı sayılır. KV önbelleği model açılmadan bilinmediği için
 * bağlama göre kaba bir üst sınır kullanılır. Sığmazsa yükleme yapılmaz.
 */
object BellekPlani {
    const val MB = 1024L * 1024L
    /** Ara bellek + çalışma payı. */
    const val CALISMA_PAYI = 512 * MB
    /** Telefonun kendine ayırdığı en az boş bellek (işletim sistemi eşiği bundan küçükse bu kullanılır). */
    const val GUVENLIK_PAYI = 768 * MB

    /** Kaba KV önbelleği üst sınırı: 4B sınıfı modelde 4096 bağlam için ~512 MB (f16). */
    fun kvTahmini(baglam: Int): Long = baglam.toLong() * 128 * 1024

    fun gereken(dosyaBayti: Long, baglam: Int): Long =
        Math.addExact(Math.addExact(dosyaBayti, kvTahmini(baglam)), CALISMA_PAYI)

    fun guvenliBos(bosBellek: Long, isletimSistemiEsigi: Long): Long =
        bosBellek - maxOf(isletimSistemiEsigi, GUVENLIK_PAYI)

    fun sigar(dosyaBayti: Long, baglam: Int, bosBellek: Long, isletimSistemiEsigi: Long): Boolean =
        gereken(dosyaBayti, baglam) <= guvenliBos(bosBellek, isletimSistemiEsigi)
}
