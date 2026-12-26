package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.arama.SorGecmisi

/** Sor'a yazılmış sorular ve cevapları (4.2.0, K104). Yalnız telefonda durur; yedeğe girer, yapay zekâya gitmez. */
object EskiSorular {
    /** Yeniden eskiye. */
    var liste: List<SorGecmisi.Soru> by mutableStateOf(emptyList())
        private set

    private val ana = Handler(Looper.getMainLooper())

    private fun <T> calistir(c: Context, varsayilan: T, is_: (SorGecmisi) -> T, sonuc: (T) -> Unit) {
        val app = c.applicationContext
        KutuphaneDeposu.yazici.execute {
            val r = try {
                is_(SorGecmisi(KutuphaneDeposu.okuma(app)))
            } catch (t: Throwable) {
                // Kayıt yazılamazsa ya da okunamazsa soru yine de sorulabilir.
                Log.w(ETIKET, "Eski sorulara ulaşılamadı", t)
                varsayilan
            }
            ana.post { sonuc(r) }
        }
    }

    private fun degistir(c: Context, is_: (SorGecmisi) -> Unit) = calistir(c, null, { is_(it); it.liste() }) { l -> l?.let { liste = it } }

    fun yenile(c: Context) = degistir(c) { }
    fun oku(c: Context, anahtar: String, kapsam: String, sonuc: (SorGecmisi.Cevap?) -> Unit) = calistir(c, null, { it.oku(anahtar, kapsam) }, sonuc)
    fun yaz(c: Context, soru: String, kapsam: List<String>?, yerler: List<SorGecmisi.Yer>) = degistir(c) { it.yaz(soru, kapsam, yerler) }
    fun sil(c: Context, anahtar: String) = degistir(c) { it.sil(anahtar) }
    fun hepsiniSil(c: Context) = degistir(c) { it.hepsiniSil() }

    private const val ETIKET = "EskiSorular"
}
