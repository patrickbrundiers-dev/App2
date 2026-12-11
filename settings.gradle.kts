pluginManagement {
    repositories {
        // Google Maven nur für Android-/Google-Artefakte (in der Cloud-Umgebung blockiert).
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Spiegel von Maven Central (Google). Steht vor mavenCentral(), weil Maven Central in CI zeitweise 429 liefert.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Spiegel von Maven Central (Google). Steht vor mavenCentral(), weil Maven Central in CI zeitweise 429 liefert.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "VERA"

// Reine Kotlin/JVM-Module: überall baubar und testbar (auch ohne Android-SDK).
include(
    ":core:model",
    ":core:storage",
    ":core:memory",
    ":ai:engine-api",
    ":ai:engine-fake",
    ":ai:response-parser",
    ":ai:prompt",
    ":ai:voice",
    ":bench",
    ":relationship:consent",
    ":relationship:state",
    ":character:profile",
    ":conversation",
)

// Android-Module nur, wenn ein Android-SDK vorhanden ist (lokal: Android Studio schreibt local.properties).
val androidSdkAvailable = file("local.properties").exists() ||
    System.getenv("ANDROID_HOME") != null ||
    System.getenv("ANDROID_SDK_ROOT") != null

if (androidSdkAvailable) {
    include(":ai:engine-litertlm", ":ai:engine-llamacpp", ":app")
} else {
    logger.lifecycle("VERA: Kein Android-SDK gefunden – baue nur die JVM-Module.")
}
