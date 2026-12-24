pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Cat2"

include(":androidApp")
include(":composeApp")
include(":shared")
include(":core")
include(":feature")
include(":media-engine")
