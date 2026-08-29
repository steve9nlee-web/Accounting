plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.accounting.gl"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.accounting.gl"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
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
    packaging {
        resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    // Google Sign-In (OAuth token for the Drive REST API)
    implementation("com.google.android.gms:play-services-auth:21.2.0")
    // HTTP client for Google Drive REST calls
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // PDF text extraction for bank statements
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
