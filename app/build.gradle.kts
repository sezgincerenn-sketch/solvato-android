// Uygulama modülü: Compose ekranları (yalnız çizer; mantık ve metin `core`'da). Paket adı com.solvato.app.
// Sürüm kodu CI'da 2000 + koşu numarası (SURUM_KODU); imza anahtarı CI sırrından (android-dahili-test.yml).
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.solvato.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.solvato.app"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("SURUM_KODU") ?: "1").toInt()
        versionName = "1.0"
    }

    signingConfigs {
        create("yayin") {
            val dosya = System.getenv("IMZA_DOSYASI")
            if (dosya != null) {
                storeFile = file(dosya)
                storePassword = System.getenv("IMZA_SIFRESI")
                keyAlias = System.getenv("IMZA_ADI")
                keyPassword = System.getenv("IMZA_SIFRESI")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (System.getenv("IMZA_DOSYASI") != null) signingConfig = signingConfigs.getByName("yayin")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    buildFeatures { compose = true }
}

dependencies {
    implementation("com.solvato:core")
    implementation(project(":widget"))
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
}
