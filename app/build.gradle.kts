plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.chibicompanion"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.chibicompanion"
        minSdk = 26
        targetSdk = 35
        versionCode = 29
        versionName = "2.1.0-compat"
    }

    // Separate APKs avoid shipping 64-bit-only native libraries to 32-bit devices.
    // sherpa-onnx currently contributes arm64-v8a native binaries only.
    flavorDimensions += "deviceAbi"
    productFlavors {
        create("arm64") {
            dimension = "deviceAbi"
            ndk { abiFilters += listOf("arm64-v8a") }
            versionNameSuffix = "-arm64"
        }
        create("legacy32") {
            dimension = "deviceAbi"
            ndk { abiFilters += listOf("armeabi-v7a") }
            versionNameSuffix = "-armv7"
        }
    }

    signingConfigs {
        create("release") {
            val storePath = System.getenv("CHIBI_STORE_FILE")
            if (!storePath.isNullOrBlank()) {
                storeFile = file(storePath)
                storePassword = System.getenv("CHIBI_STORE_PASSWORD")
                keyAlias = System.getenv("CHIBI_KEY_ALIAS")
                keyPassword = System.getenv("CHIBI_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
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
    // Offline wake-word native binaries are currently arm64-only.
    // The legacy32 flavor excludes those binaries via its ABI filter and disables wake-word UI.
    implementation(files("libs/sherpa-onnx.aar"))
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("commons-io:commons-io:2.16.1")
}
