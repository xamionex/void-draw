pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.2"
    id("dev.kikugie.loom-back-compat") version "0.4.4"
}

rootProject.name = providers.gradleProperty("archives_base_name").get()

// The Minecraft version that each jar is built against. The details of each are in stonecutter.properties.toml.
stonecutter {
    create(rootProject) {
        versions("1.21.1", "1.21.3", "1.21.4", "1.21.5", "1.21.8", "1.21.10", "1.21.11", "26.1.2", "26.2", "26.3", "26.4.1")
        vcsVersion = "26.4.1"
    }
}
