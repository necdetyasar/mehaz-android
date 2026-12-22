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
        data class Onay(val id: String, val ozet: KitapSilme.Ozet, val ozgunBoyut: Long? = null) : Durum
        data class Siliniyor(val baslik: String) : Durum
        data class Hata(val mesaj: String) : Durum
    }

    var durum: Durum by mutableStateOf(Durum.Kapali)
        private set

    /** Son başarılı silmenin bildirimi (ekranda bir kez gösterilir). */
    var bildirim: String? by mutableStateOf(null)

    private val ana = Handler(Looper.getMainLooper())

    private fun mesgul(): String? = when {
        IceAktarma.mesgul -> "Kitap ekleme sürüyor; bitince yeniden deneyin."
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
                KitapSilme(KutuphaneDeposu.vt(app)).ozet(id)?.let { o ->
                    val sha = KutuphaneDeposu.vt(app).tek("SELECT source_sha256 FROM book WHERE id=?", id) { it.metin(0) }
                    Durum.Onay(id, o, OzgunDosya.bul(app, sha)?.boyut)
                } ?: Durum.Hata("Kitap bulunamadı.")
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

    fun sil(context: Context, kisiselDeSil: Boolean, ozgunDeSil: Boolean) {
        val onay = durum as? Durum.Onay ?: return
        val app = context.applicationContext
        mesgul()?.let { durum = Durum.Hata(it); return }
        durum = Durum.Siliniyor(onay.ozet.baslik)
        // Okuyucunun bekleyen kayıtlarıyla aynı sırada; araya yazma girmez.
        KutuphaneDeposu.yazici.execute {
            val sonuc = try {
                KutuphaneDeposu.bekleyenleriYaz(app)
                val s = KitapSilme(KutuphaneDeposu.vt(app))
                val (sha, dal) = KutuphaneDeposu.vt(app).tek("SELECT source_sha256, category FROM book WHERE id=?", onay.id) { it.metin(0) to it.metin(1) } ?: (null to null)
                if (!s.sil(onay.id, kisiselDeSil)) {
                    Durum.Hata("Kitap bulunamadı; zaten silinmiş olabilir.")
                } else {
                    // 3.0.3 (K80): orijinal dosya yalnız istenirse silinir; kalırsa Orijinal dosyalar'da "Kitabı silinmiş" altındadır.
                    if (sha != null) { if (ozgunDeSil) OzgunDosya.sil(app, sha) else OzgunDosya.kitapSilindi(app, sha, onay.ozet.baslik, dal) }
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
