buildscript {
    dependencies {
        // AGP 9 has built-in Kotlin. Pin a current Kotlin Gradle Plugin
        // so Android and Compose use the same Kotlin compiler line.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
}
