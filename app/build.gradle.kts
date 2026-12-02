plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val fixitApiBaseUrl = providers.gradleProperty("FIXIT_API_BASE_URL")
    .orElse(providers.environmentVariable("FIXIT_API_BASE_URL"))
    .orElse("http://10.0.2.2:8000/api/v1/")
val configuredReleaseApiBaseUrl = providers.gradleProperty("FIXIT_API_BASE_URL")
    .orElse(providers.environmentVariable("FIXIT_API_BASE_URL"))
val releaseApiBaseUrl = configuredReleaseApiBaseUrl.orElse("https://invalid.example/api/v1/").get()

android {
    namespace = "com.fixit.mobile"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.fixit.mobile"
        minSdk = 26
        targetSdk = 36
        versionCode = 900
        versionName = "0.9.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\"" + fixitApiBaseUrl.get() + "\"")
    }
    buildTypes {
        getByName("release") {
            buildConfigField("String", "API_BASE_URL", "\"" + releaseApiBaseUrl + "\"")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

val validateProductionApiUrl = tasks.register("validateProductionApiUrl") {
    doLast {
        val apiUrl = configuredReleaseApiBaseUrl.orNull
        if (apiUrl.isNullOrBlank() || !apiUrl.startsWith("https://") || !apiUrl.endsWith("/")) {
            throw GradleException(
                "Release builds require FIXIT_API_BASE_URL to be an HTTPS URL ending in /, " +
                    "for example https://api.example.com/api/v1/"
            )
        }
    }
}

tasks.configureEach {
    if (name.contains("Release")) {
        dependsOn(validateProductionApiUrl)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.navigation:navigation-compose:2.9.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.security:security-crypto:1.1.0-alpha07")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
