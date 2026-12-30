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

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
    ivy {
      name = "DiscordSocialSdkRelease"
      url = uri("https://github.com/Itzarataka/Flowborn-/releases/download/v1.2.0-beta-3/")
      patternLayout {
        artifact("[artifact].[ext]")
      }
      metadataSources {
        artifact()
      }
      content {
        includeModule("com.discord", "discord_partner_sdk")
      }
    }
  }
}

rootProject.name = "Flowborn"

include(":app")
