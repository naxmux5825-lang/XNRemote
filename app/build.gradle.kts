plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    buildFeatures { buildConfig = true }
    namespace = "com.xnremote.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.xnremote.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "TURN_URL", "\"${providers.gradleProperty("TURN_URL").orElse("").get()}\"")
        buildConfigField("String", "TURN_USERNAME", "\"${providers.gradleProperty("TURN_USERNAME").orElse("").get()}\"")
        buildConfigField("String", "TURN_CREDENTIAL", "\"${providers.gradleProperty("TURN_CREDENTIAL").orElse("").get()}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.github.webrtc-sdk:android:150.7871.10")
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")
}
