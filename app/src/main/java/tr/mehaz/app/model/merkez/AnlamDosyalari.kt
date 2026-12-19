package tr.mehaz.app.model.merkez

import tr.mehaz.app.llm.LlamaCpp
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Anlam modeli (rol "embedding", Görev 6.3a) içe aktarımında seçilen dosyaların sınıflanması ve manifesti.
 * Android'e bağlı değildir; birim testte denenir.
 *
 * Gerekenler: tek bir `.onnx` (EmbeddingGemma ONNX) ve onun `tokenizer.model` dosyası (SentencePiece).
 * Ağırlıkları ayrı dosyada olan ONNX (ör. `model.onnx_data`) için o dosya da seçilir; adı değiştirilmez, çünkü
 * ONNX dosyası onu adıyla bulur.
 *
 * 1.13.0 (K52): ya da tek bir EmbeddingGemma `.gguf` dosyası (llama.cpp ile çalışır; belirteçleyici dosyanın içindedir).
 * 1.25.0 (K68): ya da tek bir Qwen3-Embedding `.gguf` dosyası.
 */
object AnlamDosyalari {
    const val ROL = "embedding"
    const val MOTOR = "onnxruntime"
    const val MOTOR_LLAMA = "llama.cpp"
    /** llama.cpp ile kabul edilen anlam modeli mimarisi: istem kalıpları ([GemmaIstemleri]) bu modele göredir. */
    const val GGUF_MIMARI = "gemma-embedding"
    /** Gradle'daki sabit sürümle aynı (libs.versions.toml `onnxruntime`). */
    const val MOTOR_SURUMU = "1.28.0"
    const val AMAC_MODEL = "model"
    const val AMAC_VERI = "weights"
    const val AMAC_BELIRTECLEYICI = "tokenizer"
    const val EN_BUYUK_BELIRTECLEYICI = 64L * 1024 * 1024
    const val EN_BUYUK_TOPLAM = 4L * 1024 * 1024 * 1024

    data class Secilen(val ad: String, val boyut: Long?)

    /** Sınıflanmış dosyalar; [ad] uygulamada saklanacak güvenli ad. */
    data class Plan(val model: Pair<Secilen, String>, val veri: List<Pair<Secilen, String>>, val belirtecleyici: Pair<Secilen, String>) {
        val hepsi: List<Pair<Secilen, String>> get() = listOf(model) + veri + belirtecleyici
        val toplam: Long? get() = hepsi.map { it.first.boyut }.let { l -> if (l.any { it == null }) null else l.sumOf { it!! } }
    }

    /** Dosya adı uygulamada: harf, rakam, nokta, tire, alt çizgi (ONNX'in veri dosyası adları bu biçimdedir). */
    fun guvenliAd(ad: String): String =
        ad.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.', '_').take(150).ifBlank { "dosya" }

    /**
     * Seçim bir GGUF anlam modeli mi: tek bir `.gguf` ise o dosya, hiç `.gguf` yoksa null (ONNX yolu).
     * `.gguf` başka dosyalarla ya da birden çok seçildiyse açıklamalı hata.
     */
    fun ggufSecimi(secilen: List<Secilen>): Result<Secilen?> = runCatching {
        val gguf = secilen.filter { it.ad.endsWith(".gguf", ignoreCase = true) }
        when {
            gguf.isEmpty() -> null
            secilen.size == 1 -> gguf.single()
            else -> throw IllegalArgumentException("GGUF anlam modeli tek dosyadır; yalnız .gguf dosyasını seç.")
        }
    }

    /**
     * 1.25.0 (K68): ikinci anlam modeli Qwen3-Embedding. Mimarisi sohbet modeliyle aynıdır ("qwen3"); anlam modeli
     * olduğu adından anlaşılır (model adında ya da dosya adında "embedding").
     */
    const val GGUF_MIMARI_QWEN = "qwen3"

    /** Bu GGUF bir anlam modeli mi (EmbeddingGemma ya da Qwen3-Embedding)? */
    fun ggufAnlamMi(mimari: String?, modelAdi: String?, dosyaAdi: String?): Boolean = when (mimari) {
        GGUF_MIMARI -> true
        GGUF_MIMARI_QWEN -> listOfNotNull(modelAdi, dosyaAdi).any { it.contains("embedding", ignoreCase = true) }
        else -> false
    }

    /** Qwen3-Embedding mi (istem kalıbı ve yerel tarafta son belirteç havuzlaması buna göre). */
    fun qwenMi(mimari: String?): Boolean = mimari == GGUF_MIMARI_QWEN

    /** GGUF başlığına göre reddetme sebebi (kullanıcıya gösterilir) ya da null (kabul). */
    fun ggufRedSebebi(b: GgufBilgisi, dosyaAdi: String? = null): String? = when {
        b.mimari == null -> "Model dosyasında mimari bilgisi yok; bu dosya kullanılamaz."
        !ggufAnlamMi(b.mimari, b.ad, dosyaAdi) ->
            "Bu GGUF bir anlam modeli değil (mimari: ${b.mimari}). Anlam modeli olarak EmbeddingGemma ya da Qwen3-Embedding GGUF eklenir."
        else -> null
    }

