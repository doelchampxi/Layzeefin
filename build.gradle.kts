// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.spotless) apply false
    // Tahap 3: pemindai kerentanan dependensi (OWASP Dependency-Check)
    alias(libs.plugins.dependency.check) apply false

    id("com.google.devtools.ksp") version "2.3.14" apply false
}