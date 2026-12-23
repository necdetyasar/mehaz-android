package tr.mehaz.app.mim

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.arama.LafizArama
import java.io.File
import java.util.concurrent.Executors

/**
 * Kullanıcının Sor sonuçlarına koyduğu "ilgili / ilgisiz" işaretleri (3.1.0, K81): modeller kullanıcının kendi
 * sorularıyla ölçülür. Yalnız telefonda, `files/mim/isaretler.json`; Ayarlar › Arama'dan silinir.
 */
object SonucIsaretleri {
    data class Anahtar(val model: String, val soru: String, val kitap: String, val sayfa: Int)

    val isaretler = mutableStateMapOf<Anahtar, Boolean>()
    private var yuklendi = false
    private val isci = Executors.newSingleThreadExecutor()

    private fun dosya(c: Context) = File(File(c.applicationContext.filesDir, "mim").apply { mkdirs() }, "isaretler.json")

    fun anahtar(model: String, soru: String, b: LafizArama.Bulgu) = Anahtar(model, soru.trim(), b.kitap, b.sayfaNo)

    /** Ana iş parçacığında çağrılır; dosya küçüktür. */
    fun yukle(c: Context) {
        if (yuklendi) return
        yuklendi = true
        val f = dosya(c)
        if (f.isFile) runCatching { isaretler.putAll(IsaretBicimi.coz(f.readText())) }
    }

    /** Aynı işarete yeniden dokunmak kaldırır. */
    fun koy(c: Context, a: Anahtar, ilgili: Boolean) {
        if (isaretler[a] == ilgili) isaretler.remove(a) else isaretler[a] = ilgili
        kaydet(c)
    }

    fun hepsiniSil(c: Context) {
        isaretler.clear()
        kaydet(c)
    }

    private fun kaydet(c: Context) {
        val metin = IsaretBicimi.yaz(isaretler.toMap())
        val f = dosya(c)
        isci.execute {
            runCatching {
                val g = File(f.parentFile, f.name + ".tmp")
                g.writeText(metin)
                g.renameTo(f)
            }
        }
    }

    /** Modelin (ilgili, ilgisiz) sayısı. */
    fun sayi(model: String): Pair<Int, Int> {
        val l = isaretler.filterKeys { it.model == model }.values
        return l.count { it } to l.count { !it }
    }
}

/** Dosya biçimi: [model, soru, kitap, sayfa, ilgili] satırları. */
internal object IsaretBicimi {
    fun yaz(m: Map<SonucIsaretleri.Anahtar, Boolean>): String = MiniJson.yaz(m.map { (a, i) -> listOf(a.model, a.soru, a.kitap, a.sayfa, i) })

    fun coz(json: String): Map<SonucIsaretleri.Anahtar, Boolean> = (MiniJson.oku(json) as List<*>).associate {
        val l = it as List<*>
        SonucIsaretleri.Anahtar(l[0] as String, l[1] as String, l[2] as String, (l[3] as Double).toInt()) to (l[4] as Boolean)
    }
}