    /** GGUF anlam modeli manifesti (llama.cpp). */
    fun ggufManifest(
        ad: String,
        sha256: String,
        bayt: Long,
        b: GgufBilgisi,
        boyut: Int,
        simdi: Instant = Instant.now(),
    ): ModelManifesti = ModelManifesti(
        modelId = ModelManifesti.kimlikUret(ad, sha256),
        role = ROL,
        engine = MOTOR_LLAMA,
        engineVersion = LlamaCpp.COMMIT,
        name = (b.ad ?: ad.substringBeforeLast('.')).take(256).ifBlank { "Anlam modeli" },
        format = "GGUF",
        architecture = b.mimari,
        quantization = b.niceleme,
        contextCapacity = b.baglamKapasitesi,
        files = listOf(ModelManifesti.Dosya(ad, sha256, bayt, AMAC_MODEL)),
        license = b.lisans,
        licenseNotes = null,
        origin = null,
        importedAt = simdi.truncatedTo(ChronoUnit.SECONDS).toString(),
        embeddingDimension = boyut,
    )

    /** Seçimi sınıflar; eksik ya da tanınmayan dosya varsa kullanıcıya gösterilecek sebep ([Result.failure] içinde). */
    fun planla(secilen: List<Secilen>): Result<Plan> = runCatching {
        if (secilen.isEmpty()) throw IllegalArgumentException("Dosya seçilmedi.")
        val modeller = secilen.filter { it.ad.endsWith(".onnx", ignoreCase = true) }
        val belirtecleyiciler = secilen.filter { it.ad.endsWith(".model", ignoreCase = true) }
        val veriler = secilen.filter { s -> s !in modeller && s !in belirtecleyiciler && VERI.containsMatchIn(s.ad) }
        val taninmayan = secilen - modeller.toSet() - belirtecleyiciler.toSet() - veriler.toSet()
        if (taninmayan.isNotEmpty()) {
            throw IllegalArgumentException("Tanınmayan dosya: ${taninmayan.joinToString { it.ad }}. Yalnız .onnx, varsa .onnx_data ve tokenizer.model seç.")
        }
        if (modeller.size != 1) {
            throw IllegalArgumentException(if (modeller.isEmpty()) "ONNX model dosyası (.onnx) seçilmedi." else "Birden çok .onnx seçildi; bir model seç.")
        }
        if (belirtecleyiciler.size != 1) {
            throw IllegalArgumentException(if (belirtecleyiciler.isEmpty()) "tokenizer.model seçilmedi (modelle aynı klasörde)." else "Birden çok .model dosyası seçildi.")
        }
        val b = belirtecleyiciler.single()
        if (b.boyut != null && b.boyut > EN_BUYUK_BELIRTECLEYICI) throw IllegalArgumentException("tokenizer.model beklenenden büyük; doğru dosya mı?")
        val adlar = HashSet<String>()
        fun ad(s: Secilen): Pair<Secilen, String> {
            val a = guvenliAd(s.ad)
            if (!adlar.add(a.lowercase())) throw IllegalArgumentException("Aynı adlı iki dosya: $a")
            if (a != s.ad.substringAfterLast('/') && s in veriler) {
                throw IllegalArgumentException("Veri dosyasının adı değiştirilmeden saklanamıyor: ${s.ad}")
            }
            return s to a
        }
        val plan = Plan(ad(modeller.single()), veriler.map { ad(it) }, ad(b))
        plan.toplam?.let { if (it > EN_BUYUK_TOPLAM) throw IllegalArgumentException("Model dosyaları çok büyük (4 GB üstü); anlam modeli için küçük sürümünü seç.") }
        plan
    }

    /** Kopyalanıp özeti doğrulanmış dosyalarla manifest. [dosyalar]: (saklanan ad, sha256, bayt, amaç), modelle başlar. */
    fun manifest(
        dosyalar: List<ModelManifesti.Dosya>,
        boyut: Int,
        simdi: Instant = Instant.now(),
    ): ModelManifesti {
        val model = dosyalar.first()
        require(model.purpose == AMAC_MODEL)
        val ad = model.path.substringBeforeLast('.').take(256).ifBlank { "Anlam modeli" }
        return ModelManifesti(
            modelId = ModelManifesti.kimlikUret(model.path, model.sha256),
            role = ROL,
            engine = MOTOR,
            engineVersion = MOTOR_SURUMU,
            name = ad,
            format = "ONNX",
            architecture = null,
            quantization = niceleme(model.path),
            contextCapacity = null,
            files = dosyalar,
            // Lisans dosyadan okunamaz; uydurulmaz (EmbeddingGemma: Gemma kullanım şartları — kullanıcı modeli indirirken kabul eder).
            license = null,
            licenseNotes = null,
            origin = null,
            importedAt = simdi.truncatedTo(ChronoUnit.SECONDS).toString(),
            embeddingDimension = boyut,
        )
    }

