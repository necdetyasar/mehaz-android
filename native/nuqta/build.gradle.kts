plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// Yerel modeller: Nuqta Arapça OCR (3.0.0, K76; llama.cpp + mtmd) ve modelden bağımsız Anlam/Dil motoru (3.1.0, K81). llama.cpp kaynağı alt modüldür
// (native/nuqta/llama.cpp), commit sabit: Nuqta GGUF dosyalarının denendiği 5aeac37a (Ekim 2026).
// Model dosyaları APK'ya girmez; kullanıcı ekler (Ayarlar › Kütüphane › OCR ve Ayarlar › Mim).
android {
    namespace = "tr.mehaz.app.nuqta"
    compileSdk = 36
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        minSdk = 35
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        externalNativeBuild {
            cmake {
                // Hata ayıklama APK'sında da hızlı çalışsın: yerel kod her zaman Release derlenir.
                arguments += "-DCMAKE_BUILD_TYPE=Release"
                arguments += "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON"
                arguments += "-DBUILD_SHARED_LIBS=ON"
                arguments += "-DANDROID_STL=c++_shared"
                // 3.1.0 (K81): sohbet şablonları (jinja) için ortak kütüphane; ağ kısmı kullanılmaz, INTERNET izni yoktur.
                arguments += "-DLLAMA_BUILD_COMMON=ON"
                arguments += "-DLLAMA_BUILD_APP=OFF"
                arguments += "-DLLAMA_BUILD_MTMD=ON"
                arguments += "-DLLAMA_BUILD_TESTS=OFF"
                arguments += "-DLLAMA_BUILD_TOOLS=OFF"
                arguments += "-DLLAMA_BUILD_EXAMPLES=OFF"
                arguments += "-DLLAMA_BUILD_SERVER=OFF"
                arguments += "-DLLAMA_OPENSSL=OFF"
                arguments += "-DLLAMA_CURL=OFF"
                // Görüntü dışı (video/ffmpeg alt süreci) yok.
                arguments += "-DLLAMA_SUBPROCESS=OFF"
                arguments += "-DMTMD_VIDEO=OFF"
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
    implementation(project(":core:pdf"))
    implementation(libs.litertlm.android)
    testImplementation(libs.junit)
}
