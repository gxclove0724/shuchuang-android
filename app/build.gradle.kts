plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.shuchuang.railway"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.shuchuang.railway"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
}
