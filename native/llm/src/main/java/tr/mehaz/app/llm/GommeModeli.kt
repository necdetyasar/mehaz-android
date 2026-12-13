package tr.mehaz.app.llm

import android.content.Context
import java.io.File

/**
 * llama.cpp ile açılmış bir anlam (gömme) modeli (1.13.0, K52): EmbeddingGemma GGUF. Sohbet modelinden ([DilModeli])
 * ayrıdır; ikisi aynı yerel kütüphaneyi paylaşır ama birbirinin belleğine dokunmaz. Model yalnız metinden vektör
 * üretir; metin üretmez. [close] ile bellek bırakılır; kapandıktan sonra çağrı [IllegalStateException] verir.
 *
 * Bütün çağrılar nesnenin kilidindedir (kapanma ile hesap çakışmasın).
 */
class GommeModeli private constructor(private var tutamac: Long, val boyut: Int) : AutoCloseable {

    /** Metnin belirteç sayısı (başlangıç/bitiş belirteçleri hariç). */
    fun say(metin: String): Int = synchronized(this) {
        check(tutamac != 0L) { "anlam modeli kapalı" }
        val n = YerelMotor.gommeSay(tutamac, metin.toByteArray(Charsets.UTF_8))
        if (n < 0) throw ModelHatasi("Anlam modeli metni belirteçlere ayıramadı.")
        n
    }

    /**
     * Metinlerin vektörleri (normalize edilmemiş, sırası korunur). Her metin [enCok] belirtece kısaltılır (başlangıç ve
     * bitiş belirteçleri dahil). Model hata verirse [ModelHatasi].
     */
    fun hesapla(metinler: List<String>, enCok: Int): List<FloatArray> = synchronized(this) {
        check(tutamac != 0L) { "anlam modeli kapalı" }
        if (metinler.isEmpty()) return@synchronized emptyList()
        val dizi = YerelMotor.gommeHesapla(tutamac, Array(metinler.size) { metinler[it].toByteArray(Charsets.UTF_8) }, enCok)
            ?: throw ModelHatasi("Anlam modeli çalışmadı.")
        if (dizi.size != metinler.size * boyut) throw ModelHatasi("Anlam modeli eksik vektör üretti.")
        List(metinler.size) { i -> dizi.copyOfRange(i * boyut, (i + 1) * boyut) }
    }

    override fun close() = synchronized(this) {
        if (tutamac != 0L) {
            YerelMotor.gommeKapat(tutamac)
            tutamac = 0L
        }
    }

    companion object {
        /** Bir çalıştırmada en çok belirteç (mehaz_llm.cpp GOMME_BATCH): bir parça bundan uzun olamaz. */
        const val EN_COK_BELIRTEC = 1024

        /** GGUF dosyasını açar; gömme modeli değilse ya da açılamazsa açıklamalı [ModelHatasi]. */
        fun ac(context: Context, dosya: File, isParcacigi: Int): GommeModeli {
            if (!DilModeli.baslatildiMi) DilModeli.baslat(context)
            val t = YerelMotor.gommeAc(dosya.absolutePath, isParcacigi.coerceIn(1, 16))
            return when {
                t > 0L -> GommeModeli(t, YerelMotor.gommeBoyutu(t))
                t == -1L -> throw ModelHatasi("Anlam modeli açılamadı: dosya bozuk ya da bu mimari desteklenmiyor.")
                t == -2L -> throw ModelHatasi("Anlam modeli belleğe sığmadı ya da hazırlanamadı.", bellekHatasi = true)
                t == -3L -> throw ModelHatasi("Bu GGUF bir anlam (gömme) modeli değil.")
                else -> throw ModelHatasi("Anlam modeli açılırken beklenmeyen hata.")
            }
        }
    }
}
