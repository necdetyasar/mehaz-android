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

    defaultConfig {
        applicationId = "tr.mehaz.app"
        minSdk = 35
        targetSdk = 36
        versionCode = 92
        versionName = "2.6.0"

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

    lint {
        abortOnError = true
        checkDependencies = true
    }
}

kotlin {
    jvmToolchain(17)
}

// OCR dil verisi (Paket B, K75): tesseract-ocr/tessdata_best, sabit commit ve SHA-256. Dosyalar depoya girmez;
// derlemede indirilir, özet tutmazsa derleme durur, APK varlıklarına (assets/tessdata) konur.
val tessdataCommit = "e12c65a915945e4c28e237a9b52bc4a8f39a0cec"
val tessdataDosyalari = mapOf(
    "tur.traineddata" to "e0c3338dc17503dc7d335a507c9ae01b2b46cfd07561171e1e1ac55d85e8e438",
    "ara.traineddata" to "ab9d157d8e38ca00e7e39c7d5363a5239e053f5b0dbdb3167dde9d8124335896",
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
            val url = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_best/$tessdataCommit/$ad"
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

android.sourceSets.getByName("main").assets.srcDir(tessdataKlasoru.map { it.dir("assets") })
tasks.named("preBuild") { dependsOn(tessdataIndir) }

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:database"))
    implementation(project(":core:pdf"))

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
