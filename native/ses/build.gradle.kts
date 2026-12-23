import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// Dinleme ve Ses motoru (3.4.0, K90): k2-fsa/sherpa-onnx, sabit sürüm ve SHA-256. "static-link-onnxruntime" paketi ONNX
// Runtime'ı kendi içinde taşır; OCR'ın kullandığı onnxruntime 1.28.0 ile çakışmaz. Paket depoya girmez; derlemede
// indirilir, özet tutmazsa derleme durur. Modelleri kullanıcı ekler (Ayarlar › Modeller).
val sherpaSurum = libs.versions.sherpa.get()
val sherpaOzet = "0a8a733aeec4da28f0a22375606ee1c7d8b9c7125babd707a9a0d4e3a3975087"
val sherpaKlasoru = layout.buildDirectory.dir("sherpa")

val sherpaIndir by tasks.registering {
    val hedef = sherpaKlasoru
    inputs.property("surum", sherpaSurum)
    inputs.property("ozet", sherpaOzet)
    outputs.dir(hedef)
    doLast {
        val kok = hedef.get().asFile.apply { mkdirs() }
        val aar = File(kok, "sherpa-onnx.aar")
        if (!aar.isFile || sha256(aar) != sherpaOzet) {
            val url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaSurum/sherpa-onnx-static-link-onnxruntime-$sherpaSurum.aar"
            var deneme = 0
            while (true) {
                try {
                    URI(url).toURL().openStream().use { g -> aar.outputStream().use { g.copyTo(it) } }
                    break
                } catch (e: Exception) {
                    if (++deneme >= 4) throw e
                    Thread.sleep(3000L * deneme)
                }
            }
            val bulunan = sha256(aar)
            if (bulunan != sherpaOzet) {
                aar.delete()
                throw GradleException("sherpa-onnx özeti tutmadı: $bulunan (beklenen $sherpaOzet)")
            }
        }
        ZipFile(aar).use { z ->
            fun cikar(ad: String, yer: File) {
                yer.parentFile.mkdirs()
                z.getInputStream(z.getEntry(ad)).use { g -> yer.outputStream().use { g.copyTo(it) } }
            }
            cikar("classes.jar", File(kok, "sherpa-onnx.jar"))
            for (abi in listOf("arm64-v8a", "x86_64")) cikar("jni/$abi/libsherpa-onnx-jni.so", File(kok, "jniLibs/$abi/libsherpa-onnx-jni.so"))
        }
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

android {
    namespace = "tr.mehaz.app.ses"
    compileSdk = 36
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        minSdk = 35
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    sourceSets["main"].jniLibs.srcDir(sherpaKlasoru.map { it.dir("jniLibs") })

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

tasks.named("preBuild") { dependsOn(sherpaIndir) }

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(files(sherpaKlasoru.map { it.file("sherpa-onnx.jar") }).builtBy(sherpaIndir))
    implementation(project(":native:nuqta"))
    testImplementation(libs.junit)
}
