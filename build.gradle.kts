/*
 * Root build for RewindAnything.
 * Reproducible builds (C49 / INV-10) are enforced for every archive task.
 */
import org.gradle.api.tasks.bundling.AbstractArchiveTask

plugins {
    base
}

allprojects {
    group = "dev.rewind"
    version = (property("modVersion") as String)
}

subprojects {
    tasks.withType<AbstractArchiveTask>().configureEach {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }
}
