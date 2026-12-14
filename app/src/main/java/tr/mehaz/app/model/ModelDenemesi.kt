package tr.mehaz.app.model

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.llm.BellekPlani
import tr.mehaz.app.llm.DilModeli
import tr.mehaz.app.llm.Gguf
import tr.mehaz.app.llm.LlamaCpp
import tr.mehaz.app.llm.ModelHatasi
import tr.mehaz.app.llm.ModelOzeti
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Model denemesi (Görev 6.1): GGUF dosyasını uygulamaya kopyalar, yükler, 10 Türkçe + 10 Arapça soruyla
 * hız, ilk belirteç, bellek ve ısıyı ölçer. Sonuçlar yalnız bellekte durur; kullanıcı raporu kopyalar ya da kaydeder.
 * Model dosyaları `files/modeller/deneme/` içindedir; yedeğe girmez, uygulama kaldırılınca silinir.
 */
object ModelDenemesi {
    private const val ETIKET = "MehazModelDeneme"
    private const val YAZILIYOR = ".kopyalaniyor"
    const val EN_COK = 256
    private const val YER_PAYI = 512L * 1024 * 1024

    sealed interface Durum {
        data object Bos : Durum
        data class Kopyalaniyor(val ad: String, val okunan: Long, val toplam: Long?) : Durum
        data class Yukleniyor(val ad: String) : Durum
        data class Calisiyor(val sira: Int, val toplam: Int, val soru: DenemeSorulari.Soru) : Durum
        data class Hata(val mesaj: String) : Durum
        data class Bilgi(val mesaj: String) : Durum
    }

    /** Bellek denetimi geçmedi: kullanıcıya rakamlarla gösterilir; "Yine de dene" ile yükleme yapılabilir. */
    data class BellekUyarisi(val dosya: File, val gereken: Long, val guvenliBos: Long)

    var durum: Durum by mutableStateOf(Durum.Bos)
        private set
    var dosyalar: List<File> by mutableStateOf(emptyList())
        private set
    var secili: File? by mutableStateOf(null)
    var baglam by mutableStateOf(4096)
    var isParcacigi by mutableStateOf(4)
    var bellekUyarisi: BellekUyarisi? by mutableStateOf(null)
        private set

    var ozet: ModelOzeti? by mutableStateOf(null)
        private set
    var yuklemeMs by mutableStateOf(0L)
        private set
    /** Sonuçların ait olduğu yükleme: model boşaltılsa ya da silinse de rapor bununla yazılır. */
    private data class Oturum(
        val ozet: ModelOzeti,
        val baglam: Int,
        val isParcacigi: Int,
        val yuklemeMs: Long,
        val once: CihazOlcumu,
        val sonra: CihazOlcumu,
    )
    private var oturum: Oturum? = null
    private var son: CihazOlcumu? = null
    /** Durum nesneleri arka plan iş parçacığından yazılır; listeler her seferinde yeni liste olarak atanır. */
    var sonuclar: List<SoruSonucu> by mutableStateOf(emptyList())
        private set
    var canliMetin by mutableStateOf("")
        private set

    val mesgul: Boolean
        get() = durum is Durum.Kopyalaniyor || durum is Durum.Yukleniyor || durum is Durum.Calisiyor

    /** Model Merkezi de aynı motoru kullanır: biri çalışırken öteki iş başlatmaz (aynı anda tek ağır model). */
    private val merkezMesgul: Boolean get() = tr.mehaz.app.model.merkez.ModelMerkezi.mesgul || tr.mehaz.app.mim.MimSohbet.motorMesgul

    /**
     * Model Merkezi motora başka model yükledi ya da bu modeli boşalttı: buradaki "yüklü" bilgisi düşer.
     * Sonuçlar ve rapor kalır (rapor kendi oturum bilgisiyle yazılır); soru çalıştırmak için yeniden yüklenir.
     */
    fun disaridanDegisti() {
        if (ozet != null) {
            ozet = null
            if (durum == Durum.Bos) durum = Durum.Bilgi("Modeller sayfası motoru kullandı; denemeye devam etmek için yeniden yükle.")
        }
    }

    private val isci = Executors.newSingleThreadExecutor()
    @Volatile private var iptalIstendi = false

    private fun klasor(context: Context) = File(context.filesDir, "modeller/deneme")

    /** Klasördeki modelleri listeler; yarım kalmış kopyaları siler. */
    fun yenile(context: Context) {
        val k = klasor(context)
        if (!mesgul) k.listFiles()?.filter { it.name.endsWith(YAZILIYOR) }?.forEach { it.delete() }
        val l = k.listFiles()?.filter { it.isFile && it.name.endsWith(".gguf", ignoreCase = true) }?.sortedBy { it.name }.orEmpty()
        dosyalar = l
        if (secili?.exists() != true) secili = l.firstOrNull()
    }

