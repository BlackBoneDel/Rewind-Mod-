/*
 * :core — pure Java 21. Zero Minecraft / LWJGL imports (enforced by ArchAntiCheatTest).
 */
plugins {
    `java-library`
}

// NOTE (M5.1): PITest mutation auditing is a release-gate run separately with
// a Gradle-9-compatible plugin version once verified; it is intentionally NOT
// wired into the standard build (info.solidsoft.pitest 1.15.0 cannot apply on
// Gradle 9.9.4 — reporting.baseDir was removed). See docs/qa_metrics.md.

java {
    withSourcesJar()
}

// The dependency-free harness (dev.rewind.test.Case/Mini/TestMain) lives in
// tools/localtest/src and is shared verbatim by Gradle and the offline ECJ
// runner. Fabric-client main sources compile into the TEST source set against
// loader-API stubs (tools/localtest/src-fabric-stubs) so the planner/gate
// tests can run on every platform without Loom — mirrors run_tests.sh.
sourceSets.test {
    java.srcDir("../tools/localtest/src")
    java.srcDir("../fabric-client/src/main/java")
    java.srcDir("../vulkan-bridge/src/main/java")
    java.srcDir("../tools/localtest/src-fabric-stubs")
}

dependencies {
    // INV-04: Zstd only for indexes/metadata/peaks/snapshots (V4-02: >= 1.6.0-2)
    implementation(libs.zstd.jni)

    // :core tests also cover :api (ApiIsolationTest) and :fabric-client planners.
    testImplementation(project(":api"))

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

tasks.withType<Javadoc>().configureEach {
    // internal pipeline docs are incomplete; javadoc must not fail builds
    (options as CoreJavadocOptions).addStringOption("Xdoclint:none", "-quiet")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    failOnNoDiscoveredTests = false
}

// Runs the full 51-class / ~6k-assertion harness inside the Gradle build.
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
