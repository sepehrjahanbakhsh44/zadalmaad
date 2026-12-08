plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ir.sepehr.zadalmaad"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.sepehr.zadalmaad"
        minSdk = 21
        targetSdk = 35
        versionCode = 100095
        versionName = "0.1.95"
    }
}
