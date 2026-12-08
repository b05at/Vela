plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val shVersionName: String = System.getenv("VERSION_NAME") ?: "0.1.0"
val shVersionCode: Int = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1

android {
    namespace = "at.b05.vela.setup"
    compileSdk = 35

    defaultConfig {
        applicationId = "at.b05.vela.setup"
        minSdk = 29
        targetSdk = 34
        versionCode = shVersionCode
        versionName = shVersionName
        buildConfigField("String", "UPDATE_REPO", "\"b05at/Vela\"")
    }

    signingConfigs {
        create("release") {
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
        debug { signingConfig = signingConfigs.getByName("release") }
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

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/INDEX.LIST",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/BCKEY.*",
            )
        }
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
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // ADB über WLAN inkl. Kopplung (Wireless Debugging, TLS 1.3 über Conscrypt)
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    // Selbstsigniertes Zertifikat für die ADB-Kopplung
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.81")
}
