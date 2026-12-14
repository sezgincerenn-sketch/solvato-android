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

    // Ekran görüntüleri: Robolectric + Roborazzi, emülatörsüz (android.md "Ekran görüntüleri"). Görüntüler
    // app/build/outputs/roborazzi altına yazılır; CI `ekranlar` dalına koyar.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("roborazzi.test.record", "true")
                // Türkçe harfli dosya adları (ders-terms-Artikülasyon) sistemin dil ayarı ne olursa olsun bozulmasın
                it.environment("LC_ALL", "C.UTF-8")
                it.jvmArgs("-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8")
                // Play mağaza görselleri yalnız istenince (-Pmagaza): olağan koşuyu uzatmasın
                if (!project.hasProperty("magaza")) {
                    listOf("*MagazaTablet*", "*MagazaSolfie*").forEach { p -> it.filter.excludeTestsMatching(p) }
                }
            }
        }
    }
}

dependencies {
    implementation("com.solvato:core")
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    // Ana ekran widget'ı (android.md "Widget"): uygulamanın Solfie ve ikon çizimini kullandığı için ayrı modül değil
    implementation("androidx.glance:glance-appwidget:1.1.1")
    // Google ile giriş (android.md "Hesap"): Credential Manager ve Google kimlik kitaplığı
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    // Yedek giriş penceresi (Credential Manager "[16]" verince); Credential Manager'ın Google eklentisi zaten getiriyor
    implementation("com.google.android.gms:play-services-auth:21.1.1")

    // Yalnız testlerde (uygulamaya girmez)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.81.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.81.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
