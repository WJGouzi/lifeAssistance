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

rootProject.name = "lifeAssistance"

include(":app")
include(":core:core-tool-api")
include(":core:core-ui")
include(":core:core-audio")
include(":core:core-notify")
include(":core:core-security")
include(":core:core-backup")
include(":feature:feature-pc-trainer")
include(":feature:feature-daily-briefing")
include(":feature:feature-shoulder-care")
include(":feature:feature-knowledge-base")
include(":feature:feature-diet-guide")
