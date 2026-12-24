import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The signing key is kept outside the project. Without it, builds use the standard debug key.
val signingFile = providers.environmentVariable("ELSEWHERE_SIGNING").orNull?.let(::file)?.takeIf { it.exists() }

android {
    namespace = "com.elsewhere.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.elsewhere.app"
        minSdk = 31
        targetSdk = 34
        versionCode = 5
        versionName = "0.5"
    }
    signingConfigs {
        if (signingFile != null) create("elsewhere") {
            val signing = Properties().apply { signingFile.inputStream().use(::load) }
            storeFile = file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }
    buildTypes.configureEach {
        signingConfig = signingConfigs.findByName("elsewhere") ?: signingConfigs.getByName("debug")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    lint { checkReleaseBuilds = false } // Lint is a large separate download that isn't installed here.
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    testImplementation("junit:junit:4.13.2")
}
