pluginManagement {
    repositories {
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
        google()
        mavenCentral()
    }
}

rootProject.name = "HundredWidgets"

include(":app")
// V2: the redesign, a second app next to V1 (installs as "100Widgets V2"). docs/V2.md.
include(":app-v2")
include(":core:model")
include(":core:database")
include(":core:data")
include(":widget:designs")
include(":widget:engine")
include(":widget:data")
