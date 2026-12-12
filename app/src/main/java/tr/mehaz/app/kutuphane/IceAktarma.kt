package tr.mehaz.app.kutuphane

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.kitap.IceAktarici
import tr.mehaz.app.core.database.kitap.IceAktarmaRaporu
import tr.mehaz.app.core.database.kitap.IptalEdildi
import tr.mehaz.app.core.database.kitap.KitapDosyasiHatasi
import tr.mehaz.app.core.database.kitap.KutuphaneOzeti
import tr.mehaz.app.core.database.kitap.kutuphaneOzeti
import java.io.File
import java.util.concurrent.Executors

/** Kitap Ekle ekranının durumu. */
sealed interface IceAktarmaDurumu {
    data object Bos : IceAktarmaDurumu
    data class Kopyalaniyor(val okunanBayt: Long, val toplamBayt: Long?) : IceAktarmaDurumu
    data object Taraniyor : IceAktarmaDurumu
    data class Aktariliyor(val kitapSirasi: Int, val kitapSayisi: Int, val kitapAdi: String, val sayfa: Int, val toplamSayfa: Int) : IceAktarmaDurumu
    data class Bitti(val rapor: IceAktarmaRaporu) : IceAktarmaDurumu
    data class Hata(val mesaj: String) : IceAktarmaDurumu
    data object IptalEdildiDurum : IceAktarmaDurumu
}

/**
 * Kütüphane.html içe aktarma işi (Görev 2.2c). Tek iş parçacığında çalışır; durum Compose'a
 * ana iş parçacığından yazılır. Ekrandan çıkılsa da iş sürer (uygulama açık kaldıkça).
 * Seçilen dosya önce uygulamanın özel alanına kopyalanır (özet bu sırada hesaplanır), iş bitince silinir.
 */
object IceAktarma {
    var durum: IceAktarmaDurumu by mutableStateOf(IceAktarmaDurumu.Bos)
        private set
    var ozet: KutuphaneOzeti? by mutableStateOf(null)
        private set

    val calisiyor: Boolean
        get() = durum is IceAktarmaDurumu.Kopyalaniyor || durum is IceAktarmaDurumu.Taraniyor || durum is IceAktarmaDurumu.Aktariliyor

