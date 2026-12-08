plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.pavlep1.chesscompanion"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.pavlep1.chesscompanion"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}
