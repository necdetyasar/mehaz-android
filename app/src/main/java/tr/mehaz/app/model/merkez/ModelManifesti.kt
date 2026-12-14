package tr.mehaz.app.model.merkez

import tr.mehaz.app.core.database.MiniJson

/**
 * Model manifesti v1 (`docs/04_MIMARI/semalar/model-manifest.schema.json`). Her model kendi klasöründe
 * `manifest.json` ile kayıtlıdır; model listesi koda gömülmez. Bilinmeyen alan null kalır (uydurma yok).
 */
data class ModelManifesti(
    val modelId: String,
    val role: String,
    val engine: String,
    val engineVersion: String,
    val name: String,
    val format: String,
    val architecture: String?,
    val quantization: String?,
    val contextCapacity: Int?,
    val files: List<Dosya>,
    val license: String?,
    val licenseNotes: String?,
    val origin: String?,
    val importedAt: String?,
    val embeddingDimension: Int? = null,
    val sampleRateHz: Int? = null,
    val languages: List<String> = emptyList(),
) {
    data class Dosya(val path: String, val sha256: String, val bytes: Long, val purpose: String?)

    /** Modelin asıl ağırlık dosyası (ilk dosya). */
    val anaDosya: Dosya get() = files.first()
    val toplamBayt: Long get() = files.sumOf { it.bytes }

    init {
        require(KIMLIK.matches(modelId)) { "modelId" }
        require(role in ROLLER) { "role" }
        require(engine in MOTORLAR) { "engine" }
        require(engineVersion.isNotEmpty()) { "engineVersion" }
        require(name.isNotEmpty() && name.length <= 256) { "name" }
        require(format in BICIMLER) { "format" }
        require(contextCapacity == null || contextCapacity >= 1) { "contextCapacity" }
        require(embeddingDimension == null || embeddingDimension >= 1) { "embeddingDimension" }
        require(sampleRateHz == null || sampleRateHz >= 8000) { "sampleRateHz" }
        require(files.isNotEmpty()) { "files" }
        files.forEach { f ->
            require(guvenliYol(f.path)) { "files.path" }
            require(OZET.matches(f.sha256)) { "files.sha256" }
            require(f.bytes >= 1) { "files.bytes" }
        }
    }

    fun json(): String = MiniJson.yaz(
        linkedMapOf<String, Any?>(
            "schemaVersion" to 1,
            "modelId" to modelId,
            "role" to role,
            "engine" to engine,
            "engineVersion" to engineVersion,
            "name" to name,
            "format" to format,
            "architecture" to architecture,
            "quantization" to quantization,
            "contextCapacity" to contextCapacity,
            "embeddingDimension" to embeddingDimension,
            "sampleRateHz" to sampleRateHz,
            "languages" to languages,
            "files" to files.map { linkedMapOf<String, Any?>("path" to it.path, "sha256" to it.sha256, "bytes" to it.bytes, "purpose" to it.purpose) },
            "license" to license,
            "licenseNotes" to licenseNotes,
            "origin" to origin,
            "importedAt" to importedAt,
        ),
    )

    companion object {
        val ROLLER = setOf("llm", "embedding", "reranker", "stt", "tts", "vad", "quran_asr", "ocr")
        val MOTORLAR = setOf("llama.cpp", "litert-lm", "onnxruntime", "sherpa-onnx", "tesseract")
        val BICIMLER = setOf("GGUF", "ONNX", "traineddata", "other")
        val KIMLIK = Regex("^[a-z0-9][a-z0-9._-]{0,127}$")
        val OZET = Regex("^[a-f0-9]{64}$")
        private val ALANLAR = setOf(
            "schemaVersion", "modelId", "role", "engine", "engineVersion", "name", "format", "architecture",
            "quantization", "contextCapacity", "embeddingDimension", "sampleRateHz", "languages", "files",
            "license", "licenseNotes", "origin", "importedAt",
        )

        /** Klasör içindeki göreli dosya adı: alt klasör, "..", gizli dosya yok. */
        fun guvenliYol(yol: String): Boolean =
            yol.isNotEmpty() && yol.length <= 200 && !yol.startsWith('.') && yol.none { it == '/' || it == '\\' || it.code < 32 }

        /** Şemaya uymayan manifest [IllegalArgumentException] verir (kayıt listede görünmez). */
        fun coz(metin: String): ModelManifesti {
            val m = MiniJson.oku(metin) as? Map<*, *> ?: throw IllegalArgumentException("nesne değil")
            require(m.keys.all { it in ALANLAR }) { "bilinmeyen alan" }
            require(sayi(m["schemaVersion"]) == 1L) { "schemaVersion" }
            fun s(k: String): String = m[k] as? String ?: throw IllegalArgumentException(k)
            fun sn(k: String): String? = m[k]?.let { it as? String ?: throw IllegalArgumentException(k) }
            fun i(k: String): Int? = m[k]?.let { v -> sayi(v)?.takeIf { it in 1..Int.MAX_VALUE }?.toInt() ?: throw IllegalArgumentException(k) }
            val dosyalar = (m["files"] as? List<*> ?: throw IllegalArgumentException("files")).map { d ->
                val f = d as? Map<*, *> ?: throw IllegalArgumentException("files")
                require(f.keys.all { it in setOf("path", "sha256", "bytes", "purpose") }) { "files alanı" }
                Dosya(
                    path = f["path"] as? String ?: throw IllegalArgumentException("path"),
                    sha256 = f["sha256"] as? String ?: throw IllegalArgumentException("sha256"),
                    bytes = sayi(f["bytes"]) ?: throw IllegalArgumentException("bytes"),
                    purpose = f["purpose"] as? String,
                )
            }
            val diller = (m["languages"] as? List<*>)?.map { it as? String ?: throw IllegalArgumentException("languages") } ?: emptyList()
            return ModelManifesti(
                modelId = s("modelId"),
                role = s("role"),
                engine = s("engine"),
                engineVersion = s("engineVersion"),
                name = s("name"),
                format = s("format"),
                architecture = sn("architecture"),
                quantization = sn("quantization"),
                contextCapacity = i("contextCapacity"),
                files = dosyalar,
                license = sn("license"),
                licenseNotes = sn("licenseNotes"),
                origin = sn("origin"),
                importedAt = sn("importedAt"),
                embeddingDimension = i("embeddingDimension"),
                sampleRateHz = i("sampleRateHz"),
                languages = diller,
            )
        }

        /** MiniJson sayıları Double okur; tam sayı değilse null. */
        private fun sayi(v: Any?): Long? = when (v) {
            is Double -> if (v == Math.rint(v) && kotlin.math.abs(v) < 9.0e15) v.toLong() else null
            is Int -> v.toLong()
            is Long -> v
            else -> null
        }

        /** Dosya adından ve özetten kararlı kimlik: "gemma-4-e4b-it-q4_k_m-1a2b3c4d". */
        fun kimlikUret(dosyaAdi: String, sha256: String): String {
            val kok = dosyaAdi.substringBeforeLast('.').lowercase()
                .replace(Regex("[^a-z0-9._-]"), "-").replace(Regex("-{2,}"), "-")
                .trim('-', '.', '_').take(100)
            return (if (kok.isEmpty()) "model" else kok) + "-" + sha256.take(8)
        }
    }
}
