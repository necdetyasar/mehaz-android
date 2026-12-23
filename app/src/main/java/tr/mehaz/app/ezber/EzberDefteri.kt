package tr.mehaz.app.ezber

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.ezber.EzberNotu
import tr.mehaz.app.core.database.ezber.EzberTuru
import tr.mehaz.app.hatirlatma.HatirlatmaPlani
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import java.time.LocalDate

/** Ezber defterinin ekrandaki durumu (3.3.2, K87). Kurallar [Ezber] ve [EzberMetni]'nde; veritabanı işi arka planda. */
object EzberDefteri {
    data class Durum(val bugun: Long, val gun: Ezber.Gun, val hepsi: List<Ezber.Bolum>, val calisilanGun: Int, val haftaSayfa: Int)

    var durum by mutableStateOf<Durum?>(null)
        private set
    var hata by mutableStateOf<String?>(null)
        private set
    /** Hocaya ders verdiği günler: 1 Pazartesi … 7 Pazar. */
    var hocaGunleri by mutableStateOf<Set<Int>>(emptySet())
        private set

    /** Bir günde en çok bu kadar eski tekrar çıkar; kalanı sonraki günlere geçer. */
    const val ESKI_SINIR = 3

    private val ana = Handler(Looper.getMainLooper())
    private fun ayar(c: Context) = c.getSharedPreferences("ezber", Context.MODE_PRIVATE)

    fun bugun(): Long = LocalDate.now().toEpochDay()

    fun yenile(c: Context) = is_(c) {}

    private fun is_(c: Context, yap: (Ezber) -> Unit) {
        val app = c.applicationContext
        hocaGunleri = hocaOku(app)
        KutuphaneDeposu.yazici.execute {
            val r = runCatching {
                val e = Ezber(KutuphaneDeposu.okuma(app))
                yap(e)
                val b = bugun()
                Durum(b, e.gun(b, ESKI_SINIR), e.liste(), e.calisilanGun(b), haftaSayfa(app, e.haftaninBolumleri(b)))
            }.onFailure { Log.e("MehazEzber", "Ezber defteri işlenemedi", it) }
            ana.post {
                r.onSuccess { durum = it; hata = null }.onFailure { hata = "Kaydedilemedi, yeniden dene." }
            }
        }
    }

    /** Yaklaşık sayfa; aynı bölüm iki gün okunduysa iki kez sayılır. Yeri belli olmayan bölüm sayılmaz. */
    private fun haftaSayfa(app: Context, l: List<Ezber.Bolum>): Int {
        val yerler = l.mapNotNull(Mushaf::yer)
        if (yerler.isEmpty()) return 0
        val m = Mushaf.oku(app)
        return Math.ceil(yerler.groupingBy { it }.eachCount().entries.sumOf { (y, n) -> n * Mushaf.sayfa(m, Mushaf.ayetler(m, y)) }).toInt()
    }

    fun ekle(c: Context, baslik: String, sure: Int?, ilk: Int?, son: Int?, ezberde: Boolean) = is_(c) { it.ekle(baslik, sure, ilk, son, ezberde, bugun()) }
    fun duzelt(c: Context, id: String, baslik: String, sure: Int?, ilk: Int?, son: Int?) = is_(c) { it.duzelt(id, baslik, sure, ilk, son) }
    fun sil(c: Context, id: String) = is_(c) { it.sil(id) }
    fun kaydet(c: Context, id: String, not: EzberNotu, takildigi: String) = is_(c) { it.kaydet(id, not, takildigi, bugun()) }

    /** Kaydetmeden önce gösterilecek aralıklar. */
    fun araliklar(c: Context, id: String, sonuc: (Map<EzberNotu, Int>) -> Unit) {
        val app = c.applicationContext
        KutuphaneDeposu.yazici.execute {
            val r = runCatching { Ezber(KutuphaneDeposu.okuma(app)).let { e -> e.bul(id)?.let { b -> EzberNotu.entries.associateWith { e.aralik(b, it, bugun()) } } } }.getOrNull() ?: return@execute
            ana.post { sonuc(r) }
        }
    }

    private fun hocaOku(c: Context) = ayar(c).getStringSet("hoca", null).orEmpty().mapNotNull { it.toIntOrNull()?.takeIf { g -> g in 1..7 } }.toSet()

    fun hocaGunu(c: Context, gun: Int) {
        val y = if (gun in hocaGunleri) hocaGunleri - gun else hocaGunleri + gun
        hocaGunleri = y
        ayar(c).edit().putStringSet("hoca", y.map { it.toString() }.toSet()).apply()
    }

    /** Yedekten: günler yazılır, ekran yenilenir. */
    fun hocaYaz(c: Context, gunler: Set<Int>) {
        ayar(c).edit().putStringSet("hoca", gunler.map { it.toString() }.toSet()).commit()
        ana.post { yenile(c) }
    }

    internal fun hocaGunleriOku(c: Context): Set<Int> = hocaOku(c)

    private fun hocaMi(gunler: Set<Int>, gun: Long) = LocalDate.ofEpochDay(gun).dayOfWeek.value in gunler

    /** "Bugün hocaya verilecek", "Yarın hocaya verilecek"; yakında ders günü yoksa null. */
    fun hocaYazisi(bugun: Long): String? = if (hocaMi(hocaGunleri, bugun)) "Bugün hocaya verilecek" else if (hocaMi(hocaGunleri, bugun + 1)) "Yarın hocaya verilecek" else null

    /** Alarm anında (arka iş parçacığında) okunur; ekran durumuna bakmaz. Dönen: kalan iş sayısı ve bildirim metni. */
    fun bildirimIcin(app: Context): Pair<Int, Pair<String, String>> {
        val b = bugun()
        val k = Ezber(KutuphaneDeposu.okuma(app)).gun(b, ESKI_SINIR).kalan
        return k.size to HatirlatmaPlani.metin(
            yeniDersVar = k.any { it.tur(b) == EzberTuru.YENI }, tekrarVar = k.any { it.tur(b) != EzberTuru.YENI },
            yarinHoca = hocaMi(hocaOku(app), b + 1), dakika = EzberMetni.toplamDakika(k, b),
        )
    }
}
