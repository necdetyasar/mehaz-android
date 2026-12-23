package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.core.database.kitap.OkuyucuVerisi
import java.io.File

/** Defterim kayıtları: yer imleri, vurgular (notlar, notu olan vurgulardır) ve Araştır'dan kaydedilen pasajlar. */
sealed interface DefterDurumu {
    data object Yukleniyor : DefterDurumu
    data class Hazir(
        val yerImleri: List<Defter.Kayit>,
        val vurgular: List<Defter.Kayit>,
        val pasajlar: List<Defter.Kayit> = emptyList(),
    ) : DefterDurumu {
        val notlar: List<Defter.Kayit> get() = vurgular.filter { it.not.isNotBlank() }
    }
    data class Hata(val mesaj: String) : DefterDurumu
}

/**
 * Defterim'in gerçek verisi (`library.db`). Okuma ve silme okuyucunun yazmalarıyla aynı sırada
 * ([KutuphaneDeposu.yazici]) yapılır. Silmeden önce okuyucunun bekleyen kaydı yazılır; "tümünü sil"
 * öncesinde ayrıca bir kopya `files/yedek/defterim-silme-<zaman>.json` dosyasına yazılır.
 */
object Defterim {
    var durum: DefterDurumu by mutableStateOf(DefterDurumu.Yukleniyor)
        private set

    private val ana = Handler(Looper.getMainLooper())

    fun yenile(context: Context) {
        val app = context.applicationContext
        KutuphaneDeposu.yazici.execute {
            // Okuyucunun bekleyen kaydı yazılamasa da (ör. kitap eklenirken) liste okunur.
            runCatching { KutuphaneDeposu.bekleyenDurumuYaz(app) }
                .onFailure { Log.w(ETIKET, "Bekleyen okuyucu kaydı şimdi yazılamadı", it) }
            val yeni = try {
                val d = Defter(KutuphaneDeposu.okuma(app))
                DefterDurumu.Hazir(d.yerImleri(), d.vurgular(), d.pasajlar())
            } catch (t: Throwable) {
                Log.e(ETIKET, "Defterim okunamadı", t)
                DefterDurumu.Hata("Defterim okunamadı. Uygulamayı kapatıp yeniden açmayı deneyin.")
            }
            ana.post { durum = yeni }
        }
    }

    enum class Silme { YER_IMI, VURGU, NOT, PASAJ }

    /** Tek kayıt siler. [sonuc] ana iş parçacığında; başarıda null, hatada sade Türkçe sebep. */
    fun sil(context: Context, tur: Silme, id: String, sonuc: (String?) -> Unit) =
        calistir(context, yedekAl = false, sonuc) { d ->
            when (tur) {
                Silme.YER_IMI -> d.yerImiSil(id)
                Silme.VURGU -> d.vurguSil(id)
                Silme.NOT -> d.notSil(id)
                Silme.PASAJ -> d.pasajSil(id)
            }
        }

    /** Bir bölümün tamamını siler; önce kopya alınır, alınamazsa hiçbir şey silinmez. */
    fun tumunuSil(context: Context, tur: Silme, sonuc: (String?) -> Unit) =
        calistir(context, yedekAl = true, sonuc) { d ->
            when (tur) {
                Silme.YER_IMI -> d.tumYerImleriniSil()
                Silme.VURGU -> d.tumVurgulariSil()
                Silme.NOT -> d.tumNotlariSil()
                Silme.PASAJ -> d.tumPasajlariSil()
            }
        }

    private fun calistir(context: Context, yedekAl: Boolean, sonuc: (String?) -> Unit, islem: (Defter) -> Any) {
        val app = context.applicationContext
        KutuphaneDeposu.yazici.execute {
            val hata = try {
                KutuphaneDeposu.bekleyenDurumuYaz(app)
                val v = KutuphaneDeposu.okuma(app)
                if (yedekAl) yedekYaz(app, yedekJson(v))
                islem(Defter(v))
                null
            } catch (t: Throwable) {
                Log.e(ETIKET, "Defterim'de silinemedi", t)
                "Silinemedi; hiçbir kayıt silinmedi. Biraz sonra yeniden deneyin (kitap ekleniyorsa bitmesini bekleyin)."
            }
            ana.post { sonuc(hata) }
            yenile(app)
        }
    }

