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

rootProject.name = "dayl"

include(":app")
include(":core")
include(":engine-api")
include(":engine-http")
include(":engine-torrent")
include(":engine-sniff")
include(":engine-native")