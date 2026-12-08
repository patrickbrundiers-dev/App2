// AGP kommt nur auf den Klassenpfad, wenn ein Android-SDK vorhanden ist (z. B. GitHub Actions).
// So bleiben die JVM-Module auch ohne Google Maven baubar. Beide Android-Module teilen sich
// diesen einen AGP-Klassenpfad im Root-Projekt.
buildscript {
    val androidSdkAvailable = file("local.properties").exists() ||
        System.getenv("ANDROID_HOME") != null ||
        System.getenv("ANDROID_SDK_ROOT") != null
    if (androidSdkAvailable) {
        repositories { google(); mavenCentral() }
        // Version gleich halten mit `agp` in gradle/libs.versions.toml.
        dependencies { classpath("com.android.tools.build:gradle:9.5.3") }
    }
}

plugins {
    // KGP liegt im Root-Classloader und ist damit für AGPs eingebautes Kotlin sichtbar.
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

subprojects {
    plugins.withId("org.jetbrains.kotlin.jvm") {
        extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> {
            compilerOptions {
                jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
                allWarningsAsErrors.set(false)
            }
        }
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
            testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
        }
    }
}
