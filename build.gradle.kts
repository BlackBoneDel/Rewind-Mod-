/*
 * Root build for RewindAnything.
 * Reproducible builds (C49 / INV-10) are enforced for every archive task.
 */
plugins {
    base
}

subprojects {
    tasks.withType<AbstractArchiveTask>().configureEach {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }
}
