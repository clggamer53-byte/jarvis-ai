import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.jarvis.ai"
    // Compose 1.13 needs Android API 37.1 (the minor level after 37.0).
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.jarvis.ai"
        minSdk = 26          // Android 8.0 and newer
        targetSdk = 36       // Android 16
        versionCode = 6
        versionName = "1.2.0-beta"
    }

    buildTypes {
        debug {
            // Debug builds are signed with the local debug key. Fine for your own phone.
            isMinifyEnabled = false
        }
        release {
            // Release builds get code shrinking and obfuscation (Phase 10 adds signing).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // Claude proxy HTTP client and SSE stream reader.
    implementation(libs.okhttp)
    // Fingerprint / face / PIN app lock.
    implementation(libs.androidx.biometric)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
