plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// Hıfz alanı (Görev 5.1): hifz.db şeması, Tanzil Kur'an metni, sure/cüz/sayfa bilgisi. Arayüz yok.
android {
    namespace = "tr.mehaz.app.domain.hifz"
    compileSdk = 36

    defaultConfig {
        minSdk = 35
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.all { test ->
            // Birim testleri gerçek SQLite ile: core:database'in bu makine için derlediği kütüphane.
            test.dependsOn(":core:database:yerelSqliteDerle")
            test.environment("LC_ALL", "C.UTF-8")
            val sqlite = project(":core:database").layout.buildDirectory.file("yerel-sqlite/libmehaz_sqlite.so").get().asFile
            test.inputs.file(sqlite)
            test.systemProperty("mehaz.sqlite.yerel", sqlite.absolutePath)
            test.systemProperty("mehaz.semalar", rootProject.file("docs/04_MIMARI/semalar").absolutePath)
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":core:database"))
    testImplementation(libs.junit)
}
