plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.dayl.engine.torrent"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs.useLegacyPackaging = false
    }
}

dependencies {
    implementation(project(":engine-api"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.lt4j.core)
    implementation(libs.lt4j.arm64)
    implementation(libs.lt4j.arm)
    implementation(libs.lt4j.x86)
}