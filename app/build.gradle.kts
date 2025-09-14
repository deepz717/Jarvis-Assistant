plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.jarvis"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.jarvis"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        mlModelBinding = false
    }

    // Prevent compressing .tflite files (optional, can remove if not using TFLite)
    aaptOptions {
        noCompress("tflite")
    }

    packagingOptions {
        jniLibs.useLegacyPackaging = true

        resources {
            pickFirsts.add("META-INF/AL2.0")
            pickFirsts.add("META-INF/LGPL2.1")
            pickFirsts.add("META-INF/INDEX.LIST")
            pickFirsts.add("META-INF/DEPENDENCIES")
        }
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)

    // Vosk for offline speech recognition
    implementation("com.alphacephei:vosk-android:0.3.47")

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
