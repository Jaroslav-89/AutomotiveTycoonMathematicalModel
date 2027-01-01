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
