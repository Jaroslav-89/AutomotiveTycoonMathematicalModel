plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":simulation-core"))
}

application {
    mainClass = "com.jaroapps.automotivetycoon.runner.MainKt"
}

tasks.withType<JavaExec>().configureEach {
    // Keep reports in the repository root so CI and local users find them consistently.
    workingDir = rootProject.projectDir
}
