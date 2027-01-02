pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

include(":app", ":shared", ":shared-debug")
rootProject.name = "MaimaiData"
