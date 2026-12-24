/*
 * :core — pure Java 21. Zero Minecraft / LWJGL imports (enforced by ArchAntiCheatTest).
 */
import info.solidsoft.pitest.gradle.PitestPluginExtension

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

// The dependency-free harness (dev.rewind.test.Case/Mini/TestMain) lives in
// tools/localtest/src and is shared verbatim by Gradle and the offline ECJ runner.
sourceSets.test {
    java.srcDir("../tools/localtest/src")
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
    failOnNoDiscoveredTests = false
}

// Runs the full 51-class / 6k-assertion harness inside the Gradle build.
val harnessTest by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Runs dev.rewind.test.TestMain (dependency-free harness)."
    dependsOn(tasks.named("testClasses"))
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "dev.rewind.test.TestMain"
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
}

tasks.named("check") {
    dependsOn(harnessTest)
}

// PITest mutation testing (STRONGER). Thresholds live in docs/qa_metrics.md:
// security >= 90%, archive/config/ring/recovery >= 85%, timeline/ffmpeg/audio >= 80%.
configure<PitestPluginExtension> {
    targetClasses = listOf("dev.rewind.core.*")
    targetTests = listOf("dev.rewind.core.**.*Test")
    mutators = setOf("STRONGER")
    verbose = false
}
