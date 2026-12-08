plugins { alias(libs.plugins.kotlin.jvm) }

dependencies {
    api(project(":ai:engine-api"))
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}
