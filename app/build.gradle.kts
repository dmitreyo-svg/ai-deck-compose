plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    signingConfigs {
        getByName("debug") {
            val kf = rootProject.file("aideck.jks")
            if (kf.exists()) {
                storeFile = kf
                storePassword = System.getenv("KS_PASS") ?: "aideck2026"
                keyAlias = "aideck"
                keyPassword = System.getenv("KS_PASS") ?: "aideck2026"
            }
        }
    }
    namespace = "local.aideck.compose"
    compileSdk = 35
    defaultConfig {
        applicationId = "local.aideck.compose"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 10) + 10
        versionName = System.getenv("GITHUB_REF_NAME")?.removePrefix("v")?.takeIf { it.isNotBlank() } ?: "3.0.84-alpha-native"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.02"))
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
}
