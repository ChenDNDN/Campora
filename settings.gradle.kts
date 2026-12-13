pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "CampusAssistant"
include(":app")
if(providers.gradleProperty("campusBenchmark").orNull=="true") include(":macrobenchmark")

val glasmioSource = file("third_party/glasmio")
check(glasmioSource.resolve("settings.gradle.kts").isFile) {
    "Initialize Glasmio: git submodule update --init --recursive"
}
includeBuild(glasmioSource) {
    dependencySubstitution {
        listOf("core", "glass", "ui", "scaffold", "preference", "icons").forEach { name ->
            substitute(module("io.github.neoruaa.glasmio:glasmio-$name")).using(project(":glasmio-$name"))
        }
    }
}
