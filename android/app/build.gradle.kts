plugins {
    id("com.android.application")
}

android {
    namespace = "com.chadgeist.diamondscorekeeper"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.chadgeist.diamondscorekeeper"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "4.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
