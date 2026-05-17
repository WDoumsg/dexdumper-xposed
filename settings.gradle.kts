pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        maven("https://artifactory.appodeal.com/appodeal-public/")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://artifactory.appodeal.com/appodeal-public/")
    }
}

rootProject.name = "DexDumper"
include(":native-dumper")
include(":xposed-module")
