plugins { alias(libs.plugins.kotlin.jvm) }

// Gesprächssteuerung ohne Android (Audit 2026-12, WP1a / ADR-047): Schritte eines Chat-Zugs, die vorher nur im
// ChatViewModel standen, hier testbar. Das ViewModel ruft sie auf und erledigt nur noch Oberfläche und Datenbank-Aufrufe.
dependencies {
    api(project(":core:memory"))
    api(project(":relationship:consent"))
    implementation(project(":ai:response-parser"))
    api(project(":ai:prompt"))
    testImplementation(kotlin("test"))
    testImplementation(libs.sqlite.jdbc)
}
