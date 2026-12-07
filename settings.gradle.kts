// Solfado Android: Gradle ana yapısı. `core` ayrı bir yapı (saf Kotlin/JVM, Android SDK'sız Linux'ta test edilir);
// `app` Android modülü (Compose ekranları ve Glance ana ekran widget'ı). docs: solvato-ios docs/ozellikler/android.md
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "solfado"
includeBuild("core")
include(":app")
