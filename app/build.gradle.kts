plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val cajumaVersionCode = System.getenv("CAJUMA_VERSION_CODE")?.toIntOrNull() ?: 7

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

android {
    namespace = "com.proyecto.mensajeria"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.proyecto.mensajeria"
        minSdk = 26
        targetSdk = 35
        versionCode = cajumaVersionCode
        versionName = "0.7.$cajumaVersionCode"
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

// Generate all legacy launcher densities from the single approved family portrait.
// This keeps the image source in Git and ensures every APK build contains the
// correct mipmap assets without relying on Android's generic launcher artwork.
val generateCajumaLauncherIcons by tasks.registering {
    val sourceFile = layout.projectDirectory.file("src/main/res/drawable-nodpi/cajuma_family_icon.png")
    inputs.file(sourceFile)
    outputs.dir(layout.projectDirectory.dir("src/main/res/mipmap-mdpi"))
    doLast {
        val source = javax.imageio.ImageIO.read(sourceFile.asFile)
        val densities = mapOf(
            "mipmap-mdpi" to 48,
            "mipmap-hdpi" to 72,
            "mipmap-xhdpi" to 96,
            "mipmap-xxhdpi" to 144,
            "mipmap-xxxhdpi" to 192
        )
        densities.forEach { (folder, size) ->
            val directory = file("src/main/res/$folder")
            directory.mkdirs()
            val scaled = java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            val graphics = scaled.createGraphics()
            graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            graphics.drawImage(source, 0, 0, size, size, null)
            graphics.dispose()
            javax.imageio.ImageIO.write(scaled, "png", file("$directory/ic_launcher.png"))
            javax.imageio.ImageIO.write(scaled, "png", file("$directory/ic_launcher_round.png"))
        }
    }
}
tasks.named("preBuild").configure {
    dependsOn(generateCajumaLauncherIcons)
}