    fun iptal() {
        iptalIstendi = true
        DilModeli.iptal()
    }

    fun uyariyiKapat() {
        bellekUyarisi = null
    }

    fun bilgiyiKapat() {
        if (durum is Durum.Hata || durum is Durum.Bilgi) durum = Durum.Bos
    }

    // ───────────── Kopyalama ─────────────

    fun kopyala(context: Context, uri: Uri) {
        if (mesgul || merkezMesgul) return
        val app = context.applicationContext
        iptalIstendi = false
        val (ad, boyut) = adVeBoyut(app, uri)
        val hedefAd = guvenliAd(ad)
        durum = Durum.Kopyalaniyor(hedefAd, 0, boyut)
        isci.execute {
            val k = klasor(app)
            val gecici = File(k, hedefAd + YAZILIYOR)
            try {
                k.mkdirs()
                val hedef = File(k, hedefAd)
                if (hedef.exists()) throw ModelHatasi("Bu adla bir model zaten var: $hedefAd")
                val bos = StatFs(k.path).availableBytes
                if (boyut != null && boyut + YER_PAYI > bos) {
                    throw ModelHatasi("Yer yetmiyor: ${DenemeRaporu.gb(boyut)} gerekli, ${DenemeRaporu.gb(bos)} boş.")
                }
                val girdi = app.contentResolver.openInputStream(uri) ?: throw ModelHatasi("Dosya açılamadı.")
                girdi.use { g ->
                    val baslik = ByteArray(8)
                    var n = 0
                    while (n < 8) {
                        val r = g.read(baslik, n, 8 - n)
                        if (r < 0) break
                        n += r
                    }
                    if (!Gguf.basligiDogru(baslik)) throw ModelHatasi("Bu bir GGUF model dosyası değil.")
                    gecici.outputStream().use { c ->
                        c.write(baslik)
                        var okunan = 8L
                        val tampon = ByteArray(1 shl 20)
                        var son = 0L
                        while (true) {
                            if (iptalIstendi) throw IptalEdildi()
                            val r = g.read(tampon)
                            if (r < 0) break
                            c.write(tampon, 0, r)
                            okunan += r
                            if (okunan - son >= 32L * BellekPlani.MB) {
                                son = okunan
                                durum = Durum.Kopyalaniyor(hedefAd, okunan, boyut)
                                // Boyutu bilinmeyen dosya diski doldurmasın (kitaplar ve Defterim yazılabilsin).
                                if (StatFs(k.path).availableBytes < YER_PAYI) throw ModelHatasi("Telefonda yer kalmadı; kopya durduruldu.")
                            }
                        }
                        c.fd.sync()
                        if (boyut != null && okunan != boyut) throw ModelHatasi("Dosya eksik kopyalandı.")
                    }
                }
                if (!gecici.renameTo(hedef)) throw IOException("yeniden adlandırılamadı")
                durum = Durum.Bilgi("Kopyalandı: $hedefAd")
                secili = hedef
            } catch (e: IptalEdildi) {
                gecici.delete()
                durum = Durum.Bilgi("Kopyalama durduruldu.")
            } catch (e: ModelHatasi) {
                gecici.delete()
                durum = Durum.Hata(e.message ?: "Kopyalanamadı.")
            } catch (e: Exception) {
                Log.e(ETIKET, "kopyalama", e)
                gecici.delete()
                durum = Durum.Hata("Kopyalanamadı: ${e.javaClass.simpleName}")
            }
            yenile(app)
        }
    }

    fun sil(context: Context, dosya: File) {
        if (mesgul || merkezMesgul) return
        val app = context.applicationContext
        isci.execute {
            if (ozet?.dosyaAdi == dosya.name) {
                DilModeli.bosalt()
                ozet = null
            }
            dosya.delete()
            if (secili == dosya) secili = null
            yenile(app)
        }
    }

    // ───────────── Yükleme ─────────────

