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
        versionCode = 31
        versionName = "3.0.0"
    }

    // Separate APKs avoid shipping native libraries for the wrong device ABI.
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
    implementation(files("libs/sherpa-onnx.aar"))
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("commons-io:commons-io:2.16.1")
}
