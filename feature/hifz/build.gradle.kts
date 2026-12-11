plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Hıfz ekranları (Görev 5.1: ayet görünümü). Veri domain:hifz'ten gelir.
android {
    namespace = "tr.mehaz.app.feature.hifz"
    compileSdk = 36

    defaultConfig {
        minSdk = 35
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":domain:hifz"))
    implementation(project(":core:designsystem"))
    testImplementation(libs.junit)
}
