plugins { alias(libs.plugins.kotlin.jvm) }

dependencies {
    api(project(":ai:engine-api"))
    testImplementation(kotlin("test"))
    // Charakter-System 4.0: Ende-zu-Ende-Test Profil-Compiler → Systemprompt
    testImplementation(project(":character:profile"))
}
