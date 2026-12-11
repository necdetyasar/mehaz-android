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
    }
}

rootProject.name = "mehaz-android"
include(":app")
include(":core:designsystem")
include(":core:database")
include(":domain:hifz")
include(":feature:hifz")
