import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val cajumaUrl = System.getenv("CAJUMA_SUPABASE_URL")?.takeIf { it.isNotBlank() } ?: "https://cxdfejzmeqrjhzupdhdb.supabase.co"
val cajumaAnonKey = System.getenv("CAJUMA_SUPABASE_ANON_KEY")?.takeIf { it.isNotBlank() } ?: "sb_publishable_ehPHgUjPgr89ECFdmcTufw_aoOPPx9R"

// Clave fija de firma de desarrollo: permite instalar cada APK de CI encima de la anterior.
val stableDebugKeystore = rootProject.file("build/cajuma-debug.keystore")
if (!stableDebugKeystore.exists()) {
    val encodedKey = rootProject.file(".github/keys/cajuma-debug.keystore.b64").readText().trim()
    stableDebugKeystore.parentFile.mkdirs()
    stableDebugKeystore.writeBytes(Base64.getDecoder().decode(encodedKey))
}

android {
    namespace = "com.proyecto.mensajeria"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.proyecto.mensajeria"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.6.0"
        buildConfigField("String", "SUPABASE_URL", "\\"$cajumaUrl\\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\\"$cajumaAnonKey\\"")
    }

    signingConfigs {
        create("stableDebug") {
            storeFile = stableDebugKeystore
            storePassword = "cajuma-debug-store-2026"
            keyAlias = "cajuma-debug"
            keyPassword = "cajuma-debug-key-2026"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("stableDebug")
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
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
