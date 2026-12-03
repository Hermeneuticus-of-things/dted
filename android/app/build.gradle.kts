import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val releaseSigningProps = Properties().apply {
    val candidates = listOf(
        rootProject.file("signing.properties"),
        file("${System.getProperty("user.home")}/.dted-signing/signing.properties"),
    )
    candidates.firstOrNull { it.exists() }?.let { f ->
        FileInputStream(f).use { load(it) }
    }
}

val envKeystoreFile = System.getenv("DTED_KEYSTORE_FILE") ?: releaseSigningProps.getProperty("storeFile")
val envKeystorePass = System.getenv("DTED_KEYSTORE_PASSWORD") ?: releaseSigningProps.getProperty("storePassword")
val envKeyAlias = System.getenv("DTED_KEY_ALIAS") ?: releaseSigningProps.getProperty("keyAlias")
val envKeyPass = System.getenv("DTED_KEY_PASSWORD") ?: releaseSigningProps.getProperty("keyPassword")
val hasReleaseSigning = !envKeystoreFile.isNullOrBlank() &&
    file(envKeystoreFile).exists() &&
    !envKeystorePass.isNullOrBlank() &&
    !envKeyAlias.isNullOrBlank() &&
    !envKeyPass.isNullOrBlank()

android {
    namespace = "com.dted.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dted.android"
        minSdk = 26
        targetSdk = 35
        versionCode = 71
        versionName = "0.7.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildFeatures {
        buildConfig = true
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            dimension = "distribution"
            buildConfigField("boolean", "ENABLE_SELF_UPDATER", "true")
            buildConfigField("boolean", "ENABLE_QNN_NPU", "true")
        }
        create("foss") {
            dimension = "distribution"
            versionNameSuffix = "-foss"
            buildConfigField("boolean", "ENABLE_SELF_UPDATER", "false")
            buildConfigField("boolean", "ENABLE_QNN_NPU", "false")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(envKeystoreFile!!)
                storePassword = envKeystorePass
                keyAlias = envKeyAlias
                keyPassword = envKeyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    // Qualcomm Hexagon HTP V79 NPU (doar în flavor-ul `full`; flavor-ul `foss` F-Droid rămâne 100% open-source)
    "fullImplementation"("com.microsoft.onnxruntime:onnxruntime-android-qnn:1.29.0")
    "fullImplementation"("com.qualcomm.qti:qnn-runtime:2.51.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}
