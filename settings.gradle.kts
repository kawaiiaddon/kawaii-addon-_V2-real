pluginManagement {
    val loom_version: String by settings
    plugins {
        id("net.fabricmc.fabric-loom-remap") version loom_version
    }
    repositories {
        maven {
            name = "Fabric"
            url = uri("https://maven.fabricmc.net/")
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}
