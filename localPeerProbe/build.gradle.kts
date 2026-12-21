plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.mamadrones.localpeerprobe"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.mamadrones.localpeerprobe"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-test-only"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
