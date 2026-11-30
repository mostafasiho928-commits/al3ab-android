import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val signingStorePath = System.getenv("AL3AB_KEYSTORE_PATH")
val signingStorePassword = System.getenv("AL3AB_KEYSTORE_PASSWORD")
val signingKeyAlias = System.getenv("AL3AB_KEY_ALIAS")
val signingKeyPassword = System.getenv("AL3AB_KEY_PASSWORD")
val hasStableSigning = listOf(
    signingStorePath,
    signingStorePassword,
    signingKeyAlias,
    signingKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.al3ab.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.al3ab.app"
        minSdk = 24
        targetSdk = 35

        // versionCode must increase for every distributed update.
        // 1 was used by the first installed prototype; this build is version 2.
        versionCode = 3
        versionName = "0.3.0"
    }

    signingConfigs {
        if (hasStableSigning) {
            create("al3abStable") {
                storeFile = file(signingStorePath!!)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // When the repository secrets are configured, debug APKs also use
            // the same permanent key so test updates do not change signatures.
            if (hasStableSigning) {
                signingConfig = signingConfigs.getByName("al3abStable")
            }
        }
        getByName("release") {
            isMinifyEnabled = false
            if (hasStableSigning) {
                signingConfig = signingConfigs.getByName("al3abStable")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.fromTarget("17")
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.18.0")
}
