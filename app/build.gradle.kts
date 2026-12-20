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
        versionCode = 90
        versionName = "2.4.0"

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
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
