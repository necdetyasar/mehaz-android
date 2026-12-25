package tr.mehaz.app.motor

import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.InputData
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ModelInfo
import com.google.ai.edge.litertlm.ResponseCallback
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.Session
import com.google.ai.edge.litertlm.SessionConfig
import java.io.File
import java.util.concurrent.CountDownLatch

/**
 * LiteRT-LM ile çalışan Dil modeli (3.7.0, K94): telefonun grafik çipinde, orada açılmazsa işlemcide. Sohbet kalıbını dosyanın
 * kendi şablonu kurar; metin, ham oturuma verilir. Böylece yarım cevap kaldığı yerden sürer ve ortak baş yeniden okunmaz. Ağ yok.
 */
@OptIn(ExperimentalApi::class)
internal class LitertDil private constructor(private val motor: Engine, dosya: File, override val grafik: Boolean, override val hizli: Boolean, private val kayit: GrafikKaydi) : DilModeli() {
    override val kunye = ModelKunyesi("litertlm", dosya.name, if (grafik) "Grafik çipi" else "İşlemci")

    private class Oturum(val o: Session, val ayar: SessionConfig) { var bellekte = "" }

    private val durdurKilidi = Any()
    @Volatile private var dur = false
    private var oturum: Oturum? = null
    private var kapali = false

    override fun okunan(): Int? = null
    override fun surdur() = synchronized(durdurKilidi) { dur = false }
    override fun durdur() = synchronized(durdurKilidi) {
        dur = true
        runCatching { oturum?.o?.takeIf { it.isAlive }?.cancelProcess() }
        Unit
    }

    override fun uret(mesajlar: List<Mesaj>, enCok: Int, sicaklik: Float, tohum: Int, akis: Akis?): String = synchronized(this) {
        check(!kapali) { "model kapalı" }
        if (dur) throw kesildi()
        // Isıtma: model açıldı; grafik çipi sistem metnini zaten bir saniyede okur.
        if (enCok <= 0) return ""
        try {
            val ayar = SessionConfig(
                samplerConfig = if (sicaklik <= 0f) SamplerConfig(1, 1.0, 1.0, 0) else SamplerConfig(40, 0.95, sicaklik.toDouble(), if (tohum >= 0) tohum else (System.nanoTime() and 0xFFFFFF).toInt()),
                maxOutputTokens = enCok, applyPromptTemplate = false,
            )
            val istem = istem(mesajlar)
            val eski = oturum
            // Önceki yazışmanın devamıysa yalnız yeni kısım okunur (örnekleme ayarı aynı kalmalı).
            val o = if (eski != null && eski.bellekte.isNotEmpty() && istem.startsWith(eski.bellekte) && istem.length > eski.bellekte.length && ayni(eski.ayar, ayar)) {
                eski
            } else {
                birak()
                Oturum(motor.createSession(ayar), ayar).also { y -> synchronized(durdurKilidi) { oturum = y } }
            }
            val yeni = istem.substring(o.bellekte.length)
            o.bellekte = ""
            val metin = akit(o.o, yeni, akis)
            o.bellekte = istem + metin
            kayit.calisti()
            metin
        } catch (t: ModelHatasi) {
            birak()
            throw t
        } catch (t: Exception) {
            birak()
            if (dur) throw kesildi()
            Log.e(ETIKET, "yazılamadı", t)
            throw ModelHatasi(if (DOLU.containsMatchIn(t.message.orEmpty())) SIGMADI else "Dil modeli yazarken hata verdi.")
        }
    }

    private fun ayni(a: SessionConfig, b: SessionConfig) =
        a.maxOutputTokens == b.maxOutputTokens && a.samplerConfig?.temperature == b.samplerConfig?.temperature && a.samplerConfig?.topK == b.samplerConfig?.topK

