plugins {
    id("com.android.library")
}

android {
    namespace = "de.vera.ai.engine.litertlm"
    // Compose/AndroidX (BOM 2026.11.01) verlangen API 37.1.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    defaultConfig {
        minSdk = 31
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":ai:engine-api"))
    implementation(libs.litertlm.android)
    implementation(libs.kotlinx.coroutines.android)
}
