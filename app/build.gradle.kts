plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val releaseRequested = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
val cajumaVersionCode = System.getenv("CAJUMA_VERSION_CODE")?.toIntOrNull()
    ?: if (releaseRequested) throw GradleException("CAJUMA_VERSION_CODE es obligatorio para compilar release.")
       else 7

// CAJUMA production Supabase project. The publishable key is intended for
// mobile clients; access to user data is protected by Supabase RLS.
val cajumaUrl = "https://cxdfejzmeqrjhzupdhdb.supabase.co"
val cajumaAnonKey = "sb_publishable_ehPHgUjPgr89ECFdmcTufw_aoOPPx9R"

val releaseStoreFile = System.getenv("CAJUMA_STORE_FILE")
val releaseStorePassword = System.getenv("CAJUMA_STORE_PASSWORD")
val releaseKeyAlias = System.getenv("CAJUMA_KEY_ALIAS")
val releaseKeyPassword = System.getenv("CAJUMA_KEY_PASSWORD")
val hasReleaseSigning = !releaseStoreFile.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

if (releaseRequested && !hasReleaseSigning) {
    throw GradleException("La compilación release de CAJUMA exige el keystore y los cuatro secretos de firma permanentes.")
}
if (releaseRequested && cajumaVersionCode <= 0) {
    throw GradleException("CAJUMA_VERSION_CODE debe ser un entero positivo.")
}

android {
    namespace = "com.proyecto.mensajeria"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.proyecto.mensajeria"
        minSdk = 26
        targetSdk = 35
        versionCode = cajumaVersionCode
        versionName = "1.0.$cajumaVersionCode"
        buildConfigField("String", "SUPABASE_URL", "\"$cajumaUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$cajumaAnonKey\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        getByName("release") {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
    // CameraX para captura y previsualización de cámara en el escáner QR.
    val cameraXVersion = "1.4.2"
    implementation("androidx.camera:camera-core:$cameraXVersion")
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jitsi.react:jitsi-meet-sdk:13.1.0") { isTransitive = true }
    debugImplementation("androidx.compose.ui:ui-tooling")
}

// Launcher artwork is stored as Android resources in Git. Adaptive icons
// use the family portrait as foreground and the CAJUMA teal as background.
// No desktop-only java.awt image processing is run during Android builds.
