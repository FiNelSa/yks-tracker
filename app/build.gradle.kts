plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.example.yks"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.example.yks"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "0.8.2"
    }
    // The key's path and password come from ~/.gradle/gradle.properties, never from this repository.
    // Without them the release build stays unsigned.
    fun secret(name: String) = providers.gradleProperty(name).orNull?.takeIf { it.isNotBlank() }
    val storeSecret = secret("yksStorePassword") ?: secret("yksKeyPassword")   // usually the same, so filling in one is enough
    signingConfigs {
        if (storeSecret != null) create("release") {
            storeFile = secret("yksKeystore")?.let { file(it) }
            storePassword = storeSecret
            keyAlias = secret("yksKeyAlias")
            keyPassword = secret("yksKeyPassword") ?: storeSecret
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            // Compose is slow without R8's optimizations; this also drops unused library code from the APK.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}
dependencies {
    val bom = platform(libs.compose.bom)
    implementation(bom)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.coil.compose)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
