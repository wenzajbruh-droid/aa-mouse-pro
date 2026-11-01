plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "aa.projek.browser"
    compileSdk = 35

    defaultConfig {
        applicationId = "aa.projek.browser"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }

    signingConfigs {
        create("aa") {
            storeFile = rootProject.file("ci/aa-studio.keystore")
            storePassword = "aastudio"; keyAlias = "aastudio"; keyPassword = "aastudio"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("aa")
        }
        debug { signingConfig = signingConfigs.getByName("aa") }
    }
}
