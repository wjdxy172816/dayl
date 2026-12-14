plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.dayl.engine.sites"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":engine-api"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okhttp)
}