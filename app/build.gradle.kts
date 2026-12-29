import java.util.Properties

// =====================================================================
// app/build.gradle.kts
// File konfigurasi build & daftar library yang dipakai aplikasi APLIKASIKU.
// =====================================================================
plugins {
    alias(libs.plugins.android.application)   // Plugin utama aplikasi Android
    alias(libs.plugins.kotlin.compose)        // Plugin Jetpack Compose untuk tampilan UI modern
    alias(libs.plugins.kotlin.serialization)  // Plugin konversi otomatis JSON <-> object Kotlin
}

// Baca alamat API dari file local.properties (yang tidak ikut di-push ke GitHub)
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val apiBaseUrl: String = localProps
    .getProperty("API_BASE_URL", "https://api-aplikasiku.rafli-tugas.workers.dev/")
    .trim()
    .removeSurrounding("\"")
    .let { if (it.endsWith("/")) it else "$it/" }

android {
    namespace = "com.example.aplikasiku"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.aplikasiku"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Ekspos API_BASE_URL ke dalam class BuildConfig agar bisa dibaca di Kotlin
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildTypes {
        release {
            // Aktifkan optimasi & obfuscation R8 pada build Release biar kode aman & APK lebih kecil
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
    // ----- Tampilan Modern (Jetpack Compose + Material 3 + Ikon Lengkap) -----
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)

    // ----- Arsitektur MVVM (ViewModel, Lifecycle, & Coroutines) -----
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    // ----- Networking: Retrofit + OkHttp Interceptor/Authenticator + Serialization -----
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp.core)
    implementation(libs.kotlinx.serialization.json)

    // ----- Keamanan: EncryptedSharedPreferences AES-256 + Android Keystore -----
    implementation(libs.androidx.security.crypto)

    // ----- DataStore Preferences (simpan tema Light/Dark & pengaturan notifikasi) -----
    implementation(libs.androidx.datastore.preferences)

    // ----- Pengujian (Testing) -----
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