    /** [yineDe] true ise bellek denetimi geçmese de yüklenir (kullanıcı uyarıyı gördü). */
    fun yukle(context: Context, yineDe: Boolean = false) {
        val dosya = secili ?: return
        if (mesgul || merkezMesgul) return
        val app = context.applicationContext
        bellekUyarisi = null
        val once = CihazOlcumu.olc(app)
        if (!yineDe && !BellekPlani.sigar(dosya.length(), baglam, once.bosBellek, once.esik)) {
            bellekUyarisi = BellekUyarisi(dosya, BellekPlani.gereken(dosya.length(), baglam), BellekPlani.guvenliBos(once.bosBellek, once.esik))
            return
        }
        durum = Durum.Yukleniyor(dosya.name)
        val b = baglam
        val t = isParcacigi
        isci.execute {
            try {
                DilModeli.baslat(app)
                ozet = null
                sonuclar = emptyList()
                oturum = null
                canliMetin = ""
                val yuklemeOncesi = CihazOlcumu.olc(app)
                val (o, ms) = DilModeli.yukle(dosya, b, t)
                oturum = Oturum(o, b, t, ms, yuklemeOncesi, CihazOlcumu.olc(app))
                son = null
                yuklemeMs = ms
                ozet = o
                durum = Durum.Bos
            } catch (e: ModelHatasi) {
                durum = Durum.Hata(e.message ?: "Yüklenemedi.")
            } catch (e: OutOfMemoryError) {
                runCatching { DilModeli.bosalt() }
                durum = Durum.Hata("Bellek yetmedi.")
            } catch (e: Exception) {
                Log.e(ETIKET, "yükleme", e)
                durum = Durum.Hata("Yüklenemedi: ${e.javaClass.simpleName}")
            }
        }
    }

    fun bosalt() {
        if (mesgul || merkezMesgul) return
        isci.execute {
            runCatching { DilModeli.bosalt() }
            ozet = null
            durum = Durum.Bos
        }
    }

    // ───────────── Sorular ─────────────

    fun calistir(context: Context, sorular: List<DenemeSorulari.Soru>) {
        if (mesgul || merkezMesgul || ozet == null) return
        // Motorda başka model varsa (Model Merkezi yükledi) yanlış modelle ölçülmez.
        if (DilModeli.yukluDosya?.name != ozet?.dosyaAdi) {
            disaridanDegisti()
            return
        }
        val app = context.applicationContext
        iptalIstendi = false
        sonuclar = sonuclar.filter { s -> sorular.none { it.no == s.soru.no } }
        durum = Durum.Calisiyor(1, sorular.size, sorular.first())
        isci.execute {
            DilModeli.iptaliSifirla()
            if (iptalIstendi) DilModeli.iptal()
            for ((i, soru) in sorular.withIndex()) {
                if (iptalIstendi) break
                durum = Durum.Calisiyor(i + 1, sorular.size, soru)
                canliMetin = ""
                val sonuc = try {
                    val u = DilModeli.cevapla(soru.dil.sistem, soru.metin, EN_COK) { p -> canliMetin += p }
                    SoruSonucu(soru, u)
                } catch (e: ModelHatasi) {
                    SoruSonucu(soru, null, e.message)
                } catch (e: Exception) {
                    Log.e(ETIKET, "soru ${soru.no}", e)
                    SoruSonucu(soru, null, e.javaClass.simpleName)
                }
                sonuclar = (sonuclar + sonuc).sortedBy { it.soru.no }
                son = CihazOlcumu.olc(app)
            }
            canliMetin = ""
            durum = if (iptalIstendi) Durum.Bilgi("Durduruldu.") else Durum.Bos
            iptalIstendi = false
        }
    }

    // ───────────── Rapor ─────────────

    fun rapor(context: Context): String? {
        val o = oturum ?: return null
        if (sonuclar.isEmpty()) return null
        val pi = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        return DenemeRaporu.markdown(
            DenemeKaydi(
                cihaz = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} · ${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}",
                uygulamaSurumu = "${pi?.versionName ?: "?"} (${pi?.longVersionCode ?: "?"})",
                motor = "llama.cpp ${LlamaCpp.COMMIT.take(7)} (${LlamaCpp.TARIH})",
                ozet = o.ozet,
                baglam = o.baglam,
                isParcacigi = o.isParcacigi,
                enCok = EN_COK,
                yuklemeMs = o.yuklemeMs,
                yuklemeOncesi = o.once,
                yuklemeSonrasi = o.sonra,
                son = son,
                sonuclar = sonuclar,
            ),
        )
    }

    // ───────────── Yardımcılar ─────────────

    private class IptalEdildi : Exception()

    private fun adVeBoyut(context: Context, uri: Uri): Pair<String, Long?> {
        var ad = "model.gguf"
        var boyut: Long? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.let { ad = it }
                    if (!c.isNull(1)) boyut = c.getLong(1)
                }
            }
        }
        return ad to boyut?.takeIf { it > 0 }
    }

    /** Dosya adı yalnız harf, rakam, nokta, tire ve alt çizgi; uzantı .gguf. */
    fun guvenliAd(ad: String): String {
        val kok = ad.substringAfterLast('/').removeSuffix(".gguf").removeSuffix(".GGUF")
            .replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.', '_').take(120)
        return (kok.ifBlank { "model" }) + ".gguf"
    }
}
