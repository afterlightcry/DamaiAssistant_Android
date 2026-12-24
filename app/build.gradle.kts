
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.damaiassistant"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.damaiassistant"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    // 统一 Java 编译目标为 JDK 17
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // 统一 Kotlin 编译目标为 JVM 17
    kotlinOptions {
        jvmTarget = "17"
    }
}
