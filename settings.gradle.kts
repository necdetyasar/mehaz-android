pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Maven Central'ın Google yansısı: Central "429 Too Many Requests" verince CI düşmesin (aynı dosyalar).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        // Paket B (K75): Tesseract4Android yalnız JitPack'te yayımlanır. Bu depo yalnız o grup için kullanılır;
        // başka hiçbir bağımlılık buradan gelmez. Sürüm sabit (gradle/libs.versions.toml).
        exclusiveContent {
            forRepository { maven("https://jitpack.io") }
            filter { includeGroup("cz.adaptech.tesseract4android") }
        }
    }
}

rootProject.name = "mehaz-android"
include(":app")
include(":core:designsystem")
include(":core:database")
include(":core:pdf")
include(":core:ag")
include(":yardimci")
include(":native:nuqta")
