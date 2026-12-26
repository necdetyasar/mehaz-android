import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "tr.mehaz.app"
    compileSdk = 36
    // Yerel kütüphanelerin hata ayıklama bilgisi bu NDK'nın strip aracıyla atılır (yoksa llama.cpp ~60 MB büyür).
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        applicationId = "tr.mehaz.app"
        minSdk = 35
        targetSdk = 36
        versionCode = 118
        versionName = "3.8.0"

        ndk {
            // Telefon: yalnız arm64-v8a (K70: release APK küçük kalsın). Emülatör için debug'a x86_64 eklenir.
            abiFilters += listOf("arm64-v8a")
        }
    }

    // Sabit imza (K22). Anahtar depoda değildir; CI onu GitHub Secrets'tan geçici dosyaya açar
    // ve yolunu/şifresini ortam değişkeniyle verir. Değişkenler yoksa release imzasız kalır.
    val keystoreFile = System.getenv("MEHAZ_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    val keystorePassword = System.getenv("MEHAZ_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
    val releaseSigningAvailable = keystoreFile != null && keystorePassword != null

    signingConfigs {
        if (releaseSigningAvailable) {
            create("release") {
                storeFile = file(keystoreFile!!)
                storeType = "PKCS12"
                storePassword = keystorePassword
                keyAlias = "mehaz"
                keyPassword = keystorePassword
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    testOptions {
        unitTests.all { test ->
            // Sor sınavı (docs/07_KALITE/SOR_SINAVI.md) gerçek modellerle uzun sürer; yalnız istenince koşar.
            System.getenv("MEHAZ_SINAV")?.let { klasor ->
                test.dependsOn(":core:database:yerelSqliteDerle")
                test.systemProperty("mehaz.sqlite.yerel", project(":core:database").layout.buildDirectory.file("yerel-sqlite/libmehaz_sqlite.so").get().asFile.absolutePath)
                test.systemProperty("mehaz.sinav", klasor)
                test.environment("LC_ALL", "C.UTF-8")
                test.maxHeapSize = "3g"
                test.outputs.upToDateWhen { false }
                test.testLogging.showStandardStreams = true
            }
        }
    }

    buildTypes {
        debug {
            ndk { abiFilters += listOf("x86_64") }
        }
        release {
            if (releaseSigningAvailable) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // 3.0.0 (K76): ONNX Runtime ve llama.cpp kütüphaneleri büyük; APK içinde sıkıştırılmış dursunlar (indirme ve
    // telefona aktarma boyutu yarıya iner). Kurulumda sistem açar.
    packaging {
        jniLibs {
            useLegacyPackaging = true
            // LiteRT'nin aynı kütüphanesi iki pakette de var.
            pickFirsts += "**/libLiteRt.so"
        }
    }

    lint {
        abortOnError = true
        checkDependencies = true
    }
}

kotlin {
    jvmToolchain(17)
}

// OCR dil verisi (Paket B, K75): tesseract-ocr/tessdata_fast, sabit commit ve SHA-256. Dosyalar depoya girmez;
// derlemede indirilir, özet tutmazsa derleme durur, APK varlıklarına (assets/tessdata) konur.
val tessdataCommit = "87416418657359cb625c412a48b6e1d6d41c29bd"
val tessdataDosyalari = mapOf(
    "tur.traineddata" to "7393381111e1152420fc4092cb44eef4237580d21b92bf30d7d221aad192c6b7",
    "ara.traineddata" to "e3206d3dc87fd50c24a0fb9f01838615911d25168f4e64415244b67d2bb3e729",
)
val tessdataKlasoru = layout.buildDirectory.dir("tessdata")

val tessdataIndir by tasks.registering {
    val hedef = tessdataKlasoru
    inputs.property("commit", tessdataCommit)
    inputs.property("ozetler", tessdataDosyalari)
    outputs.dir(hedef)
    doLast {
        val d = File(hedef.get().asFile, "assets/tessdata").apply { mkdirs() }
        for ((ad, ozet) in tessdataDosyalari) {
            val f = File(d, ad)
            if (f.isFile && ozetAl(f) == ozet) continue
            val url = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/$tessdataCommit/$ad"
            var deneme = 0
            while (true) {
                try {
                    URI(url).toURL().openStream().use { g -> f.outputStream().use { g.copyTo(it) } }
                    break
                } catch (e: Exception) {
                    if (++deneme >= 4) throw e
                    Thread.sleep(3000L * deneme)
                }
            }
            val bulunan = ozetAl(f)
            if (bulunan != ozet) {
                f.delete()
                throw GradleException("$ad özeti tutmadı: $bulunan (beklenen $ozet)")
            }
        }
    }
}

fun ozetAl(f: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    f.inputStream().use { g ->
        val tampon = ByteArray(1 shl 16)
        while (true) { val n = g.read(tampon); if (n < 0) break; md.update(tampon, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

// Arapça OCR modelleri (3.0.0, K76): Waraqa v1 INT8 satır okuyucu + PP-OCRv5 DBNet satır bulucu (Apache-2.0,
// ieasybooks-org/waraqa). Sabit sürüm (v1) ve SHA-256 (waraqa-rs models.rs ile aynı). Dosyalar depoya girmez;
// derlemede indirilir, özet tutmazsa derleme durur, APK varlıklarına (assets/waraqa) konur.
val waraqaDosyalari = mapOf(
    "models/v1-int8.onnx" to "37acb6288f5d557b0dbf16cbd864baa7aedd6cd10e630fbf8f4f2b5ce5b9f8a6",
    "book/lines.onnx" to "6e58ad7b36ebe196f8dfabc26bb5a47e2dde247d8aba0c084149a00ef67af85e",
)
val waraqaKlasoru = layout.buildDirectory.dir("waraqa")

val waraqaIndir by tasks.registering {
    val hedef = waraqaKlasoru
    inputs.property("ozetler", waraqaDosyalari)
    outputs.dir(hedef)
    doLast {
        val d = File(hedef.get().asFile, "assets/waraqa").apply { mkdirs() }
        for ((yol, ozet) in waraqaDosyalari) {
            val f = File(d, yol.substringAfterLast('/'))
            if (f.isFile && ozetAl(f) == ozet) continue
            val url = "https://huggingface.co/ieasybooks-org/waraqa/resolve/v1/$yol"
            var deneme = 0
            while (true) {
                try {
                    URI(url).toURL().openStream().use { g -> f.outputStream().use { g.copyTo(it) } }
                    break
                } catch (e: Exception) {
                    if (++deneme >= 4) throw e
                    Thread.sleep(3000L * deneme)
                }
            }
            val bulunan = ozetAl(f)
            if (bulunan != ozet) {
                f.delete()
                throw GradleException("$yol özeti tutmadı: $bulunan (beklenen $ozet)")
            }
        }
    }
}

// Mushaf metni (3.5.0, K92): quran-json 3.1.2 (npm), Hafs, Medine yazısı; kaynağı QuranEnc. Depoya girmez; derlemede indirilir.
// Yalnız açık tenvinin üç eski kodu Unicode'un kendi harfine çevrilir (harf ve hareke değişmez); çıkan dosyanın özeti de sabittir.
val mushafPaketi = "https://registry.npmjs.org/quran-json/-/quran-json-3.1.2.tgz" to "d1454352cae9c7506d28d160486b2eb62472d45e36e01cee192d8ade889a6d49"
val mushafOzeti = "e6dc75e0b4d324b67fa48d42760f010eed9917f3dd3e94f4a0ae764eef274a40"
val mushafKlasoru = layout.buildDirectory.dir("mushaf")

val mushafIndir by tasks.registering {
    val hedef = mushafKlasoru
    val gecici = temporaryDir
    inputs.property("ozetler", listOf(mushafPaketi.second, mushafOzeti))
    outputs.dir(hedef)
    doLast {
        val f = File(File(hedef.get().asFile, "assets/ezber").apply { mkdirs() }, "mushaf.txt")
        if (f.isFile && ozetAl(f) == mushafOzeti) return@doLast
        val paket = File(gecici, "paket.tgz")
        var deneme = 0
        while (true) {
            try {
                URI(mushafPaketi.first).toURL().openStream().use { g -> paket.outputStream().use { g.copyTo(it) } }
                break
            } catch (e: Exception) {
                if (++deneme >= 4) throw e
                Thread.sleep(3000L * deneme)
            }
        }
        if (ozetAl(paket) != mushafPaketi.second) throw GradleException("Mushaf paketinin özeti tutmadı: ${ozetAl(paket)}")
        val json = project.tarTree(project.resources.gzip(paket)).matching { include("package/dist/quran.json") }.singleFile
        val metin = StringBuilder()
        for (s in groovy.json.JsonSlurper().parse(json, "UTF-8") as List<*>) {
            s as Map<*, *>
            for (a in s["verses"] as List<*>) {
                a as Map<*, *>
                val m = (a["text"] as String).replace('\u0657', '\u08F0').replace('\u065E', '\u08F1').replace('\u0656', '\u08F2').replace('\u2009', ' ')
                metin.append(s["id"]).append('|').append(a["id"]).append('|').append(m).append('\n')
            }
        }
        f.writeBytes(metin.toString().toByteArray(Charsets.UTF_8))
        val bulunan = ozetAl(f)
        if (bulunan != mushafOzeti) {
            f.delete()
            throw GradleException("Mushaf özeti tutmadı: $bulunan (beklenen $mushafOzeti)")
        }
    }
}

android.sourceSets.getByName("main").assets.srcDir(tessdataKlasoru.map { it.dir("assets") })
android.sourceSets.getByName("main").assets.srcDir(waraqaKlasoru.map { it.dir("assets") })
android.sourceSets.getByName("main").assets.srcDir(mushafKlasoru.map { it.dir("assets") })
tasks.named("preBuild") { dependsOn(tessdataIndir, waraqaIndir, mushafIndir) }

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:database"))
    implementation(project(":core:pdf"))
    implementation(project(":native:nuqta"))
    implementation(project(":native:ses"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.webkit)
    implementation(libs.tesseract4android)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
