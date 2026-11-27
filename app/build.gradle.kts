import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services) apply false
}

val hasGoogleServicesJson = file("google-services.json").exists()
if (hasGoogleServicesJson) {
    apply(plugin = "com.google.gms.google-services")
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}

val resolvedStorePath: String? = keystoreProps.getProperty("storeFile")
    ?: System.getenv("SIGNING_STORE_FILE")
val resolvedStorePassword: String? = keystoreProps.getProperty("storePassword")
    ?: System.getenv("SIGNING_STORE_PASSWORD")
val resolvedKeyAlias: String? = keystoreProps.getProperty("keyAlias")
    ?: System.getenv("SIGNING_KEY_ALIAS")
val resolvedKeyPassword: String? = keystoreProps.getProperty("keyPassword")
    ?: System.getenv("SIGNING_KEY_PASSWORD")
val resolvedStoreFile = resolvedStorePath?.let { file(it) }
val hasReleaseSigning = resolvedStoreFile != null &&
    resolvedStoreFile.exists() &&
    !resolvedStorePassword.isNullOrBlank() &&
    !resolvedKeyAlias.isNullOrBlank() &&
    !resolvedKeyPassword.isNullOrBlank()

android {
    namespace = "com.example.chessera"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.chessera"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "2.6.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        if (!hasGoogleServicesJson) {
            // Fallback placeholder so clean public clones can compile offline modes without google-services.json
            resValue("string", "default_web_client_id", "000000000000-placeholder.apps.googleusercontent.com")
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = resolvedStoreFile
                storePassword = resolvedStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    // Output a single universal APK that works across all Android CPU architectures (arm64, armv7, x86, x86_64)
    splits {
        abi {
            isEnable = false
        }
    }

    buildTypes {
        debug {
            if (hasReleaseSigning) {
                // Sign debug builds with the same key locally so testing OTA updates never hits signature mismatch
                signingConfig = signingConfigs.getByName("release")
            }
        }
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.activity.compose)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.palette.ktx)
    implementation(libs.dynamicanimation)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)

    // iOS 26 Liquid Glass Backdrop Library
    implementation(libs.kyant.backdrop)

    // Firebase Auth & Cloud Firestore (Free Spark Plan via Firebase BoM)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.kotlinx.coroutines.play.services)

    // Jetpack Credential Manager + Google ID (replaces deprecated play-services-auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
