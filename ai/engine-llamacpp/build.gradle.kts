plugins {
    id("com.android.library")
}

// Zweite Laufzeit für größere GGUF-Modelle (Vorschlag 7, ADR-034): llama.cpp über eine kleine JNI-Brücke.
android {
    namespace = "de.vera.ai.engine.llamacpp"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    defaultConfig {
        minSdk = 31
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild { cmake { arguments += listOf("-DANDROID_STL=c++_static") } }
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":ai:engine-api"))
    implementation(libs.kotlinx.coroutines.android)
}
