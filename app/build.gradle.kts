plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.poriai.app"
    compileSdk = 35
    ndkVersion = "27.2.12479018"

    signingConfigs {
        create("stableDebug") {
            storeFile = file(System.getenv("PORI_DEBUG_KEYSTORE_PATH") ?: "pori-debug.keystore")
            storePassword = System.getenv("PORI_DEBUG_KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("PORI_DEBUG_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("PORI_DEBUG_KEY_PASSWORD") ?: ""
        }
    }

    defaultConfig {
        applicationId = "com.poriai.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17", "-O3")
                arguments += listOf("-DANDROID_STL=c++_shared")
            }
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        getByName("debug") {
            // Use the stable project key when configured; otherwise let AGP use its
            // default debug key so CI can still compile/test without private secrets.
            val stableKeyPath = System.getenv("PORI_DEBUG_KEYSTORE_PATH")
            val stableKeyConfigured = !stableKeyPath.isNullOrBlank() &&
                !System.getenv("PORI_DEBUG_KEYSTORE_PASSWORD").isNullOrBlank() &&
                !System.getenv("PORI_DEBUG_KEY_ALIAS").isNullOrBlank() &&
                !System.getenv("PORI_DEBUG_KEY_PASSWORD").isNullOrBlank() &&
                file(stableKeyPath).isFile
            if (stableKeyConfigured) signingConfig = signingConfigs.getByName("stableDebug")
        }
    }

    buildFeatures {
        compose = true
        prefab = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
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
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.mediapipe:tasks-vision:0.10.14")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.oboe:oboe:1.11.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:rules:1.6.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
