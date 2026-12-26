plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// Me'haz Yardımcı (K99): internet izni olan tek parça. Yalnız kitap indirir ve tercüme isteğini iletir.
android {
    namespace = "tr.mehaz.yardimci"
    compileSdk = 36

    defaultConfig {
        applicationId = "tr.mehaz.yardimci"
        minSdk = 35
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    // Me'haz ile aynı anahtar şarttır: iki uygulama birbirini imzasından tanır.
    val keystoreFile = System.getenv("MEHAZ_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    val keystorePassword = System.getenv("MEHAZ_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
    if (keystoreFile != null && keystorePassword != null) {
        signingConfigs.create("release") {
            storeFile = file(keystoreFile)
            storeType = "PKCS12"
            storePassword = keystorePassword
            keyAlias = "mehaz"
            keyPassword = keystorePassword
            enableV2Signing = true
            enableV3Signing = true
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint { abortOnError = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":core:ag"))
    testImplementation(libs.junit)
}
