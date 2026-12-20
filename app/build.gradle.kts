plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
    id("org.jetbrains.kotlin.plugin.parcelize")
    id("com.google.gms.google-services")
}


android {
    namespace = "com.cag.emergencyactionmessenger"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cag.emergencyactionmessenger"
        minSdk = 28
        targetSdk = 35
        versionCode = 32
        versionName = "0.10.0"

        // CAG-EAM server (Cloudflare Worker) used by the internet send channel.
        buildConfigField("String", "NET_BASE_URL", "\"https://cag-eam-server.cag-eam-server.workers.dev\"")
    }

    buildFeatures { compose = true; buildConfig = true; aidl = true }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.15"
    }

    kotlinOptions { jvmTarget = "17" }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    applicationVariants.all {
        val variant = this
        outputs.all {
            val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            output.outputFileName = "CAG-EAM-v${variant.versionName}-${variant.buildType.name}.apk"
        }
    }
}

// The unit tests read docs/eam-test-vectors.json and can regenerate it, so both the file
// and the regenerate switch must count as inputs or Gradle would skip the test as up to date.
tasks.withType<Test>().configureEach {
    inputs.files(rootProject.file("docs/eam-test-vectors.json")).withPropertyName("eamTestVectors")
    inputs.property("eamRegenerateVectors", System.getenv("EAM_REGENERATE_VECTORS") ?: "")
}

dependencies {
    val roomVersion = "2.6.1"
    val lifecycleVersion = "2.8.6"
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion")
    implementation("com.google.android.gms:play-services-location:21.2.0")
    implementation("org.osmdroid:osmdroid-android:6.1.18")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
    // Invite QR codes: ZXing draws them, Google's code scanner reads them (no camera permission needed).
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    // Unit tests: check the EAM formats against docs/eam-test-vectors.json (shared with the iOS app).
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
