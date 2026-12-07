plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp") version "2.0.21-1.0.28"
}
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

val ciKeystorePath = System.getenv("CHW_TRACKER_KEYSTORE_FILE")
val ciKeystorePassword = System.getenv("CHW_TRACKER_KEYSTORE_PASSWORD")
val ciKeyAlias = System.getenv("CHW_TRACKER_KEY_ALIAS")
val ciKeyPassword = System.getenv("CHW_TRACKER_KEY_PASSWORD")
val ciSigningConfigured = listOf(
    ciKeystorePath,
    ciKeystorePassword,
    ciKeyAlias,
    ciKeyPassword
).all { !it.isNullOrBlank() }

android {
    signingConfigs {
        if (ciSigningConfigured) {
            create("ci") {
                storeFile = file(ciKeystorePath!!)
                storePassword = ciKeystorePassword!!
                keyAlias = ciKeyAlias!!
                keyPassword = ciKeyPassword!!
            }
        }
    }
    buildTypes {
        getByName("debug") {
            // Use the supplied stable key only when every required value exists.
            // Local tests and unconfigured/fork builds retain Android's default debug key.
            if (ciSigningConfigured) {
                signingConfig = signingConfigs.getByName("ci")
            }
        }
    }
    namespace = "com.example.chwtracker"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.chwtracker"
        minSdk = 26
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 4
        versionName = "1.2.1-stage1"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    defaultConfig {
        // GitHub Actions injects the immutable run number; local builds remain identifiable by versionCode.
        buildConfigField("String", "BUILD_NUMBER", "\\"${System.getenv("GITHUB_RUN_NUMBER")?.takeIf { it.isNotBlank() } ?: "LOCAL"}\\"")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    kspTest("androidx.room:room-compiler:2.6.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.room:room-testing:2.6.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
}