    @Volatile private var iptalIstendi = false
    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())

    private fun yaz(d: IceAktarmaDurumu) = ana.post { durum = d }

    /** Kütüphanedeki kitap/sayfa sayılarını veritabanından yeniler. */
    fun ozetiYenile(context: Context) {
        val app = context.applicationContext
        isci.execute {
            val o = runCatching { KutuphaneDeposu.vt(app).kutuphaneOzeti() }
                .onFailure { Log.e(ETIKET, "Kütüphane özeti okunamadı", it) }
                .getOrNull()
            ana.post { ozet = o }
        }
    }

    fun iptal() {
        iptalIstendi = true
    }

    /** Kitap Ekle ekranından çıkınca (Görev 4.2c): başarılı sonuçlar kaybolur, eklenemeyenler kalır. */
    fun basarililariKaldir() {
        when (val d = durum) {
            is IceAktarmaDurumu.Bitti -> {
                val kalan = d.rapor.kitaplar.filter {
                    it.durum == tr.mehaz.app.core.database.kitap.KitapSonucu.Durum.HATA ||
                        it.durum == tr.mehaz.app.core.database.kitap.KitapSonucu.Durum.ATLANDI
                }
                durum = if (kalan.isEmpty()) IceAktarmaDurumu.Bos else IceAktarmaDurumu.Bitti(d.rapor.copy(kitaplar = kalan, temizlenenOge = 0, bilinmeyenBlok = 0))
            }
            IceAktarmaDurumu.IptalEdildiDurum -> durum = IceAktarmaDurumu.Bos
            else -> Unit
        }
    }

    fun baslat(context: Context, uri: Uri) {
        if (calisiyor) return
        if (GeriYuklemeIsi.calisiyor) {
            durum = IceAktarmaDurumu.Hata("Yedekten geri yükleme sürüyor; bitince yeniden deneyin.")
            return
        }
        val app = context.applicationContext
        iptalIstendi = false
        durum = IceAktarmaDurumu.Kopyalaniyor(0, null)
        isci.execute {
            val gecici = File(app.cacheDir, "ice-aktarma/kaynak.html")
            try {
                val toplam = app.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
                }
                // Geçici kopya (1×) + veritabanında açılmış sayfalar (yaklaşık 3×).
                val bosYer = minOf(app.cacheDir.usableSpace, app.getDatabasePath("x").parentFile?.usableSpace ?: Long.MAX_VALUE)
                if (toplam != null && toplam * 4 > bosYer) {
                    Sistem.olay(app, "ICE_AKTARMA_HATASI")
                    yaz(IceAktarmaDurumu.Hata("Telefonda yeterli boş yer yok: dosyanın yaklaşık dört katı kadar yer gerekir."))
                    return@execute
                }
                val ozet = app.contentResolver.openInputStream(uri)?.use { girdi ->
                    IceAktarici.kopyalaVeOzetle(girdi, gecici, { iptalIstendi }) { yaz(IceAktarmaDurumu.Kopyalaniyor(it, toplam)) }
                } ?: throw java.io.IOException("Dosya açılamadı")
                yaz(IceAktarmaDurumu.Taraniyor)
                val rapor = IceAktarici(KutuphaneDeposu.vt(app)).aktar(gecici, ozet, { iptalIstendi }) { i ->
                    yaz(IceAktarmaDurumu.Aktariliyor(i.kitapSirasi, i.kitapSayisi, i.kitapAdi, i.islenenSayfa, i.toplamSayfa))
                }
                if (rapor.eklenenKitap > 0) Sistem.olay(app, "KITAP_EKLENDI", mapOf("kitap" to rapor.eklenenKitap.toLong(), "sayfa" to rapor.eklenenSayfa.toLong()))
                if (rapor.kitaplar.any { it.durum == tr.mehaz.app.core.database.kitap.KitapSonucu.Durum.HATA }) Sistem.olay(app, "ICE_AKTARMA_HATASI")
                yaz(IceAktarmaDurumu.Bitti(rapor))
            } catch (e: IptalEdildi) {
                yaz(IceAktarmaDurumu.IptalEdildiDurum)
            } catch (e: KitapDosyasiHatasi) {
                Sistem.olay(app, "ICE_AKTARMA_HATASI")
                yaz(IceAktarmaDurumu.Hata(e.message ?: "Dosya okunamadı."))
            } catch (e: OutOfMemoryError) {
                Log.e(ETIKET, "İçe aktarma: bellek yetersiz", e)
                Sistem.olay(app, "ICE_AKTARMA_HATASI")
                yaz(IceAktarmaDurumu.Hata("Bellek yetersiz kaldı; içe aktarma durdu. Eklenen kitaplar korunur."))
            } catch (e: Exception) {
                Log.e(ETIKET, "İçe aktarma hatası", e)
                Sistem.olay(app, "ICE_AKTARMA_HATASI")
                yaz(IceAktarmaDurumu.Hata("Beklenmeyen bir sorun oldu, içe aktarma durdu. Eklenen kitaplar korunur."))
            } finally {
                gecici.delete()
                val o = runCatching { KutuphaneDeposu.vt(app).kutuphaneOzeti() }.getOrNull()
                ana.post { ozet = o }
                // Yeni kitaplar raflarda görünsün (Görev 2.3).
                Kitaplar.yenile(app)
                // Yeni kitaplar arama dizinine eklenir (Görev 3.1).
                AramaDizinleyici.baslat(app)
                tr.mehaz.app.anlam.AnlamDizinleyici.baslat(app)
            }
        }
    }

    fun raporuKapat() {
        if (!calisiyor) durum = IceAktarmaDurumu.Bos
    }

    private const val ETIKET = "MehazIceAktarma"
}
