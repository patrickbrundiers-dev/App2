plugins { alias(libs.plugins.kotlin.jvm) }

// Beziehung, die über Zeit wächst (docs/BEZIEHUNGSSYSTEM.md). Reine Regeln, ohne Android und ohne Modell.
dependencies {
    api(project(":relationship:consent"))
    testImplementation(kotlin("test"))
}
