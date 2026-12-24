/*
 * :fabric-client — Minecraft 1.21.11 + Fabric (client-side only).
 *
 * V4-01: obfuscated target 1.21.11 => `net.fabricmc.fabric-loom-remap` with
 * loom.officialMojangMappings(), modImplementation and remapJar.
 */
plugins {
    id("net.fabricmc.fabric-loom-remap")
}

java {
    withSourcesJar()
}

dependencies {
    minecraft("com.mojang:minecraft:${property("minecraftVersion")}")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${property("fabricLoaderVersion")}")
    // V4-03: real artifact id is `fabric-api` (never `fabric`)
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("fabricApiVersion")}")

    implementation(project(":core"))
    implementation(project(":api"))

    // Bundle the pure-Java modules + zstd (INV-04) into the remapped mod jar (JIJ).
    include(project(":core"))
    include(project(":api"))
    include("com.github.luben:zstd-jni:${property("zstdJniVersion")}")

    // ModMenu integration is entrypoint-declared in fabric.mod.json (string-based),
    // so no compileOnly dependency is needed — this keeps resolution independent
    // from the Modrinth maven and speeds up configuration.
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

tasks.withType<Javadoc>().configureEach {
    (options as CoreJavadocOptions).addStringOption("Xdoclint:none", "-quiet")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    failOnNoDiscoveredTests = false
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("fabric.mod.json") {
        expand(mapOf("version" to version))
    }
}
