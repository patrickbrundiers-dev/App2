plugins { alias(libs.plugins.kotlin.jvm) }

dependencies {
    api(project(":ai:engine-api"))
    api(project(":ai:prompt"))
    implementation(project(":ai:response-parser"))
    api(project(":relationship:consent"))
    // Konsistenz-Benchmark (5.0): Figurenprofile und Compiler wie im Chat (nur lesen, keine Datenbank).
    api(project(":character:profile"))
    implementation(project(":relationship:state"))
    // Chatverlauf 2.0 (Phase E): Gesprächsfluss wie im Chat (TimeLens, ChatFlow, StyleController), nur im Speicher.
    implementation(project(":conversation"))
    api(libs.kotlinx.serialization.json)
    testImplementation(project(":ai:engine-fake"))
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.sqlite.jdbc)
}

tasks.test {
    systemProperty("vera.dialogueDir", rootProject.file("tests/dialogue/scenarios").absolutePath)
}