    /** Dosya adından niceleme ipucu (onnx-community adlandırması); bilinmiyorsa null. */
    fun niceleme(ad: String): String? {
        val k = ad.lowercase().substringBeforeLast('.')
        return when {
            k.endsWith("_q4f16") -> "q4f16"
            k.endsWith("_q4") -> "q4"
            k.endsWith("_quantized") || k.endsWith("_int8") -> "int8"
            k.endsWith("_uint8") -> "uint8"
            k.endsWith("_fp16") -> "fp16"
            k.endsWith("_bnb4") -> "bnb4"
            else -> null
        }
    }

    /**
     * ONNX dosyasının ağırlıklarını aradığı ayrı veri dosyalarının adları (TensorProto.external_data "location").
     * Dosyanın yalnız yapısı okunur; ağırlık baytları atlanır (büyük tek dosyalı modelde de hızlı).
     * Bozuk dosyada [IllegalArgumentException].
     */
    fun disVeriAdlari(onnx: File): Set<String> = onnx.inputStream().use { disVeriAdlari(it, onnx.length()) }

    fun disVeriAdlari(girdi: InputStream, uzunluk: Long): Set<String> {
        val o = AkisOkuyucu(BufferedInputStream(girdi, 1 shl 16))
        val adlar = LinkedHashSet<String>()
        // ModelProto.graph = 7 → GraphProto.initializer = 5 → TensorProto.external_data = 13 → key/value
        o.alanlar(uzunluk) { alan, tur ->
            if (alan == 7 && tur == 2) {
                o.icine { a2, t2 ->
                    if (a2 == 5 && t2 == 2) {
                        o.icine { a3, t3 ->
                            if (a3 == 13 && t3 == 2) {
                                var anahtar: String? = null
                                var deger: String? = null
                                o.icine { a4, t4 ->
                                    when {
                                        a4 == 1 && t4 == 2 -> anahtar = o.metin()
                                        a4 == 2 && t4 == 2 -> deger = o.metin()
                                        else -> o.atla(t4)
                                    }
                                    true
                                }
                                if (anahtar == "location") deger?.let { adlar += it }
                            } else o.atla(t3)
                            true
                        }
                    } else o.atla(t2)
                    true
                }
            } else o.atla(tur)
            true
        }
        return adlar
    }

    /** Seçilen dosyalar arasında bulunmayan veri dosyaları; ad güvenli değilse (klasör, "..") hata. */
    fun eksikVeriler(gerekli: Set<String>, saklananlar: Collection<String>): List<String> {
        gerekli.forEach { require('/' !in it && '\\' !in it && it != ".." && it.isNotBlank()) { "ONNX dosyası uygulama dışında bir yere işaret ediyor; bu model eklenemez." } }
        return gerekli.filter { it !in saklananlar }
    }

    private class AkisOkuyucu(private val g: InputStream) {
        var pos = 0L
            private set

        private fun bayt(): Int {
            val b = g.read()
            require(b >= 0) { "ONNX dosyası beklenenden kısa." }
            pos++
            return b
        }

        fun varint(): Long {
            var s = 0L
            var k = 0
            while (true) {
                require(k < 64) { "ONNX dosyası bozuk." }
                val b = bayt()
                s = s or ((b and 0x7F).toLong() shl k)
                if (b < 0x80) return s
                k += 7
            }
        }

        fun uzunluk(): Long = varint().also { require(it >= 0) { "ONNX dosyası bozuk." } }

        fun atlaBayt(n: Long) {
            var kalan = n
            while (kalan > 0) {
                val a = g.skip(kalan)
                if (a <= 0) { bayt(); kalan-- } else { kalan -= a; pos += a }
            }
        }

        fun metin(): String {
            val n = uzunluk()
            require(n <= 4096) { "ONNX dosyası bozuk." }
            val b = ByteArray(n.toInt())
            var i = 0
            while (i < b.size) {
                val r = g.read(b, i, b.size - i)
                require(r > 0) { "ONNX dosyası beklenenden kısa." }
                i += r
            }
            pos += n
            return String(b, Charsets.UTF_8)
        }

        fun atla(tur: Int) {
            when (tur) {
                0 -> varint()
                1 -> atlaBayt(8)
                2 -> atlaBayt(uzunluk())
                5 -> atlaBayt(4)
                else -> throw IllegalArgumentException("ONNX dosyası okunamadı (tanınmayan alan türü $tur).")
            }
        }

        /** Uzunluk önekli iç mesajın alanları. */
        fun icine(blok: (Int, Int) -> Boolean) {
            val n = uzunluk()
            alanlar(pos + n, blok)
        }

        /** [son] konumuna kadar alanları sırayla verir; blok alanı tüketmeli (okumalı ya da [atla]). */
        fun alanlar(son: Long, blok: (Int, Int) -> Boolean) {
            while (pos < son) {
                val e = varint()
                val alan = (e ushr 3).toInt()
                val tur = (e and 7).toInt()
                require(alan > 0) { "ONNX dosyası bozuk." }
                if (!blok(alan, tur)) return
            }
            require(pos == son) { "ONNX dosyası bozuk." }
        }
    }

    private val VERI = Regex("(?i)\\.onnx[._]data(_\\d+)?$|\\.onnx\\.data$|_data$")
}
