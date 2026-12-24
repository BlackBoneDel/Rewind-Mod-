/*
 * RewindAnything — multi-project build.
 *
 * V4-01: for Minecraft 1.21.11 (obfuscated) the Loom plugin used is
 * `net.fabricmc.fabric-loom-remap` (modImplementation / remapJar path).
 * For the future 26.1+ (unobfuscated) port, the plan switches to
 * `net.fabricmc.fabric-loom` with Java 25 + Gradle 9.4+ (see docs/porting_guide_26_1.md).
 *
 * NOTE (sandbox portability): maven.fabricmc.net is not reachable from every
 * sandbox, so :fabric-client may fail to resolve Loom in restricted environments.
 * That module is intentionally isolated; :core and :api build with plain java-library.
 */
pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        id("net.fabricmc.fabric-loom-remap") version "2.0.0-alpha.9"
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://maven.fabricmc.net/")
        maven("https://api.modrinth.com/maven") {
            name = "Modrinth"
            content { includeGroup("maven.modrinth") }
        }
    }
}

rootProject.name = "rewindanything"

include(":core")
include(":api")
include(":vulkan-bridge")
include(":fabric-client")
