plugins { alias(libs.plugins.kotlin.jvm) }

dependencies {
    api(project(":ai:engine-api"))
    api(project(":ai:prompt"))
    implementation(project(":ai:response-parser"))
    api(project(":relationship:consent"))
    implementation(project(":relationship:state"))
    api(libs.kotlinx.serialization.json)
    testImplementation(project(":ai:engine-fake"))
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.test {
    systemProperty("vera.dialogueDir", rootProject.file("tests/dialogue/scenarios").absolutePath)
}
