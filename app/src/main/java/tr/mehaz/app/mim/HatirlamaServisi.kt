package tr.mehaz.app.mim

import android.content.Context
import android.os.SystemClock
import android.util.Log
import tr.mehaz.app.core.database.sohbet.Hatirlama
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.kutuphane.Sistem
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Mim'in eski sözleri bulması (3.4.0, K90). Anlam modeli aktifse anlamla ve kelimeyle, değilse yalnız kelimeyle arar.
 * Vektörler boş zamanda hazırlanır; hazır olmayan söz kelimeyle yine bulunur.
 */
object HatirlamaServisi {
    private const val ETIKET = "MehazHatirlama"
    private const val GRUP = 8
    private val isci = Executors.newSingleThreadExecutor { Thread(it, "mim-hatirlama").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
    private val surer = AtomicBoolean()

    private fun ayar(c: Context) = c.getSharedPreferences("mim", Context.MODE_PRIVATE)

    /**
     * [soru] için modele verilecek not; verilecek bir şey yoksa null. Ana iş parçacığında çağrılmaz. Hata cevabı
     * engellemez: hatırlama olmadan cevap yazılır.
     */
    fun not(c: Context, soru: String, sohbetId: String): String? {
        val bas = SystemClock.elapsedRealtime()
        return try {
            val simdi = System.currentTimeMillis()
            val soruyor = HatirlamaKurali.soruyor(soru)
            val aralik = if (soruyor) HatirlamaKurali.aralik(soru, simdi) else null
            val h = Hatirlama(KutuphaneDeposu.okuma(c))
            val model = Modeller.model(c, ModelRolu.ANLAM)
            val (v, sinir) = runCatching { model?.let { Motorlar.soruVektoru(c, it, soru) to sinir(c, it, soruyor) } }.onFailure { Log.w(ETIKET, "Anlamla bakılamadı", it) }.getOrNull() ?: (null to 0.0)
            var l = h.ara(soru, v, if (v == null) null else model?.id, sohbetId, aralik, sinir, HatirlamaKurali.EN_COK, if (soruyor) 1 else 2).map { it.soz }
            // "Geçen hafta ne konuştuk?": konu söylenmedi, o günlerin sözleri verilir.
            if (l.isEmpty() && aralik != null) l = h.sozler(sohbetId).filter { it.zaman in aralik }.take(HatirlamaKurali.EN_COK)
            Sistem.olay(c, "MIM_HATIRLAMA", mapOf("sure_ms" to SystemClock.elapsedRealtime() - bas, "bulunan" to l.size.toLong(), "anlam" to if (v == null) 0L else 1L))
            HatirlamaKurali.not(l.map { it.metin to it.zaman }, soruyor, simdi)
        } catch (t: Throwable) {
            Log.e(ETIKET, "Eski sözlere bakılamadı", t)
            null
        }
    }

    /** Eksik vektörleri arka planda tamamlar; Dil modeli yazarken bekler ([Motorlar.gomucu]). */
    fun hazirla(c: Context) {
        val app = c.applicationContext
        if (!surer.compareAndSet(false, true)) return
        isci.execute {
            try {
                val h = Hatirlama(KutuphaneDeposu.okuma(app))
                while (true) {
                    val m = Modeller.model(app, ModelRolu.ANLAM) ?: break
                    val l = h.eksikler(m.id, GRUP).ifEmpty { break }
                    val v = Motorlar.gomucu(app, m).belgeler(l.map { null to it.metin.take(HatirlamaKurali.EN_UZUN) })
                    if (!Modeller.aktifMi(m)) break
                    l.zip(v).forEach { (s, x) -> h.yaz(s, m.id, x) }
                }
            } catch (t: Throwable) {
                Log.w(ETIKET, "Eski sözler hazırlanamadı", t)
            } finally {
                surer.set(false)
            }
        }
    }

    /** Modelin tarifi değişti ya da model silindi: onunla yapılan vektörler geçersizdir. */
    fun modelDegisti(c: Context, id: String) {
        val app = c.applicationContext
        ayar(app).edit().remove("zemin_$id").apply()
        KutuphaneDeposu.yazici.execute { runCatching { KutuphaneDeposu.okuma(app).calistir("DELETE FROM recall WHERE model=?", id) }.onFailure { Log.e(ETIKET, "Vektörler silinemedi", it) } }
    }

    /** Modelin birbiriyle ilgisiz cümlelere verdiği yakınlık bir kez ölçülür; sınır onun üstündedir (model adına bağlı değildir). */
    private fun sinir(c: Context, m: ModelKaydi, soruyor: Boolean): Double {
        val kayit = ayar(c).getString("zemin_${m.id}", null)?.split('|')?.mapNotNull { it.toDoubleOrNull() }?.takeIf { it.size == 2 }
        val (ort, sapma) = kayit ?: run {
            val s = HatirlamaKurali.ZEMIN_SORU.map { Motorlar.soruVektoru(c, m, it) }
            val b = Motorlar.gomucu(c, m).belgeler(HatirlamaKurali.ZEMIN_SOZ.map { null to it })
            HatirlamaKurali.zemin(s, b).toList().also { ayar(c).edit().putString("zemin_${m.id}", it.joinToString("|")).apply() }
        }
        return ort + sapma * if (soruyor) HatirlamaKurali.SORUNCA else HatirlamaKurali.KENDILIGINDEN
    }
}
