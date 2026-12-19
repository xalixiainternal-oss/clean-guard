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
rootProject.name = "CleanGuard"
include(":app")
// Modul benchmark hanya ikut bila dipanggil dengan -Pbenchmark, supaya CI biasa tidak terpengaruh.
if (providers.gradleProperty("benchmark").isPresent) include(":macrobenchmark")
