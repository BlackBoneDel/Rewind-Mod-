/*
 * :vulkan-bridge — isolated Vulkan capture spike (M2.4-PoC).
 * INVARIANT: this module must NEVER import org.lwjgl.opengl.* (ArchAntiCheatTest).
 */
plugins {
    `java-library`
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    // Isolated: VulkanMod compileOnly only (plan V4.0 §3.2). May not resolve in
    // sandboxes without Modrinth maven access — this is expected and non-fatal
    // for :core/:api/:api consumers.
    compileOnly(libs.vulkanmod)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    failOnNoDiscoveredTests = false
}
