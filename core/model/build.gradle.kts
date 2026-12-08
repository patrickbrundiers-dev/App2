plugins { alias(libs.plugins.kotlin.jvm) }

dependencies {
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.serialization.json)
}

// Der Schema-Konsistenztest liest das JSON-Schema aus dem Repo.
tasks.withType<Test>().configureEach {
    systemProperty("vera.schemaDir", rootProject.file("schemas").absolutePath)
    inputs.dir(rootProject.file("schemas"))
}
