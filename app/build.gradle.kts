plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.campus.assistant"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.campus.assistant"
        minSdk = 31
        targetSdk = 36
        versionCode = 46
        versionName = "1.1.0"
        val casHost=System.getenv("CAMPUS_CAS_HOST").orEmpty().trim().lowercase().ifBlank { "campus-assistant.invalid" }
        require(casHost.matches(Regex("[a-z0-9][a-z0-9.-]{1,251}[a-z0-9]"))) { "Invalid CAMPUS_CAS_HOST" }
        manifestPlaceholders["campusCasHost"] = casHost
        val cloudId=System.getenv("CAMPUS_UCLOUD_CLIENT_ID").orEmpty().trim()
        val cloudSecret=System.getenv("CAMPUS_UCLOUD_CLIENT_SECRET").orEmpty()
        require(cloudId.matches(Regex("[A-Za-z0-9_.-]*")) && cloudSecret.matches(Regex("[A-Za-z0-9_.~-]*"))) { "Invalid ucloud client configuration" }
        // Native apps cannot keep a confidential OAuth secret secret. Configure only
        // a school-approved public/native client, never a confidential server secret.
        require(cloudSecret.isEmpty()) { "Do not embed a confidential client secret in APK" }
        buildConfigField("String","CAMPUS_UCLOUD_CLIENT_ID","\"$cloudId\"")
        buildConfigField("String","CAMPUS_UCLOUD_CLIENT_SECRET","\"\"")
        buildConfigField("String", "CAMPUS_CAS_HOST", "\"$casHost\"")
    }
    signingConfigs {
        create("release") {
            val ksPath = System.getenv("CAMPUS_KEYSTORE_PATH")
            if (!ksPath.isNullOrBlank()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("CAMPUS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CAMPUS_KEY_ALIAS")
                keyPassword = System.getenv("CAMPUS_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (!System.getenv("CAMPUS_KEYSTORE_PATH").isNullOrBlank()) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("io.github.neoruaa.glasmio:glasmio-scaffold:0.1.6")
    implementation("io.github.neoruaa.glasmio:glasmio-preference:0.1.6")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.navigation:navigation-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.browser:browser:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("io.coil-kt.coil3:coil-compose:3.2.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.2.0")
    // Official Tencent SDK 3.5.20; fetch via scripts/prepare_qq_sdk.py before building.
    implementation(files("libs/qq-open-sdk-3.5.20.jar"))
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    testImplementation("junit:junit:4.13.2")
}
