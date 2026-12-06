// Saf Kotlin/JVM kitaplık: mantık, metinler, TalkBack metinleri, nota çizim verisi, ses sentezi, kalıcılık biçimi.
// Çalışma zamanı bağımlılığı yok (yalnız Kotlin standart kitaplığı); testler JUnit ile.
plugins {
    kotlin("jvm") version "2.2.0"
    `java-library`
}
group = "com.solvato"
version = "1.0"

// Android uygulaması da Java 17 bayt kodu bekler; araç zinciri indirilmez, kurulu JDK (17+) kullanılır.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
