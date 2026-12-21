import org.gradle.api.tasks.testing.Test

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.paparazzi)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
    alias(libs.plugins.dependency.check)
    // 1. INI TAMBAHAN PLUGIN KSP
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.layzee.finance"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.layzee.finance"
        minSdk = 24
        targetSdk = 36
        versionCode = 11
        versionName = "1.10"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    lint {
        // Temuan lama (242 string belum diterjemahkan ke values-in) masuk baseline;
        // error lint BARU tetap menggagalkan build. Perbarui: gradle updateLintBaselineDebug
        baseline = file("lint-baseline.xml")
    }
    testOptions {
        unitTests {
            // Wajib untuk Robolectric (akses resources + manifest di unit test)
            isIncludeAndroidResources = true
        }
    }
}

// Release output file name: Layzeefin.<version>.release.apk, so a finished
// build is easy to recognize in Android Studio and in the downloads folder.
val layzeefinVersionName = android.defaultConfig.versionName ?: "unknown"
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("Layzeefin.$layzeefinVersionName.release.apk")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.biometric)
    // DO NOT REMOVE: fragment pinned to 1.9.1 — MainActivity is a FragmentActivity (for BiometricPrompt);
    // older fragments (< 1.3, pulled in transitively by biometric) still reject requestCode values
    // above 16 bits, while ActivityResultRegistry uses the UPPER 16 bits (>= 0x10000), so every file
    // picker (backup/restore/export) would crash with "Can only use lower 16 bits for requestCode".
    implementation("androidx.fragment:fragment:1.9.1")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("com.google.code.gson:gson:2.15.0")

    // Ronde 1.8: auto backup terjadwal (WorkManager) + password tersimpan terenkripsi (Keystore).
    // work-runtime-ktx 2.12.0 dan security-crypto 1.1.0 adalah rilis stabil terbaru
    // saat eksekusi (Des 2026); fragment tetap dipin 1.9.1 (lihat komentar di atas).
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.documentfile)
    testImplementation(libs.androidx.work.testing)

    // 2. INI TAMBAHAN MESIN ROOM DATABASE
    val room_version = "2.8.5"
    implementation("androidx.room:room-runtime:$room_version")
    ksp("androidx.room:room-compiler:$room_version")
    implementation("androidx.room:room-ktx:$room_version")

    // Compose lint checks (Slack compose-lints): jalan bareng Android Lint
    lintChecks(libs.slack.compose.lint.checks)

    // Tahap 2: LeakCanary (debug saja, tanpa perubahan kode) + Robolectric (unit test di JVM)
    debugImplementation(libs.leakcanary.android)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
// Paparazzi: workaround untuk Gradle 9 (https://github.com/cashapp/paparazzi/issues/2111)
// — HTML test report memakai internal Gradle API yang sudah pindah di Gradle 9.
tasks.withType<Test>().configureEach {
    reports.html.required.set(false)
    // SATU JVM per kelas test: test Robolectric yang jalan sebelum test Paparazzi
    // di JVM yang sama meracuni inisialisasi bridge layoutlib Paparazzi
    // ("Failed to init Bridge", 28 test screenshot gagal massal). Tiap kelas
    // dapat JVM segar supaya urutan alfabetis tidak menentukan hasil.
    forkEvery = 1
    // Robolectric mengunduh android-all dari Maven saat test jalan; teruskan
    // properti proxy milik daemon Gradle ke JVM test agar unduhan itu lolos.
    listOf(
        "http.proxyHost",
        "http.proxyPort",
        "http.proxyUser",
        "http.proxyPassword",
        "https.proxyHost",
        "https.proxyPort",
        "https.proxyUser",
        "https.proxyPassword"
    ).forEach { key ->
        System.getProperty(key)?.let { value -> systemProperty(key, value) }
    }
}

// === Tahap 1: Kebersihan kode (detekt + Spotless/ktlint) ===
// detekt: temuan lama masuk baseline (config/detekt-baseline.xml) supaya adopsi
// tidak memblokir; kode baru wajib bersih. Buat ulang baseline: gradle detektBaseline
detekt {
    buildUponDefaultConfig = true
    allRules = false
    config.setFrom("$projectDir/config/detekt.yml")
    baseline = file("$projectDir/config/detekt-baseline.xml")
    parallel = true
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
    jvmTarget = "11"
    reports {
        html.required.set(true)
        sarif.required.set(true)
    }
}
tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach {
    jvmTarget = "11"
}

// Spotless: format Kotlin ditegakkan ktlint (gaya resmi Kotlin).
// Perbaiki otomatis: gradle spotlessApply — Periksa saja: gradle spotlessCheck
spotless {
    kotlin {
        target("src/main/java/**/*.kt", "src/test/java/**/*.kt", "src/androidTest/java/**/*.kt")
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(
            mapOf(
                "ktlint_code_style" to "android_studio",
                "ij_kotlin_packages_to_use_import_on_demand" to "java.util.*,org.junit.Assert.*,androidx.compose.foundation.*,androidx.compose.foundation.layout.*,androidx.compose.material3.*,androidx.compose.runtime.*,androidx.compose.material.icons.filled.*,androidx.room.*"
            )
        )
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint(libs.versions.ktlint.get())
    }
}

// OWASP Dependency-Check: pindai dependensi terhadap database kerentanan (NVD).
// Jalankan: gradle dependencyCheckAnalyze — laporan di app/build/reports/
// WAJIB API key NVD (gratis): minta di https://nvd.nist.gov/developers/request-an-api-key
// lalu set environment variable NVD_API_KEY (lokal) / secret GitHub (CI).
// Key TIDAK PERNAH ditulis ke file repo.
dependencyCheck {
    formats = listOf("HTML", "JSON")
    // Gagalkan build bila ditemukan kerentanan CVSS 7.0 ke atas (tinggi/kritis)
    failBuildOnCVSS = 7.0f
    nvd {
        apiKey = System.getenv("NVD_API_KEY") ?: ""
    }
}
