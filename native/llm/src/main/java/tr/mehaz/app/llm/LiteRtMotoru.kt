package tr.mehaz.app.llm

import android.os.SystemClock
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import java.io.File
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * İkinci yerel motor (1.22.0, K63): Google LiteRT-LM, `.litertlm` dosyaları için. Telefonda grafik işlemci (GPU)
 * varsa onu kullanır; açılamazsa aynı dosyayı işlemcide (CPU) açar. Cihaza göre seçilir, telefona özel ayar yoktur.
 * Ağ kullanmaz (bu sürümde indirme kodu yok; INTERNET izni CI'da denetlenir). Dışarıdan yalnız [DilModeli] çağırır,
 * onun kilidi altında; [iptal] kilitsiz çalışır.
 */
internal object LiteRtMotoru {
    private const val ETIKET = "MehazLiteRt"
    /** Bir cevabın bitmesi için üst sınır (takılırsa iş sonsuza dek beklemesin). */
    private const val EN_UZUN_DK = 15L

    private var motor: Engine? = null
    @Volatile private var konusma: Conversation? = null
    @Volatile private var iptalIstendi = false
    /** "GPU" ya da "CPU": hangi işlemcide açıldı (Model Merkezi ve ölçüm notu için). */
    @Volatile var arkaUc: String? = null
        private set
    private var baglam = 0

    val yuklu: Boolean get() = motor != null

    /** Dosya `.litertlm` mi (ilk 8 bayt "LITERTLM"). */
    fun dosyaMi(dosya: File): Boolean = runCatching {
        dosya.inputStream().use { val b = ByteArray(8); it.read(b) == 8 && String(b, Charsets.US_ASCII) == "LITERTLM" }
    }.getOrDefault(false)

    fun yukle(dosya: File, baglamIstek: Int, isParcacigi: Int, onbellek: File?): ModelOzeti {
        bosalt()
        if (!dosyaMi(dosya)) throw ModelHatasi("Model açılamadı: dosya .litertlm biçiminde değil.")
        var son: Throwable? = null
        // Önce GPU; açılamazsa CPU. Sıra her telefonda aynı, sonuç telefona göre değişir.
        for (b in listOf<Backend>(Backend.GPU(), Backend.CPU(threadCount = isParcacigi))) {
            var e: Engine? = null
            try {
                e = Engine(EngineConfig(modelPath = dosya.absolutePath, backend = b, maxNumTokens = baglamIstek, cacheDir = onbellek?.absolutePath))
                e.initialize()
                motor = e
                arkaUc = b.name
                baglam = baglamIstek
                Log.i(ETIKET, "açıldı: ${b.name}")
                break
            } catch (t: Throwable) {
                Log.w(ETIKET, "${b.name} açılamadı", t)
                son = t
                runCatching { e?.close() }
            }
        }
        if (motor == null) {
            val oom = son is OutOfMemoryError || (son?.message ?: "").contains("memory", ignoreCase = true)
            throw ModelHatasi(
                if (oom) "Model belleğe sığmadı (bağlam: $baglamIstek)." else "Model açılamadı: bu .litertlm dosyası bu cihazda çalışmadı.",
                bellekHatasi = oom,
            )
        }
        return ModelOzeti(
            dosyaAdi = dosya.name,
            aciklama = "LiteRT-LM · ${arkaUc ?: "?"}",
            mimari = "litert-lm",
            ad = dosya.nameWithoutExtension,
            bayt = dosya.length(),
            parametre = 0,
            egitimBaglami = 0,
            baglam = baglamIstek,
            sablonVar = true,
        )
    }

    fun iptaliSifirla() {
        iptalIstendi = false
    }

    fun iptal() {
        iptalIstendi = true
        runCatching { konusma?.cancelProcess() }
    }

    fun bosalt() {
        runCatching { konusma?.close() }
        konusma = null
        runCatching { motor?.close() }
        motor = null
        arkaUc = null
    }

    /**
     * Bir tur: [turlar] eskiden yeniye, sonuncusu kullanıcının. Önceki turlar sohbetin başlangıç mesajları olur.
     * Bağlama sığmayacak en eski turlar atılır (kaba ölçü: ~3 harf = 1 belirteç). [onek] verilirse ("Devam et")
     * modelin yarım cevabı son model turu olarak verilir ve devamı istenir.
     */
    fun sohbet(sistem: String, turlar: List<DilModeli.Tur>, enCok: Int, onek: String, tohum: Int, parca: (String) -> Unit): UretimOlcumu {
        val e = motor ?: throw ModelHatasi("Model yüklü değil.")
        val t0 = SystemClock.elapsedRealtime()
        var gecmis = turlar.dropLast(1)
        var soru = turlar.last().metin
        if (onek.isNotEmpty()) {
            gecmis = gecmis + DilModeli.Tur(true, soru) + DilModeli.Tur(false, onek)
            soru = "Kaldığın yerden, tekrar etmeden devam et."
        }
        val butce = ((baglam - enCok).coerceAtLeast(256)) * 3
        var atilan = 0
        fun boy() = sistem.length + soru.length + gecmis.sumOf { it.metin.length }
        while (gecmis.isNotEmpty() && boy() > butce) {
            gecmis = gecmis.drop(1)
            atilan++
        }
        // Şablon kullanıcıyla başlar.
        while (gecmis.isNotEmpty() && !gecmis.first().kullanici) { gecmis = gecmis.drop(1); atilan++ }
        if (boy() > butce) throw ModelHatasi("Soru bağlama sığmadı.")
        if (iptalIstendi) return UretimOlcumu(0, 0, null, 0, "", iptal = true)

        val k = e.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(sistem),
                initialMessages = gecmis.map { if (it.kullanici) Message.user(it.metin) else Message.model(it.metin) },
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.3, seed = if (tohum >= 0) tohum else 0),
                maxOutputToken = enCok,
                thinkingConfig = ThinkingConfig(enableThinking = false),
            ),
        )
        konusma = k
        val metin = StringBuilder()
        var parcaSayisi = 0
        var ilk: Long? = null
        var tSon = t0
        var hata: Throwable? = null
        var iptalOldu = false
        val bitti = CountDownLatch(1)
        try {
            if (iptalIstendi) return UretimOlcumu(0, 0, null, 0, "", iptal = true)
            k.sendMessageAsync(
                Message.user(soru),
                object : MessageCallback {
                    override fun onMessage(message: Message) {
                        val s = message.toString()
                        if (s.isEmpty()) return
                        val simdi = SystemClock.elapsedRealtime()
                        if (ilk == null) ilk = simdi - t0
                        tSon = simdi
                        parcaSayisi++
                        metin.append(s)
                        parca(s)
                    }
                    override fun onDone() { bitti.countDown() }
                    override fun onError(throwable: Throwable) {
                        if (throwable is CancellationException) iptalOldu = true else hata = throwable
                        bitti.countDown()
                    }
                },
                maxOutputToken = enCok,
            )
            if (!bitti.await(EN_UZUN_DK, TimeUnit.MINUTES)) {
                runCatching { k.cancelProcess() }
                throw ModelHatasi("Cevap çok uzun sürdü; durduruldu.")
            }
        } finally {
            konusma = null
            runCatching { k.close() }
        }
        hata?.let {
            Log.e(ETIKET, "üretim", it)
            if (metin.isEmpty()) throw ModelHatasi("Cevap üretilirken model hata verdi.")
        }
        val iptalEdildi = iptalOldu || iptalIstendi
        val soruBelirteci = (boy() / 3).coerceAtLeast(1)
        val ilkMs = ilk
        return UretimOlcumu(
            soruBelirteci = soruBelirteci,
            uretilenBelirtec = parcaSayisi,
            ilkBelirtecMs = ilkMs,
            toplamMs = tSon - t0,
            metin = metin.toString(),
            iptal = iptalEdildi,
            uretimMs = if (ilkMs != null) tSon - (t0 + ilkMs) else 0,
            soruIslemeMs = ilkMs ?: (tSon - t0),
            sinirdaKesildi = !iptalEdildi && parcaSayisi >= enCok,
            atilanMesaj = atilan,
        )
    }
}