    /**
     * Araştır sonucundaki pasajı Defterim'e kaydeder. [sonuc] ana iş parçacığında: başarıda null, hatada sade
     * Türkçe sebep. Aynı pasaj zaten kayıtlıysa kopya oluşmaz.
     */
    fun pasajKaydet(
        context: Context,
        kitapId: String,
        sayfa: Int,
        alinti: String,
        isaretler: List<IntRange>,
        terimler: List<String>,
        sonuc: (String?) -> Unit,
    ) {
        val app = context.applicationContext
        KutuphaneDeposu.yazici.execute {
            val hata = try {
                if (Defter(KutuphaneDeposu.okuma(app)).pasajKaydet(kitapId, sayfa, alinti, isaretler, terimler) == null) {
                    "Pasaj kaydedilemedi: kitap kütüphanede bulunamadı."
                } else {
                    null
                }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Pasaj kaydedilemedi", t)
                "Pasaj kaydedilemedi. Biraz sonra yeniden deneyin (kitap ekleniyorsa bitmesini bekleyin)."
            }
            ana.post { sonuc(hata) }
            yenile(app)
        }
    }

    /**
     * Araştır'da görünen yerleri topluca kaydeder (3.6.0, K93). [sonuc] ana iş parçacığında: yeni eklenenlerin kimlikleri
     * ya da hata yazısı.
     */
    fun pasajlariKaydet(context: Context, l: List<Defter.YeniPasaj>, sonuc: (List<String>, String?) -> Unit) = yaz(context, sonuc) { it.pasajlariKaydet(l) }

    /** Az önce topluca kaydedilenleri geri alır. */
    fun pasajlariGeriAl(context: Context, idler: List<String>, sonuc: (List<String>, String?) -> Unit) = yaz(context, sonuc) { it.pasajlariSil(idler); emptyList() }

    fun etiketle(context: Context, k: Defter.Kayit, adlar: List<String>, sonuc: (String?) -> Unit) =
        yaz(context, { _, h -> sonuc(h) }) { it.etiketle(k.tur, k.id, adlar); emptyList() }

    private fun yaz(context: Context, sonuc: (List<String>, String?) -> Unit, islem: (Defter) -> List<String>) {
        val app = context.applicationContext
        KutuphaneDeposu.yazici.execute {
            val r = runCatching {
                KutuphaneDeposu.bekleyenDurumuYaz(app)
                islem(Defter(KutuphaneDeposu.okuma(app)))
            }.onFailure { Log.e(ETIKET, "Defterim'e yazılamadı", it) }
            ana.post { sonuc(r.getOrDefault(emptyList()), if (r.isFailure) "Kaydedilemedi. Biraz sonra yeniden dene." else null) }
            yenile(app)
        }
    }

    /** "Tümünü sil" öncesi kopya: okuyucu verisi (ayar, yer imi, vurgu, not) ve kayıtlı pasajlar. */
    private fun yedekJson(v: tr.mehaz.app.core.database.Veritabani): String {
        val okuyucu = tr.mehaz.app.core.database.MiniJson.oku(OkuyucuVerisi(v).oku())
        val pasajlar = Defter(v).pasajlar().map { p ->
            linkedMapOf(
                "id" to p.id, "bk" to p.kitapId, "n" to p.sayfa.toDouble(), "t" to p.alinti,
                "marks" to p.isaretler.joinToString(",") { "${it.first}-${it.last + 1}" },
                "terms" to p.terimler, "ts" to p.zaman.toDouble(),
            )
        }
        val etiketler = Defter(v).run { yerImleri() + vurgular() + pasajlar() }.filter { it.etiketler.isNotEmpty() }
            .map { linkedMapOf("tur" to it.tur.name, "id" to it.id, "etiketler" to it.etiketler) }
        return tr.mehaz.app.core.database.MiniJson.yaz(linkedMapOf("okuyucu" to okuyucu, "pasajlar" to pasajlar, "etiketler" to etiketler))
    }

    private fun yedekYaz(app: Context, json: String) {
        val klasor = File(app.filesDir, "yedek").apply { mkdirs() }
        val hedef = File(klasor, "defterim-silme-${System.currentTimeMillis()}.json")
        val gecici = File(klasor, hedef.name + ".yaziliyor")
        gecici.writeText(json, Charsets.UTF_8)
        if (!gecici.renameTo(hedef)) throw java.io.IOException("yedek yerine taşınamadı")
    }

    private const val ETIKET = "Defterim"
}
