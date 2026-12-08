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
        // libadb-android (ADB-Verbindung inkl. Wireless-Debugging-Kopplung) für „Vela Setup“
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "Vela"
include(":app")
include(":setup")
