plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// Birim testleri için SQLite'ı bu bilgisayara (Linux, CI) derler. Android derlemesi CMake ile ayrıdır;
// ikisi de aynı dosyaları ve aynı ayar başlığını (mehaz_sqlite_ayar.h) kullanır.
val yerelSqliteKutuphanesi = layout.buildDirectory.file("yerel-sqlite/libmehaz_sqlite.so")
val yerelSqliteDerle by tasks.registering(Exec::class) {
    val cpp = file("src/main/cpp")
    val javaEvi = File(System.getProperty("java.home"))
    inputs.dir(cpp)
    outputs.file(yerelSqliteKutuphanesi)
    doFirst { yerelSqliteKutuphanesi.get().asFile.parentFile.mkdirs() }
    commandLine(
        "cc", "-O1", "-shared", "-fPIC",
        "-I${javaEvi.resolve("include")}", "-I${javaEvi.resolve("include/linux")}", "-I${cpp.resolve("sqlite")}",
        "-o", yerelSqliteKutuphanesi.get().asFile.absolutePath,
        cpp.resolve("mehaz_sqlite_jni.c").absolutePath,
        cpp.resolve("mehaz_sqlite_motor.c").absolutePath,
        cpp.resolve("mehaz_sqlite_vec.c").absolutePath,
        "-lpthread", "-lm",
    )
}

android {
    namespace = "tr.mehaz.app.core.database"
    compileSdk = 36
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        minSdk = 35
        consumerProguardFiles("consumer-rules.pro")
        ndk {
            // Telefon: arm64-v8a. Emülatör testi: x86_64.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    // Paketli SQLite (K07): resmî amalgamation + ince JNI katmanı, NDK ile derlenir.
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = libs.versions.cmake.get()
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.all { test ->
            // Birim testleri bilgisayarda çalışır: aynı C kaynakları bu makine için derlenir.
            test.dependsOn(yerelSqliteDerle)
            // Dosya adları UTF-8 (Android'deki gibi); Türkçe klasör adı testi buna dayanır.
            test.environment("LC_ALL", "C.UTF-8")
            test.inputs.file(yerelSqliteKutuphanesi)
            test.systemProperty("mehaz.sqlite.yerel", yerelSqliteKutuphanesi.get().asFile.absolutePath)
            test.systemProperty("mehaz.semalar", rootProject.file("docs/04_MIMARI/semalar").absolutePath)
            test.systemProperty("mehaz.arama.veri", rootProject.file("docs/05_ARAMA_SOR/veri").absolutePath)
            test.systemProperty("mehaz.arama.vakalar", file("src/test/arama/normalizasyon-vakalari.json").absolutePath)
            test.systemProperty("mehaz.okuyucu", rootProject.file("app/src/main/assets/okuyucu").absolutePath)
            test.systemProperty(
                "mehaz.ornek.kutuphane",
                file("src/test/ornek-kutuphane.html").absolutePath,
            )
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(libs.junit)
}
