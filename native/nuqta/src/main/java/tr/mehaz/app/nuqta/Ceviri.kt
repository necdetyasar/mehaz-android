package tr.mehaz.app.nuqta

import java.io.Closeable
import java.io.File

/** llama.cpp köprüsü (mehaz_ceviri.cpp). Aynı anda tek model; çağrılar yerel tarafta kilitlidir. */
internal object CeviriYerel {
    init { System.loadLibrary("mehaz_ceviri") }
    external fun tanir(mimari: ByteArray, sablon: ByteArray): Boolean
    external fun denetle(yol: ByteArray, arkaUcKlasoru: ByteArray): Boolean
    external fun ac(yol: ByteArray, baglam: Int, isParcacigi: Int, hizli: Boolean, arkaUcKlasoru: ByteArray): Boolean
    external fun uret(istem: ByteArray, enCokBelirtec: Int): ByteArray?
    external fun dur(d: Boolean)
    external fun kapat()
    external fun sonHata(): ByteArray
}

/** Telefondaki çeviri modeli (4.1.2, K103): tek istem, açgözlü çözüm. Ağ yok. */
class Ceviri private constructor() : Closeable {
    class CeviriHatasi(mesaj: String) : Exception(mesaj)

    /** Durdurulunca, cevap yarım kalınca ya da döngüye girince hata verir. */
    fun uret(istem: String, enCokBelirtec: Int): String =
        String(CeviriYerel.uret(istem.toByteArray(), enCokBelirtec) ?: throw CeviriHatasi(hata()), Charsets.UTF_8).trim()

    override fun close() = CeviriYerel.kapat()

    companion object {
        private fun hata() = String(CeviriYerel.sonHata(), Charsets.UTF_8)

        /** Süren üretimi keser ([d] true); yeni işten önce false yapılır. */
        fun dur(d: Boolean) = CeviriYerel.dur(d)

        /** Motor bu mimariyi ve sohbet şablonunu işleyebiliyor mu; model inmeden sorulur. */
        fun tanir(mimari: String, sablon: String): Boolean = CeviriYerel.tanir(mimari.toByteArray(), sablon.toByteArray())

        /** Model açılabiliyor ve metin yazabiliyor mu. Ağırlıklar okunmaz: yalnız başı inmiş, boyu tamamlanmış dosyada da sorulur. */
        fun denetle(model: File, arkaUcKlasoru: String): Boolean = CeviriYerel.denetle(model.absolutePath.toByteArray(), arkaUcKlasoru.toByteArray())

        fun ac(model: File, baglam: Int, isParcacigi: Int, hizli: Boolean, arkaUcKlasoru: String): Ceviri {
            if (!CeviriYerel.ac(model.absolutePath.toByteArray(), baglam, isParcacigi, hizli, arkaUcKlasoru.toByteArray())) throw CeviriHatasi(hata())
            return Ceviri()
        }
    }
}
