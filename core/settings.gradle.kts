// `core`: SolvatoCore'un (iOS) Kotlin karşılığı. Kendi başına bir Gradle yapısı; Android SDK gerekmez.
//   ./gradlew -p core test
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories { mavenCentral() }
}
rootProject.name = "core"
