pluginManagement { repositories { mavenCentral(); google(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositories { mavenCentral(); google() }
    versionCatalogs { create("libs") { from(files("../gradle/libs.versions.toml")) } }
}
rootProject.name = "EuthopiarDesktop"
include(":core-model", ":core-network", ":core-addons", ":core-storage", ":core-sync", ":core-designsystem", ":core-cache", ":feature-search")
