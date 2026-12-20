plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val uploadKeystorePath = System.getenv("CINERADAR_PLAY_UPLOAD_KEYSTORE_FILE").orEmpty()
val uploadStorePassword = System.getenv("CINERADAR_PLAY_UPLOAD_STORE_PASSWORD").orEmpty()
val uploadKeyAlias = System.getenv("CINERADAR_PLAY_UPLOAD_KEY_ALIAS").orEmpty()
val uploadKeyPassword = System.getenv("CINERADAR_PLAY_UPLOAD_KEY_PASSWORD").orEmpty()
val hasPlayUploadKey = uploadKeystorePath.isNotBlank() &&
    uploadStorePassword.isNotBlank() &&
    uploadKeyAlias.isNotBlank() &&
    uploadKeyPassword.isNotBlank() &&
    file(uploadKeystorePath).isFile

android {
    namespace = "app.cineradar"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sayon.cineradar"
        minSdk = 26
        targetSdk = 36
        // CI assigns monotonically increasing version codes for Play releases.
        val buildNumber = (project.findProperty("buildNumber") as String?)?.toIntOrNull()
        versionCode = buildNumber ?: 1084
        versionName = if (buildNumber != null) "0.7.$buildNumber" else "0.7.1084"
    }

    signingConfigs {
        if (hasPlayUploadKey) {
            create("playUpload") {
                storeFile = file(uploadKeystorePath)
                storePassword = uploadStorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // Debug builds use the runner's temporary debug key. They are not Play releases.
        }
        getByName("release") {
            isMinifyEnabled = false
            if (hasPlayUploadKey) {
                signingConfig = signingConfigs.getByName("playUpload")
            }
        }
    }

    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
