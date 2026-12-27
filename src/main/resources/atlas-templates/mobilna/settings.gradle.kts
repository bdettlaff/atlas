pluginManagement {
    repositories {
        maven { url = uri("@ATLAS_ANDROID_REPO@") }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("@ATLAS_ANDROID_REPO@") }
        google()
        mavenCentral()
    }
}

rootProject.name = "mobile"
include(":app")