    /** Dosyanın sohbet şablonuyla kurulan istem; yarım cevap varsa sonuna eklenir. */
    private fun istem(l: List<Mesaj>): String {
        val yarim = l.last().takeIf { it.rol == Rol.MODEL }?.metin.orEmpty()
        val govde = (if (l.last().rol == Rol.MODEL) l.dropLast(1) else l).filter { it.rol != Rol.SISTEM }
        val sistem = l.filter { it.rol == Rol.SISTEM }.joinToString("\n\n") { it.metin }
        val ayar = ConversationConfig(
            systemInstruction = sistem.ifEmpty { null }?.let { Contents.of(isaretsiz(it)) },
            initialMessages = govde.dropLast(1).map { if (it.rol == Rol.MODEL) Message.model(isaretsiz(it.metin)) else Message.user(isaretsiz(it.metin)) },
            automaticToolCalling = false, prefillPrefaceOnInit = false,
        )
        // Yalnız metni kurar, hesap yapmaz. Oturum açıkken ikinci konuşma açılamayan motorda oturum bırakılıp yeniden denenir.
        fun kur() = motor.createConversation(ayar).use { it.renderMessageIntoString(Message.user(isaretsiz(govde.last().metin)), mapOf("enable_thinking" to false)) }
        val b = try { kur() } catch (t: Exception) { if (oturum == null) throw t; birak(); kur() }
        return b + isaretsiz(yarim)
    }

    private fun akit(o: Session, yeni: String, akis: Akis?): String {
        val sb = StringBuilder()
        val bitti = CountDownLatch(1)
        var hata: Throwable? = null
        var birakildi = false
        o.generateContentStream(listOf(InputData.Text(yeni)), object : ResponseCallback {
            override fun onNext(response: String) {
                if (birakildi) return
                sb.append(response)
                if (akis != null && !akis.parca(response.toByteArray())) {
                    birakildi = true
                    runCatching { o.cancelProcess() }
                }
            }
            override fun onDone() = bitti.countDown()
            override fun onError(throwable: Throwable) { hata = throwable; bitti.countDown() }
        })
        // Durdur, oturum daha başlarken geldiyse kaçmasın.
        if (dur) runCatching { o.cancelProcess() }
        bitti.await()
        if (dur || birakildi) throw kesildi()
        hata?.let { throw it as? Exception ?: ModelHatasi("Dil modeli yazarken hata verdi.") }
        return sb.toString()
    }

    private fun birak() {
        val o = synchronized(durdurKilidi) { oturum.also { oturum = null } } ?: return
        runCatching { o.o.close() }
    }

    override fun close() = synchronized(this) {
        if (!kapali) {
            kapali = true
            birak()
            motor.close()
        }
    }

