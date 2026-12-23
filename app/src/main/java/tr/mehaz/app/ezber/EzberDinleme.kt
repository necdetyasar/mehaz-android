package tr.mehaz.app.ezber

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.ezber.Sureler
import tr.mehaz.app.ses.Dinleyici

/** "Mülk 5". Nesnenin dışında: nesne telefonun ses parçalarını kurar, bu kural onlarsız da çalışır. */
internal fun yerAdi(sure: Int, no: Int) = "${Sureler.hepsi[sure - 1].ad} $no"

/**
 * Ezberini dinler (3.5.0, K92): okunan, mushaftaki yeriyle karşılaştırılır. Ses de okunanın yazısı da saklanmaz; bölümün
 * değerlendirmesini kullanıcı kendisi yapar.
 */
object EzberDinleme {
    data class AyetSonucu(val sure: Int, val no: Int, val kelimeler: List<EzberDenetimi.Kelime>) {
        val hatali get() = kelimeler.any { it.hal == EzberDenetimi.Hal.ATLANDI || it.hal == EzberDenetimi.Hal.FARKLI }
        val okunmadi get() = kelimeler.all { it.hal == EzberDenetimi.Hal.OKUNMADI }
    }

    data class Sonuc(val id: String, val ayetler: List<AyetSonucu>) {
        private fun say(h: EzberDenetimi.Hal) = ayetler.sumOf { a -> a.kelimeler.count { it.hal == h } }
        val atlanan = say(EzberDenetimi.Hal.ATLANDI)
        val farkli = say(EzberDenetimi.Hal.FARKLI)
        val okunan = ayetler.sumOf { it.kelimeler.size } - say(EzberDenetimi.Hal.OKUNMADI)

        /** "3 kelime atlandı · 1 kelime farklı"; hiçbir yer bulunamadıysa bunu söyler. */
        val ozet: String get() = when {
            okunan == 0 -> "Okuduğun yer bulunamadı"
            atlanan + farkli == 0 -> "Takıldığın yer yok"
            else -> listOfNotNull(atlanan.takeIf { it > 0 }?.let { "$it kelime atlandı" }, farkli.takeIf { it > 0 }?.let { "$it kelime farklı" }).joinToString(" · ")
        }

        /** Takıldığım yer kutusuna: "12, 15. ayet"; birden çok surede "Nebe' 12, Nâziât 3". */
        val yerler: String get() {
            val l = ayetler.filter { it.hatali }
            if (l.isEmpty()) return ""
            val tek = ayetler.map { it.sure }.distinct().size == 1
            return (if (tek) l.joinToString(", ") { it.no.toString() } + ". ayet" else l.joinToString(", ") { yerAdi(it.sure, it.no) }).take(500)
        }
    }

    /** Dinlenen bölüm; dinlenmiyorsa null. */
    var dinlenen by mutableStateOf<String?>(null)
        private set
    /** Okunmakta olan ayet: "Mülk 5". */
    var yer by mutableStateOf<String?>(null)
        private set
    var sonuc by mutableStateOf<Sonuc?>(null)
        private set
    var hata by mutableStateOf<String?>(null)
        private set

    private val ana = Handler(Looper.getMainLooper())

    /** İzin ve model önceden denetlenir. */
    fun basla(c: Context, b: Ezber.Bolum) {
        val y = Mushaf.yer(b) ?: return
        val app = c.applicationContext
        sonuc = null
        hata = null
        yer = null
        dinlenen = b.id
        // Parçalar tek iş parçacığından gelir; metin ilk parçada okunur.
        var ayetler = emptyList<Mushaf.Ayet>()
        var d: EzberDenetimi? = null
        fun hazir() = d ?: run {
            ayetler = Mushaf.ayetler(Mushaf.oku(app), y)
            EzberDenetimi(ayetler.mapIndexed { i, a -> i to a.metin }, fatiha = y.first == (1 to 1)).also { d = it }
        }
        Dinleyici.ezber(app, SAHIP, { yazi ->
            val x = hazir()
            x.ver(yazi)
            x.ayet?.let { i -> val a = ayetler[i]; ana.post { if (dinlenen == b.id) yer = yerAdi(a.sure, a.no) } }
        }) { h ->
            if (dinlenen != b.id) return@ezber
            dinlenen = null
            hata = h
            val x = d
            if (x == null) { if (h == null) hata = "Ses duyulmadı." } else runCatching { sonucla(b.id, ayetler, x.sonuc()) }
                .onSuccess { sonuc = it }.onFailure { Log.e("MehazEzber", "Sonuç çıkarılamadı", it); hata = "Dinlenemedi." }
        }
    }

    internal fun sonucla(id: String, ayetler: List<Mushaf.Ayet>, l: List<EzberDenetimi.Kelime>): Sonuc {
        val g = l.groupBy { it.ayet }
        return Sonuc(id, ayetler.mapIndexed { i, a -> AyetSonucu(a.sure, a.no, g[i].orEmpty()) })
    }

    fun bitir() = Dinleyici.bitir()

    /** Sayfadan çıkıldı: dinleme bırakılır. */
    fun birak() { Dinleyici.iptal(SAHIP); dinlenen = null }

    fun temizle() { sonuc = null; hata = null }

    private const val SAHIP = "ezber"
}
