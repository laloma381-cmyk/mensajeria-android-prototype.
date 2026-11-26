plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Explicit variant tasks (e.g. assembleRelease) and aggregate packaging tasks
// (build/assemble/bundle) must enforce production signing. Debug-only tasks
// remain available locally without the production keystore.
val releaseRequested = gradle.startParameter.taskNames.any { requestedTask ->
    val taskName = requestedTask.substringAfterLast(':')
    taskName.contains("Release", ignoreCase = true) ||
        taskName.equals("build", ignoreCase = true) ||
        taskName.equals("assemble", ignoreCase = true) ||
        taskName.equals("bundle", ignoreCase = true)
}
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

// A local debug build must remain possible without production signing secrets.
// Release and aggregate packaging builds still require the permanent keystore.
if (releaseRequested && !hasReleaseSigning) {
    throw GradleException("CAJUMA exige el keystore permanente para compilar release. Configura los cuatro secretos de firma.")
}
if (releaseRequested && (cajumaVersionCode == null || cajumaVersionCode <= 0)) {
    throw GradleException("CAJUMA_VERSION_CODE debe ser un entero positivo.")
}

android {
    namespace = "com.proyecto.mensajeria"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.proyecto.mensajeria"
        minSdk = 26
        targetSdk = 35
        versionCode = cajumaVersionCode ?: 7
        versionName = "0.7.${cajumaVersionCode ?: 7}"
        buildConfigField("String", "SUPABASE_URL", "\"$cajumaUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$cajumaAnonKey\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("cajumaPermanent") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // Use Android's standard debug keystore for local development.
            signingConfig = signingConfigs.getByName("debug")
        }
        getByName("release") {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("cajumaPermanent")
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
    implementation("com.android.billingclient:billing-ktx:7.1.1")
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
