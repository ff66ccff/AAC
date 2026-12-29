rootProject.name = "aac"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

include("aac-api")
include("aac-core")
include("aac-mapping")
include("aac-agent")
include("aac-game")
include("aac-launcher")

project(":aac-api").projectDir = file("modules/aac-api")
project(":aac-core").projectDir = file("modules/aac-core")
project(":aac-mapping").projectDir = file("modules/aac-mapping")
project(":aac-agent").projectDir = file("modules/aac-agent")
project(":aac-game").projectDir = file("modules/aac-game")
project(":aac-launcher").projectDir = file("modules/aac-launcher")
