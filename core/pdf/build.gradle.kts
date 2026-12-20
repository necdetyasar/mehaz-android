import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// pdfium (Paket A2, K74): bblanchon/pdfium-binaries, sabit sürüm ve SHA-256. İkili dosya depoya girmez;
// derlemede indirilir, özet tutmazsa derleme durur. Android: arm64-v8a (telefon), x86_64 (emülatör).
// linux-x64 yalnız birim testleri içindir (APK'ya girmez).
val pdfiumSurum = libs.versions.pdfium.get()
val pdfiumPaketleri = mapOf(
    "android-arm64" to "d8112248d71d55a8a6d95377ae3fb9a683fdc795f29577d41c11fc6d9646ff9f",
    "android-x64" to "19d6d72a623590912d43ffddbdc07fc34904d91932c143f2b7829b182a2b9ce0",
    "linux-x64" to "d9a0530e58ba813240eb699ad47c1c699e4dd6f967941b4a76ca1e9e61f38d89",
)
val pdfiumKlasoru = layout.buildDirectory.dir("pdfium")

val pdfiumIndir by tasks.registering {
    val hedef = pdfiumKlasoru
    inputs.property("surum", pdfiumSurum)
    inputs.property("ozetler", pdfiumPaketleri)
    outputs.dir(hedef)
    doLast {
        val kok = hedef.get().asFile
        for ((ad, ozet) in pdfiumPaketleri) {
            val tgz = File(kok, "pdfium-$ad.tgz")
            val gecerli = tgz.isFile && sha256(tgz) == ozet
            if (!gecerli) {
                kok.mkdirs()
                val url = "https://github.com/bblanchon/pdfium-binaries/releases/download/chromium%2F$pdfiumSurum/pdfium-$ad.tgz"
                var deneme = 0
                while (true) {
                    try {
                        URI(url).toURL().openStream().use { g -> tgz.outputStream().use { g.copyTo(it) } }
                        break
                    } catch (e: Exception) {
                        if (++deneme >= 4) throw e
                        Thread.sleep(3000L * deneme)
                    }
                }
                val bulunan = sha256(tgz)
                if (bulunan != ozet) {
                    tgz.delete()
                    throw GradleException("pdfium-$ad.tgz özeti tutmadı: $bulunan (beklenen $ozet)")
                }
            }
            val acik = File(kok, ad)
            if (!File(acik, "lib/libpdfium.so").isFile) {
                project.copy { from(project.tarTree(project.resources.gzip(tgz))); into(acik) }
            }
        }
        // APK için ABI düzeni: jniLibs/<abi>/libpdfium.so
        for ((ad, abi) in listOf("android-arm64" to "arm64-v8a", "android-x64" to "x86_64")) {
            val d = File(kok, "jniLibs/$abi").apply { mkdirs() }
            File(kok, "$ad/lib/libpdfium.so").copyTo(File(d, "libpdfium.so"), overwrite = true)
        }
        // Lisans metinleri ikiliyle gelen dosyalardan (pdfium ve içine derlenen bileşenler) tek dosyada toplanır;
        // uygulama içi lisans ekranı bunu gösterir, ikiliyle her zaman aynıdır.
        val paket = File(kok, "android-arm64")
        val lisanslar = File(kok, "assets/lisanslar").apply { mkdirs() }
        val metin = StringBuilder()
        metin.append("pdfium-binaries (bblanchon) chromium/$pdfiumSurum\n\n").append(File(paket, "LICENSE").readText()).append("\n")
        File(paket, "licenses").listFiles().orEmpty().sortedBy { it.name }.forEach { f ->
            metin.append("\n\n======== ").append(f.name).append(" ========\n\n").append(f.readText())
        }
        File(lisanslar, "pdfium-lisanslari.txt").writeText(metin.toString())
    }
}

fun sha256(f: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    f.inputStream().use { g ->
        val tampon = ByteArray(1 shl 16)
        while (true) { val n = g.read(tampon); if (n < 0) break; md.update(tampon, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

// Birim testleri için JNI köprüsünü bu bilgisayarda derler (core:database'deki SQLite ile aynı yöntem).
val yerelKopru = layout.buildDirectory.file("yerel-pdf/libmehaz_pdf.so")
val yerelKopruDerle by tasks.registering(Exec::class) {
    val cpp = file("src/main/cpp")
    val javaEvi = File(System.getProperty("java.home"))
    inputs.dir(cpp)
    outputs.file(yerelKopru)
    doFirst { yerelKopru.get().asFile.parentFile.mkdirs() }
    commandLine(
        "cc", "-O1", "-shared", "-fPIC",
        "-I${javaEvi.resolve("include")}", "-I${javaEvi.resolve("include/linux")}",
        "-o", yerelKopru.get().asFile.absolutePath,
        cpp.resolve("mehaz_pdf_jni.c").absolutePath,
        "-ldl", "-lm",
    )
}

android {
    namespace = "tr.mehaz.app.core.pdf"
    compileSdk = 36
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        minSdk = 35
        consumerProguardFiles("consumer-rules.pro")
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = libs.versions.cmake.get()
        }
    }

    sourceSets["main"].jniLibs.srcDir(pdfiumKlasoru.map { it.dir("jniLibs") })
    sourceSets["main"].assets.srcDir(pdfiumKlasoru.map { it.dir("assets") })

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.all { test ->
            test.dependsOn(yerelKopruDerle, pdfiumIndir)
            test.environment("LC_ALL", "C.UTF-8")
            test.systemProperty("mehaz.pdf.kopru", yerelKopru.get().asFile.absolutePath)
            test.systemProperty("mehaz.pdfium", pdfiumKlasoru.get().file("linux-x64/lib/libpdfium.so").asFile.absolutePath)
            test.systemProperty("mehaz.pdf.ornekler", file("src/test/pdf").absolutePath)
            test.systemProperty("mehaz.ocr.ornekler", file("src/test/ocr").absolutePath)
            // 2.6.0: telefondaki uygulama yığınına yakın sınır; binlerce sayfalık kitap testi (ArapcaGlifTest) bellek taşmasını yakalar.
            test.maxHeapSize = "192m"
        }
    }
}

tasks.named("preBuild") { dependsOn(pdfiumIndir) }

kotlin {
    jvmToolchain(17)
}

dependencies {
    // Waraqa Arapça OCR (3.0.0, K76): yalnız ONNX Runtime Java API'si.
    implementation(libs.onnxruntime.android)
    testImplementation(libs.junit)
}
