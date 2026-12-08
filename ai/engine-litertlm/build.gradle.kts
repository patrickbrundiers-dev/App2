plugins {
    id("com.android.library")
}

android {
    namespace = "de.vera.ai.engine.litertlm"
    compileSdk = 36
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
