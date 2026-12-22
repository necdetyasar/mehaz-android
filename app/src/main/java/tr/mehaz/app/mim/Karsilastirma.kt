package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.SorDuzeni
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.Ilgililik
import tr.mehaz.app.core.database.anlam.Parcalayici
import tr.mehaz.app.core.database.anlam.Vektor
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.motor.ModelHatasi
import java.util.concurrent.Executors

/** Deneme ekranı (3.1.0, K81): aynı soru iki modele sorulur, sonuçlar yan yana gösterilir. */
object Karsilastirma {
    data class Taraf(val model: String, val yerler: List<AnlamDizini.Yer> = emptyList(), val metin: String? = null, val sureMs: Long, val hata: String? = null)

    var rol by mutableStateOf(ModelRolu.ANLAM)
    /** Rol → seçilen iki model. */
    var secim by mutableStateOf(emptyMap<ModelRolu, List<String>>())
    var kitaplar by mutableStateOf(emptySet<String>())
    var soru by mutableStateOf("")

    /** Çalışırken ne yaptığı; boşta null. */
    var calisan by mutableStateOf<String?>(null)
        private set
    var sorulan by mutableStateOf("")
        private set
    var sonuc by mutableStateOf<List<Taraf>>(emptyList())
        private set
    /** Seçilen kitaplar iki modelle de taranmış mı; bakılmadıysa null. */
    var hazir by mutableStateOf<Boolean?>(null)
        private set

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())
    private const val ADET = 5

    fun hazirMi(c: Context) {
        val app = c.applicationContext
        val m = secim[ModelRolu.ANLAM].orEmpty()
        val k = kitaplar.toList()
        if (m.size != 2 || k.isEmpty()) { hazir = false; return }
        AramaServisi.sirada {
            val h = runCatching { AnlamDizini(KutuphaneDeposu.arama(app)).let { d -> m.all { d.durum(it, k).hazir } } }.getOrDefault(false)
            ana.post { if (secim[ModelRolu.ANLAM] == m && kitaplar.toList() == k) hazir = h }
        }
    }

    fun temizle() { sonuc = emptyList() }

    fun sor(c: Context) {
        val app = c.applicationContext
        val s = soru.trim()
        val r = rol
        val modeller = secim[r].orEmpty().mapNotNull { id -> Modeller.liste.orEmpty().firstOrNull { it.id == id } }
        if (calisan != null || modeller.size != 2 || s.isEmpty()) return
        val k = kitaplar.toList()
        calisan = "Soru hazırlanıyor"
        sorulan = s
        sonuc = emptyList()
        isci.execute {
            // Anlam denemesinde iki model de aynı Arapça soruyla ölçülür (Dil modeli varsa).
            val arapca = if (r == ModelRolu.ANLAM && Parcalayici.dil(s) != "ar") {
                Modeller.model(app, ModelRolu.DIL)?.let { d ->
                    ana.post { calisan = "Soru Arapçaya çevriliyor" }
                    runCatching { SorServisi.cevir(app, d, s) }.getOrNull()
                }
            } else null
            for (m in modeller) {
                ana.post { calisan = "${m.ad} çalışıyor" }
                val bas = SystemClock.elapsedRealtime()
                val t = try {
                    if (r == ModelRolu.DIL) {
                        val a = SorServisi.cevir(app, m, s)
                        Taraf(m.id, metin = a, sureMs = SystemClock.elapsedRealtime() - bas, hata = if (a == null) "İşe yarar bir çeviri yazmadı" else null)
                    } else {
                        val v = Vektor.topla(listOfNotNull(s, arapca).map { Motorlar.soruVektoru(app, m, it) })
                        // Arama bağlantısı yalnız arama iş parçacığında kullanılır.
                        val is_ = java.util.concurrent.FutureTask {
                            val d = AnlamDizini(KutuphaneDeposu.arama(app))
                            val bicim = if (arapca != null) Ilgililik.Bicim.IKISI else if (Parcalayici.dil(s) == "ar") Ilgililik.Bicim.AR else Ilgililik.Bicim.TR
                            val sinir = IlgiSiniri.al(app, m, d)
                            fun ara(dil: String) = IlgiSuzgeci.suz(d.ara(m.id, v, dil, k, ADET), s, arapca, sinir?.al(bicim, dil)).kalan
                            SorDuzeni.birlestir(ara("tr"), ara("ar"))
                        }
                        AramaServisi.sirada(is_)
                        Taraf(m.id, yerler = is_.get(), sureMs = SystemClock.elapsedRealtime() - bas)
                    }
                } catch (e: Throwable) {
                    Log.e("MehazDeneme", "Karşılaştırılamadı", e)
                    Taraf(m.id, sureMs = 0, hata = (e as? ModelHatasi)?.message ?: "Bu modelle yapılamadı")
                }
                ana.post { sonuc = sonuc + t }
            }
            ana.post { calisan = null }
        }
    }
}
