package tr.mehaz.app.kutuphane

import tr.mehaz.app.core.database.kitap.SamileListesi
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.kitap.KitapSilme

/** Kütüphane › kapağa uzun bas › "Kaldır" (Görev 4.2c, K36): önce onay (sayılarla), sonra tek işlemde silme. */
object KitapSilmeIsi {
    sealed interface Durum {
        data object Kapali : Durum
        data class Onay(val idler: List<String>, val ozet: KitapSilme.Ozet, val ozgunBoyut: Long? = null) : Durum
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
            "Önce geri yüklemeyi bitir."
        else -> null
    }

    /** [idler]: bir kitap ya da bir eserin bütün ciltleri. */
    fun sor(context: Context, idler: List<String>) {
        val app = context.applicationContext
        mesgul()?.let { durum = Durum.Hata(it); return }
        KutuphaneDeposu.yazici.execute {
            val d = try {
                val s = KitapSilme(KutuphaneDeposu.vt(app))
                idler.mapNotNull { s.ozet(it) }.reduceOrNull { a, b ->
                    KitapSilme.Ozet(a.baslik, a.sayfa + b.sayfa, a.yerImi + b.yerImi, a.vurgu + b.vurgu, a.not + b.not, a.pasaj + b.pasaj, a.duzeltme + b.duzeltme)
                }?.let { o ->
                    Durum.Onay(idler, o, ozgunler(app, idler).sumOf { it.boyut }.takeIf { it > 0 })
                } ?: Durum.Hata("Kitap bulunamadı.")
            } catch (t: Throwable) {
                Log.e(ETIKET, "Silme özeti okunamadı", t)
                Durum.Hata("Kitap bilgisi okunamadı.")
            }
            ana.post { durum = d }
        }
    }

    /** Kitapların saklanan orijinalleri; çok ciltli eserin orijinali tek dosyadır. */
    private fun ozgunler(app: Context, idler: List<String>): List<OzgunDosya.Oge> = idler.mapNotNull { id ->
        KutuphaneDeposu.vt(app).tek("SELECT source_sha256, source_name, repo_path FROM book WHERE id=?", id) { s ->
            OzgunDosya.bul(app, s.metin(0)) ?: SamileListesi.kaynakNo(s.metin(1))?.let { OzgunDosya.samile(app, it) } ?: s.metin(2)?.let { OzgunDosya.depo(app, it) }
        }
    }.distinctBy { it.sha }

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
                val dal = KutuphaneDeposu.vt(app).tek("SELECT category FROM book WHERE id=?", onay.idler.first()) { it.metin(0) }
                val dosyalar = ozgunler(app, onay.idler)
                if (onay.idler.count { s.sil(it, kisiselDeSil) } == 0) {
                    Durum.Hata("Kitap bulunamadı; zaten silinmiş olabilir.")
                } else {
                    // 3.0.3 (K80): orijinal dosya yalnız istenirse silinir; kalırsa Orijinal dosyalar'da "Kaldırılanlar" altındadır.
                    for (o in dosyalar) {
                        // Başka cildi rafta duran eserin orijinali durur.
                        val kalan = o.samile?.let { no -> KutuphaneDeposu.vt(app).tek("SELECT count(*) FROM book WHERE source_name=?", SamileListesi.kaynakAdi(no)) { it.int(0) } }
                            ?: o.depo?.let { yol -> KutuphaneDeposu.vt(app).tek("SELECT count(*) FROM book WHERE repo_path=?", yol) { it.int(0) } } ?: 0
                        if (kalan > 0) continue
                        if (ozgunDeSil) OzgunDosya.sil(app, o.sha) else OzgunDosya.kitapSilindi(app, o.sha, onay.ozet.baslik, dal)
                    }
                    // Boşalan yer telefona geri verilir.
                    runCatching { s.kucult() }.onFailure { Log.w(ETIKET, "Küçültme yapılamadı", it) }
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
                if (sonuc == null) bildirim = "“${onay.ozet.baslik}” kaldırıldı."
            }
            Kitaplar.yenile(app)
            Defterim.yenile(app)
            IceAktarma.ozetiYenile(app)
            tr.mehaz.app.dizin.Dizinler.baslat(app)
        }
    }

    private const val ETIKET = "MehazKitapSilme"
}
