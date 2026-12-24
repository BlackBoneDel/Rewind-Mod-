/*
 * :core — pure Java 21. Zero Minecraft / LWJGL imports (enforced by ArchAntiCheatTest).
 */
plugins {
    `java-library`
    alias(libs.plugins.pitest)
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
    withSourcesJar()
}

dependencies {
    // INV-04: Zstd only for indexes/metadata/peaks/snapshots (V4-02: >= 1.6.0-2)
    implementation(libs.zstd.jni)

    // Test-time only: ArchUnit guards (INV-01), jqwik fuzzing
    testImplementation(libs.archunit)
    testImplementation(libs.jqwik)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

// PITest mutation testing (STRONGER). Thresholds live in docs/qa_metrics.md:
// security >= 90%, archive/config/ring/recovery >= 85%, timeline/ffmpeg/audio >= 80%.
configure<info.solidsoft.pitest.gradle.PitestPluginExtension> {
    targetClasses = listOf("dev.rewind.core.*")
    targetTests = listOf("dev.rewind.core.**.*Test")
    mutators = setOf("STRONGER")
    verbose = false
}
