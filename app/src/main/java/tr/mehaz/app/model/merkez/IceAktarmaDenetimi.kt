package tr.mehaz.app.model.merkez

import tr.mehaz.app.llm.LlamaCpp
import tr.mehaz.app.llm.LlamaMimarileri
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * İçe aktarılan GGUF dosyasının dil modeli (rol "llm") olarak kullanılabilir olup olmadığı ve manifestinin üretimi.
 * Saf işlev; birim testte denenir. "Uzantı GGUF diye her model çalışır" denmez: mimari, sohbet şablonu ve
 * yapı bilgileri denetlenir, asıl çalışma Test et ile görülür.
 */
object IceAktarmaDenetimi {
    /** Bağlam kapasitesi bundan küçük model MİM için işe yaramaz (en küçük profil 512). */
    const val EN_KUCUK_BAGLAM = 512

    /** Bugünkü en büyük modellerin katman sayısının çok üstü; daha büyüğü bozuk dosya sayılır. */
    const val EN_COK_KATMAN = 1024

    /** Reddetme sebebi (kullanıcıya gösterilir) ya da null (kabul). */
    fun redSebebi(b: GgufBilgisi): String? = when {
        b.mimari == null -> "Model dosyasında mimari bilgisi yok; bu dosya kullanılamaz."
        !LlamaMimarileri.destekli(b.mimari) ->
            "Bu model mimarisi (${b.mimari}) uygulamadaki llama.cpp sürümünde (${LlamaCpp.COMMIT.take(7)}) desteklenmiyor."
        b.mimari in GOMME_MIMARILERI ->
            "Bu bir anlam (gömme) modeli (${b.mimari}); dil modeli olarak kullanılamaz."
        !b.sohbetSablonuVar ->
            "Modelin içinde sohbet şablonu yok; soru-cevap için kullanılamaz. Modelin \"instruct\" ya da \"it\" sürümünü seç."
        b.katman == null -> "Model dosyasında katman bilgisi yok; bu dosya kullanılamaz."
        b.katman > EN_COK_KATMAN || b.katman > b.tensorSayisi ->
            "Model dosyasındaki katman bilgisi geçersiz (${b.katman}); dosya bozuk olabilir."
        b.baglamKapasitesi != null && b.baglamKapasitesi < EN_KUCUK_BAGLAM ->
            "Modelin bağlamı çok küçük (${b.baglamKapasitesi} belirteç)."
        else -> null
    }

    /** Gömme/kodlayıcı mimarileri: llama.cpp tanır ama sohbet modeli değildir. */
    private val GOMME_MIMARILERI = setOf(
        "bert", "modern-bert", "nomic-bert", "nomic-bert-moe", "neo-bert", "jina-bert-v2", "jina-bert-v3", "eurobert",
        "gemma-embedding", "gemma-embedding2", "llama-embed", "t5encoder", "wavtokenizer-dec",
    )

    fun manifest(
        dosyaAdi: String,
        bayt: Long,
        sha256: String,
        b: GgufBilgisi,
        simdi: Instant = Instant.now(),
    ): ModelManifesti {
        val ad = (b.ad ?: dosyaAdi.substringBeforeLast('.')).take(256).ifBlank { "Model" }
        return ModelManifesti(
            modelId = ModelManifesti.kimlikUret(dosyaAdi, sha256),
            role = "llm",
            engine = "llama.cpp",
            engineVersion = LlamaCpp.COMMIT,
            name = ad,
            format = "GGUF",
            architecture = b.mimari,
            quantization = b.niceleme,
            contextCapacity = b.baglamKapasitesi,
            files = listOf(ModelManifesti.Dosya(dosyaAdi, sha256, bayt, "weights")),
            license = b.lisans,
            licenseNotes = null,
            origin = null,
            importedAt = simdi.truncatedTo(ChronoUnit.SECONDS).toString(),
        )
    }

    /** Uygulama içinde saklanan dosya adı: harf, rakam, nokta, tire, alt çizgi; uzantı .gguf. */
    fun guvenliAd(ad: String): String {
        val kok = ad.substringAfterLast('/').replace(Regex("(?i)\\.gguf$"), "")
            .replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.', '_').take(120)
        return (kok.ifBlank { "model" }) + ".gguf"
    }
}
