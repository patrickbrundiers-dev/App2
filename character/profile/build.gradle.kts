plugins { alias(libs.plugins.kotlin.jvm) }

// Charakter-Voreinstellungen 2.0 (docs/CHARAKTEREDITOR_PHASE_A.md): Kategorien, Vorlagen, Export und Compiler.
// Reines Kotlin ohne Android und ohne Modell, damit alles in der Cloud testbar ist.
dependencies {
    api(libs.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
}
