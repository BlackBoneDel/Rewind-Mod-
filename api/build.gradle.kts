/*
 * :api — public embedding API. Pure Java 21, zero dependencies.
 */
plugins {
    `java-library`
}

java {
    withSourcesJar()
    withJavadocJar()
}

sourceSets.test {
    java.srcDir("../tools/localtest/src")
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

val harnessTest by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Runs dev.rewind.test.TestMain for :api tests."
    dependsOn(tasks.named("testClasses"))
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "dev.rewind.test.TestMain"
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
}

tasks.named("check") {
    dependsOn(harnessTest)
}

dependencies {
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
