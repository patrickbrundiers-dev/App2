import com.android.build.api.artifact.SingleArtifact

plugins {
    id("com.android.application")
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "de.vera.app"
    // Compose/AndroidX (BOM 2026.11.01) verlangen API 37.1.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "de.vera.app"
        minSdk = 31
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = "0.2.0-phase2"
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        // Feste Signatur aus GitHub-Secrets, damit Updates ohne Deinstallation (und ohne Datenverlust) möglich sind.
        // Ohne Secrets wird mit dem Debug-Schlüssel des Runners signiert (dann ändert sich die Signatur je Lauf).
        val ks = System.getenv("VERA_KEYSTORE_FILE")
        if (ks != null && file(ks).exists()) {
            create("vera") {
                storeFile = file(ks)
                storePassword = System.getenv("VERA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("VERA_KEY_ALIAS")
                keyPassword = System.getenv("VERA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("vera") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        // Native Bibliotheken unkomprimiert und ausgerichtet lassen (schnelleres Laden).
        jniLibs { useLegacyPackaging = false }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    sourceSets {
        // Dialogszenarien aus dem Repo werden als Assets mitgeliefert.
        getByName("main").assets.directories.add(rootProject.file("tests/dialogue").absolutePath)
    }
}

// Sprachausgabe/-eingabe (ADR-032): sherpa-onnx als AAR von GitHub (nicht auf Maven Central). Die CI lädt die Datei
// vor dem Bauen und prüft die Prüfsumme; lokal: scripts/fetch-sherpa.sh.
val sherpaAar = file("libs/sherpa-onnx-1.13.8.aar")

dependencies {
    implementation(files(sherpaAar))
    implementation(project(":ai:voice"))
    implementation(project(":ai:engine-litertlm"))
    implementation(project(":ai:engine-llamacpp"))
    implementation(project(":ai:engine-fake"))
    implementation(project(":core:storage"))
    implementation(project(":core:memory"))
    implementation(project(":relationship:consent"))
    implementation(project(":relationship:state"))
    implementation(project(":ai:prompt"))
    implementation(project(":ai:response-parser"))
    implementation(project(":bench"))
    implementation(project(":conversation"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite)
}

// Datenschutz-Prüfung (PRIVACY_AND_SECURITY.md §2): Das zusammengeführte Manifest darf keine
// Netzwerk-, Standort-, Kamera- oder Werbeberechtigungen enthalten – auch nicht über Bibliotheken.
abstract class VerifyManifestTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val forbidden = listOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.ACCESS_WIFI_STATE",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.CAMERA",
            "android.permission.READ_CONTACTS",
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.MANAGE_EXTERNAL_STORAGE",
            "com.google.android.gms.permission.AD_ID",
            "com.android.vending.BILLING",
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.FOREGROUND_SERVICE_DATA_SYNC",
        )
        val text = mergedManifest.get().asFile.readText()
        val requested = Regex("""<uses-permission(?:-sdk-23)?\s[^>]*android:name="([^"]+)"""")
            .findAll(text).map { it.groupValues[1] }.toSortedSet()
        val violations = requested.filter { it in forbidden }
        val allowBackupOff = Regex("""android:allowBackup="false"""").containsMatchIn(text)
        report.get().asFile.writeText(
            "Angeforderte Berechtigungen:\n" + requested.joinToString("\n") { "  $it" } +
                "\nallowBackup=false: $allowBackupOff\n",
        )
        if (violations.isNotEmpty()) {
            throw GradleException("Verbotene Berechtigungen im Manifest: $violations (siehe PRIVACY_AND_SECURITY.md)")
        }
        if (!allowBackupOff) throw GradleException("android:allowBackup muss false sein")
    }
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val task = tasks.register<VerifyManifestTask>("verify${name}Manifest") {
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            report.set(layout.buildDirectory.file("reports/manifest/${variant.name}-permissions.txt"))
        }
        tasks.matching { it.name == "assemble$name" }.configureEach { dependsOn(task) }
    }
}
