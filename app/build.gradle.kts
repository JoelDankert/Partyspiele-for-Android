import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val signDir = File(System.getProperty("user.home"), ".config/partyspiele-android")
val signPass = File(signDir, "keystore.password")

android {
    namespace = "de.joeld.partyspiele"
    compileSdk = 37
    defaultConfig {
        applicationId = "de.joeld.partyspiele"
        minSdk = 29
        targetSdk = 36
        versionCode = 45
        versionName = "2.28"
    }
    signingConfigs {
        create("release") {
            storeFile = File(signDir, "partyspiele-release.jks")
            storePassword = if (signPass.exists()) signPass.readText().trim() else ""
            keyAlias = "partyspiele"
            keyPassword = storePassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            vcsInfo.include = false
            isShrinkResources = true
            // Without the private key (e.g. a fresh clone) the release APK is built unsigned.
            if (signPass.exists()) signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    // "fdroid" leaves out the optional 18+ lists and has a CC0 narrator voice; the code is identical.
    flavorDimensions += "content"
    productFlavors {
        create("full") { dimension = "content" }
        create("fdroid") { dimension = "content" }
    }
    // Reproducible builds: no encrypted dependency blob, no VCS stamp.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    testImplementation("junit:junit:4.13.2")
}
