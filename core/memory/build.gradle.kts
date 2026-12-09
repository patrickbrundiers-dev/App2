plugins { alias(libs.plugins.kotlin.jvm) }

// Gedächtnis (ADR-026, ADR-028): Schema, Migrationen und Logik als reines JVM-Modul.
// Auf dem Gerät steckt SQLCipher dahinter, in den Tests echtes SQLite mit FTS5 (sqlite-jdbc).
dependencies {
    api(project(":core:model"))
    api(project(":relationship:state"))
    api(project(":character:profile"))
    testImplementation(kotlin("test"))
    testImplementation(libs.sqlite.jdbc)
}
