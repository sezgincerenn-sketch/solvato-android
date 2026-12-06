// Solfado Android: Gradle ana yapısı. `core` ayrı bir yapı (saf Kotlin/JVM, Android SDK'sız Linux'ta test edilir);
// `app` (Compose ekranları) ve `widget` (Glance) Android modülleri. docs: solvato-ios docs/ozellikler/android.md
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
include(":app", ":widget")
