package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.kitap.KitapSilme

/** Kütüphane › kapağa uzun bas › "Kitabı sil" (Görev 4.2c, K36): önce onay (sayılarla), sonra tek işlemde silme. */
object KitapSilmeIsi {
    sealed interface Durum {
        data object Kapali : Durum
        data class Onay(val id: String, val ozet: KitapSilme.Ozet) : Durum
        data class Siliniyor(val baslik: String) : Durum
        data class Hata(val mesaj: String) : Durum
    }

    var durum: Durum by mutableStateOf(Durum.Kapali)
        private set

    /** Son başarılı silmenin bildirimi (ekranda bir kez gösterilir). */
    var bildirim: String? by mutableStateOf(null)

    private val ana = Handler(Looper.getMainLooper())

    private fun mesgul(): String? = when {
        IceAktarma.calisiyor -> "Kitap ekleme sürüyor; bitince yeniden deneyin."
        YedekIsi.calisiyor -> "Yedek alma sürüyor; bitince yeniden deneyin."
        GeriYuklemeIsi.durum is GeriYuklemeDurumu.Calisiyor || GeriYuklemeIsi.durum is GeriYuklemeDurumu.Onizleme ->
            "Yedekten geri yükleme açık; önce onu bitirin veya vazgeçin."
        else -> null
    }

    fun sor(context: Context, id: String) {
        val app = context.applicationContext
        mesgul()?.let { durum = Durum.Hata(it); return }
        KutuphaneDeposu.yazici.execute {
            val d = try {
                KitapSilme(KutuphaneDeposu.vt(app)).ozet(id)?.let { Durum.Onay(id, it) } ?: Durum.Hata("Kitap bulunamadı.")
            } catch (t: Throwable) {
                Log.e(ETIKET, "Silme özeti okunamadı", t)
                Durum.Hata("Kitap bilgisi okunamadı.")
            }
            ana.post { durum = d }
        }
    }

    fun kapat() {
        if (durum !is Durum.Siliniyor) durum = Durum.Kapali
    }

    fun sil(context: Context, kisiselDeSil: Boolean) {
        val onay = durum as? Durum.Onay ?: return
        val app = context.applicationContext
        mesgul()?.let { durum = Durum.Hata(it); return }
        durum = Durum.Siliniyor(onay.ozet.baslik)
        // Okuyucunun bekleyen kayıtlarıyla aynı sırada; araya yazma girmez.
        KutuphaneDeposu.yazici.execute {
            val sonuc = try {
                KutuphaneDeposu.bekleyenleriYaz(app)
                val s = KitapSilme(KutuphaneDeposu.vt(app))
                val sha = KutuphaneDeposu.vt(app).tek("SELECT source_sha256 FROM book WHERE id=?", onay.id) { it.metin(0) }
                if (!s.sil(onay.id, kisiselDeSil)) {
                    Durum.Hata("Kitap bulunamadı; zaten silinmiş olabilir.")
                } else {
                    // Saklanan özgün PDF de silinir (K75).
                    if (sha != null) OzgunPdf.sil(app, sha)
                    // Boşalan yer dosyadan geri verilir; yer yetmezse atlanır (veri yine silinmiştir).
                    val klasor = KutuphaneDeposu.vt(app).dosya?.parentFile ?: app.filesDir
                    runCatching { s.kucult(klasor.usableSpace) }.onFailure { Log.w(ETIKET, "Küçültme yapılamadı", it) }
                    null
                }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Kitap silinemedi", t)
                Durum.Hata("Kitap silinemedi. Hiçbir şey değişmedi.")
            }
            ana.post {
                durum = sonuc ?: Durum.Kapali
                if (sonuc == null) Sistem.olay(app, "KITAP_SILINDI", mapOf("kisisel" to if (kisiselDeSil) 1L else 0L))
                else if (sonuc is Durum.Hata) Sistem.olay(app, "KITAP_SILME_HATASI")
                if (sonuc == null) bildirim = "“${onay.ozet.baslik}” silindi."
            }
            Kitaplar.yenile(app)
            Defterim.yenile(app)
            IceAktarma.ozetiYenile(app)
            tr.mehaz.app.dizin.Dizinler.baslat(app)
        }
    }

    private const val ETIKET = "MehazKitapSilme"
}
