plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// Me'haz ile yardımcı uygulamanın ortak dili (K99). Ağ kodu ve izin içermez.
android {
    namespace = "tr.mehaz.app.core.ag"
    compileSdk = 36
    defaultConfig { minSdk = 35 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies { testImplementation(libs.junit) }
