package dev.rewind.core.recovery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

/**
 * Safe Mode boot guard (C50, TC-F0-M3-03): a {@code temp/startup.lock} file is
 * written on client start and removed after CLIENT_STARTED + 5 s. Two
 * consecutive failed boots (orphan lock found) activate Safe Mode: Shadow
 * Rewind, SCREEN_PLUS_SCENE, OpenAL loopback and Vulkan are disabled until
 * the user chooses to retry.
 */
public final class SafeModeGuard {

    public static final int DEFAULT_THRESHOLD = 2;
    private static final Duration LOCK_MAX_AGE = Duration.ofMinutes(10);

    private final Path tempDir;
    private final int threshold;
    private Path lockFile;

    public SafeModeGuard(Path tempDir, int threshold) {
        this.tempDir = tempDir;
        this.threshold = Math.max(1, threshold);
    }

    public SafeModeGuard(Path tempDir) {
        this(tempDir, DEFAULT_THRESHOLD);
    }

    /** Call once at client init. Returns true when Safe Mode must activate. */
    public synchronized boolean onStartup() {
        ensureDir();
        lockFile = tempDir.resolve("startup.lock");
        boolean orphan;
        try {
            orphan = Files.exists(lockFile) || TempSweeper.hasOrphanLocks(tempDir, LOCK_MAX_AGE, threshold);
        } catch (RuntimeException e) {
            orphan = false;
        }
        // write a fresh lock (or count this boot as failing if one already exists)
        try {
            Files.writeString(lockFile, Instant.now().toString());
        } catch (IOException | RuntimeException ignored) {
            // read-only temp: cannot lock; Safe Mode decision still made above
        }
        return orphan;
    }

    /** Call after CLIENT_STARTED + 5 stable seconds: clears the failure counter. */
    public synchronized void onClientStable() {
        if (lockFile != null) {
            try {
                Files.deleteIfExists(lockFile);
            } catch (IOException | RuntimeException ignored) {
                // sweeper will clean it later
            }
        }
    }

    /** Feature flags active in Safe Mode. */
    public static boolean shadowRewindAllowed(boolean safeModeActive) {
        return !safeModeActive;
    }

    public static boolean sceneCaptureAllowed(boolean safeModeActive) {
        return !safeModeActive;
    }

    public static boolean openalLoopbackAllowed(boolean safeModeActive) {
        return !safeModeActive;
    }

    public static boolean vulkanBridgeAllowed(boolean safeModeActive) {
        return !safeModeActive;
    }

    private void ensureDir() {
        try {
            Files.createDirectories(tempDir);
        } catch (IOException | RuntimeException ignored) {
            // fall through; lock write will fail and boot continues
        }
    }
}
