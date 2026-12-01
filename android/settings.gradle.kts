pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "dadsaga"

// The same list as ModuleRules in build-logic: the root `check` fails when the two differ.
include(
    ":domain",
    ":application",
    ":data",
    ":designsystem",
    ":localization",
    ":heroart",
    ":filmkit",
    ":presentation",
    ":widget",
    ":app",
    // The contract's harness, for the replays' tests only (ADR-0093 §6).
    ":contractreplay",
)
