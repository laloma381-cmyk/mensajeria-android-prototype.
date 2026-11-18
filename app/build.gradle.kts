plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CAJUMA production Supabase project. The publishable key is intended for
// mobile clients; access to user data is protected by Supabase RLS.
val cajumaUrl = "https://cxdfejzmeqrjhzupdhdb.supabase.co"
val cajumaAnonKey = "sb_publishable_ehPHgUjPgr89ECFdmcTufw_aoOPPx9R"

android {
    namespace = "com.proyecto.mensajeria"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.proyecto.mensajeria"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.6.0"
        buildConfigField("String", "SUPABASE_URL", "\"$cajumaUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$cajumaAnonKey\"")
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
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jitsi.react:jitsi-meet-sdk:13.1.0") { isTransitive = true }
    debugImplementation("androidx.compose.ui:ui-tooling")
}
