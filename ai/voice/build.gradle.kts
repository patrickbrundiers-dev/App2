plugins { alias(libs.plugins.kotlin.jvm) }

// Stimme und Spracheingabe ohne Android: Sprechtext, Stimmung → Stimmlage, Vorbereitung von Piper-Stimmen (ADR-032).
dependencies {
    api(project(":ai:response-parser"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.commons.compress)
    testImplementation(kotlin("test"))
}
