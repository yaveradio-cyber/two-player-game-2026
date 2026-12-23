plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.yaveradio.twoplayer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.yaveradio.twoplayer"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}
