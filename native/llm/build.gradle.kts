plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// Yerel dil modeli (Görev 6.1, K19): llama.cpp resmî Android bağlamasından (examples/llama.android) uyarlama.
// llama.cpp kaynağı alt modüldür (native/llm/llama.cpp), commit sabit; sürüm değişikliği bilinçli yapılır.
android {
    namespace = "tr.mehaz.app.llm"
    compileSdk = 36
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        minSdk = 35
        consumerProguardFiles("consumer-rules.pro")
        ndk {
            // Telefon: arm64-v8a. Emülatör testi: x86_64.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
        externalNativeBuild {
            cmake {
                // Hata ayıklama APK'sında da model hızlı çalışsın: yerel kod her zaman Release derlenir.
                arguments += "-DCMAKE_BUILD_TYPE=Release"
                // 16 KiB sayfa boyutu (NDK r27): yerel kütüphaneler 16 KiB hizalı bağlanır.
                arguments += "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON"
                arguments += "-DBUILD_SHARED_LIBS=ON"
                // Birden çok .so arasında C++ hata yakalama ancak ortak C++ kütüphanesiyle güvenilir (NDK belgesi).
                arguments += "-DANDROID_STL=c++_shared"
                arguments += "-DLLAMA_BUILD_COMMON=ON"
                arguments += "-DLLAMA_BUILD_APP=OFF"
                arguments += "-DLLAMA_BUILD_TESTS=OFF"
                arguments += "-DLLAMA_BUILD_TOOLS=OFF"
                arguments += "-DLLAMA_BUILD_EXAMPLES=OFF"
                arguments += "-DLLAMA_BUILD_SERVER=OFF"
                arguments += "-DLLAMA_OPENSSL=OFF"
                arguments += "-DLLAMA_SUBPROCESS=OFF"
                arguments += "-DGGML_NATIVE=OFF"
                arguments += "-DGGML_LLAMAFILE=OFF"
            }
        }
    }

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
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // .litertlm modelleri GPU'da (yoksa CPU'da) çalıştıran ikinci motor (1.22.0, K63).
    implementation(libs.litertlm.android)
    testImplementation(libs.junit)
}

// Birim test: LlamaCpp.COMMIT alt modülün gerçek commit'iyle aynı mı (alt modül yoksa test atlanır).
android.testOptions.unitTests.all { test ->
    test.systemProperty("mehaz.llama.kok", rootProject.projectDir.absolutePath)
}
