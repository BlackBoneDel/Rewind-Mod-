/*
 * :vulkan-bridge — isolated Vulkan capture spike (M2.4-PoC).
 * INVARIANT: this module must NEVER import org.lwjgl.opengl.* (ArchAntiCheatTest).
 */
plugins {
    `java-library`
}



dependencies {
    // Isolated by design: the bridge NEVER imports VulkanMod classes (runtime
    // version gating is string-based in VulkanBridgeModule), so the module
    // resolves with zero external dependencies. Version compat lives in
    // gradle/libs.versions.toml and docs/compat_notes.md.
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    failOnNoDiscoveredTests = false
}
