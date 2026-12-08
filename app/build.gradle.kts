plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Version kommt aus der CI (GitHub Actions); lokal Fallback.
val shVersionName: String = System.getenv("VERSION_NAME") ?: "0.1.0"
val shVersionCode: Int = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1

android {
    namespace = "at.b05.vela"
    compileSdk = 35

    defaultConfig {
        applicationId = "at.b05.vela"
        minSdk = 29          // Android 10
        targetSdk = 34
        versionCode = shVersionCode
        versionName = shVersionName
        buildConfigField("String", "UPDATE_REPO", "\"b05at/Vela\"")
    }

    // Zwei Varianten: Handy/Tablet und Android TV (eigene App-ID, beide parallel installierbar)
    flavorDimensions += "device"
    productFlavors {
        create("phone") {
            dimension = "device"
            buildConfigField("Boolean", "IS_TV", "false")
        }
        create("tv") {
            dimension = "device"
            applicationIdSuffix = ".tv"
            buildConfigField("Boolean", "IS_TV", "true")
        }
    }

    signingConfigs {
        create("release") {
            // Eigener Schlüssel über GitHub-Secrets möglich, sonst der feste Repo-Schlüssel.
            // Wichtig: immer derselbe Schlüssel, sonst funktionieren In-App-Updates nicht.
            val ks = System.getenv("VELA_KEYSTORE_FILE")
            storeFile = if (ks != null) file(ks) else rootProject.file("keystore/vela.jks")
            storePassword = System.getenv("VELA_KEYSTORE_PASSWORD") ?: "velavela"
            keyAlias = System.getenv("VELA_KEY_ALIAS") ?: "vela"
            keyPassword = System.getenv("VELA_KEY_PASSWORD") ?: "velavela"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
}
