import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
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
        applicationId = "io.github.tarunme.chessera"
        minSdk = 24
        targetSdk = 37
        versionCode = 7
        versionName = "2.7.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            isDefault = true
            buildConfigField("boolean", "ENABLE_SELF_UPDATE", "true")
        }
        create("fdroid") {
            dimension = "distribution"
            buildConfigField("boolean", "ENABLE_SELF_UPDATE", "false")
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
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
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

    // FOSS Networking & Custom Tabs OAuth2 PKCE (Apache-2.0)
    implementation(libs.okhttp)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.webkit)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
