plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.dted.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dted.android"
        minSdk = 26
        targetSdk = 35
        versionCode = 60
        versionName = "0.6.60"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    packaging {
        jniLibs {
            // Necesar pentru Qualcomm FastRPC (libQnnHtpV79Skel.so se încarcă din nativeLibraryDir pe disc)
            useLegacyPackaging = true
            // Păstrăm strict arm64-v8a + doar bibliotecile QNN HTP V79 (SM8750), fără libQnnHtpPrepare.so (80 MB)
            excludes += listOf(
                "lib/armeabi-v7a/**",
                "lib/x86/**",
                "lib/x86_64/**",
                "lib/arm64-v8a/libQnnHtpPrepare.so",
                "lib/arm64-v8a/libQnnDsp*.so",
                "lib/arm64-v8a/libQnnGpu.so",
                "lib/arm64-v8a/libQnnHtpV68*.so",
                "lib/arm64-v8a/libQnnHtpV69*.so",
                "lib/arm64-v8a/libQnnHtpV73*.so",
                "lib/arm64-v8a/libQnnHtpV75*.so",
                "lib/arm64-v8a/libQnnHtpV81*.so",
            )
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
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity-ktx:1.9.3")

    // Qualcomm Hexagon HTP V79 NPU (ONNX Runtime QNN EP + QAIRT 2.51.0 V79 Stub/Skel)
    implementation("com.microsoft.onnxruntime:onnxruntime-android-qnn:1.29.0")
    implementation("com.qualcomm.qti:qnn-runtime:2.51.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}
