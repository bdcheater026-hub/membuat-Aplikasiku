// =====================================================================
// settings.gradle.kts
// Mendaftarkan modul Android kita dengan nama `:frontend` agar di
// Android Studio (dan GitHub) terlihat terpisah rapi:
//   - folder `frontend/` -> Aplikasi Android (Kotlin + Jetpack Compose)
//   - folder `backend/`  -> Server API (Cloudflare Workers + SQL Supabase)
// =====================================================================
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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "aplikasiku"
include(":frontend")
