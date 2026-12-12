package tr.mehaz.app.model.merkez

import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Anlam modeli (rol "embedding", Görev 6.3a) içe aktarımında seçilen dosyaların sınıflanması ve manifesti.
 * Android'e bağlı değildir; birim testte denenir.
 *
 * Gerekenler: tek bir `.onnx` (EmbeddingGemma ONNX) ve onun `tokenizer.model` dosyası (SentencePiece).
 * Ağırlıkları ayrı dosyada olan ONNX (ör. `model.onnx_data`) için o dosya da seçilir; adı değiştirilmez, çünkü
 * ONNX dosyası onu adıyla bulur.
 */
object AnlamDosyalari {
    const val ROL = "embedding"
    const val MOTOR = "onnxruntime"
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

    private val VERI = Regex("(?i)\\.onnx[._]data(_\\d+)?$|\\.onnx\\.data$|_data$")
}