    companion object {
        private const val ETIKET = "MehazLitert"
        private val DOLU = Regex("RESOURCE_EXHAUSTED|too long|exceed|maximum|context window", RegexOption.IGNORE_CASE)
        private val IMZA = "LITERTLM".toByteArray()

        fun mi(f: File): Boolean = runCatching { f.inputStream().use { it.readNBytes(IMZA.size) }.contentEquals(IMZA) }.getOrDefault(false)

        private fun kesildi() = ModelHatasi("Durduruldu.", durduruldu = true)

        /** Metindeki "<|", "|>" sohbet işareti sayılmasın: kullanıcı ya da kitap metni komut olamaz. */
        internal fun isaretsiz(s: String): String = s.replace("<|", "< |").replace("|>", "| >")

        fun ac(dosya: File, baglam: Int, isSayisi: Int, acilis: Acilis?): DilModeli {
            Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
            val kayit = GrafikKaydi.of(dosya)
            if (acilis?.ilerledi(0f) == false) throw kesildi()
            // Modelin çipe göre hazırlanmış hali: sonraki açılış hızlanır, bellekte ikinci kopya tutulmaz. Modelle birlikte silinir.
            val onbellek = File(dosya.parentFile, "onbellek").apply { mkdirs() }.absolutePath
            // Hızlı yazma (3.8.0, K95): dosyadaki küçük yardımcı birkaç kelimeyi önden tahmin eder, asıl model onaylar; cevap değişmez.
            // Uygulamayı kapatırsa ya da açılmazsa bir daha denenmez, model eskisi gibi çalışır.
            val hizKaydi = GrafikKaydi.hizli(dosya)
            if (hizKaydi.denenebilir() && hizlanir(dosya)) {
                val grafik = kayit.denenebilir()
                hizKaydi.deneniyor()
                try {
                    val b = if (grafik) Backend.GPU() else Backend.CPU(isSayisi)
                    val yer = if (grafik || dosya.parentFile!!.usableSpace > dosya.length()) onbellek else ":nocache"
                    return LitertDil(baslat(EngineConfig(dosya.absolutePath, b, maxNumTokens = baglam, cacheDir = yer), hizli = true), dosya, grafik, true, hizKaydi)
                } catch (t: Exception) {
                    Log.w(ETIKET, "hızlı yazma açılamadı", t)
                    hizKaydi.kapat()
                }
            }
            if (acilis?.ilerledi(0f) == false) throw kesildi()
            if (kayit.denenebilir()) {
                kayit.deneniyor()
                try {
                    return LitertDil(baslat(EngineConfig(dosya.absolutePath, Backend.GPU(), maxNumTokens = baglam, cacheDir = onbellek)), dosya, true, false, kayit)
                } catch (t: Exception) {
                    Log.w(ETIKET, "grafik çipinde açılamadı", t)
                    kayit.kapat()
                }
            }
            try {
                return LitertDil(baslat(EngineConfig(dosya.absolutePath, Backend.CPU(isSayisi), maxNumTokens = baglam, cacheDir = if (dosya.parentFile!!.usableSpace > dosya.length()) onbellek else ":nocache")), dosya, false, false, kayit)
            } catch (t: Exception) {
                Log.e(ETIKET, "açılamadı", t)
                throw ModelHatasi("Model açılamadı: dosya bozuk ya da bu model türü bu sürümde desteklenmiyor.")
            } catch (t: LinkageError) {
                throw ModelHatasi("Model motoru bu telefonda yüklenemedi.")
            }
        }

        private fun hizlanir(f: File) = runCatching { ModelInfo.from(f.absolutePath).use { it is ModelInfo.Llm && it.hasSpeculativeDecodingSupport() } }.getOrDefault(false)

        private fun baslat(a: EngineConfig, hizli: Boolean = false): Engine {
            // Bütün motorlar için ortak ayardır; Dil modeli zaten birer birer açılır.
            ExperimentalFlags.enableSpeculativeDecoding = hizli
            val e = Engine(a)
            try { e.initialize() } catch (t: Throwable) { runCatching { e.close() }; throw t }
            return e
        }
    }
}

/**
 * Grafik sürücüsü bozuksa uygulama uyarısız kapanabilir. Açmadan önce sayaç yazılır, ilk cevaptan sonra silinir; iki deneme
 * cevapsız kaldıysa ya da çıktı bozuksa model işlemcide çalışır.
 */
class GrafikKaydi(private val f: File) {
    private fun oku() = runCatching { f.readText().trim().toInt() }.getOrDefault(0)
    fun denenebilir(): Boolean = oku() < SINIR
    fun deneniyor() { runCatching { f.writeText("${oku() + 1}") } }
    fun calisti() { if (oku() in 1 until KAPALI) f.delete() }
    fun kapat() { runCatching { f.writeText("$KAPALI") } }

    companion object {
        private const val SINIR = 2
        private const val KAPALI = 9
        fun of(model: File) = GrafikKaydi(File(model.parentFile, "grafik"))
        /** Hızlı yazma için aynı sayaç (3.8.0, K95). */
        fun hizli(model: File) = GrafikKaydi(File(model.parentFile, "hizli"))
    }
}
