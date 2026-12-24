package dev.rewind.core.recovery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Cleans orphan temp files and stale ffmpeg pid markers (M2.2, TC-F2-M2-03):
 *  - never touches `*.lock` files younger than maxAge (active sessions);
 *  - never follows links out of the temp root;
 *  - rejects traversal names (`..`) and NUL bytes.
 */
public final class TempSweeper {

    private TempSweeper() {
    }

    /** Sweep result summary. */
    public record Result(int deleted, int keptLocks, int skippedSuspicious) {
    }

    public static Result sweep(Path tempRoot, Duration maxLockAge) {
        int deleted = 0;
        int keptLocks = 0;
        int skipped = 0;
        if (tempRoot == null || !Files.isDirectory(tempRoot)) {
            return new Result(0, 0, 0);
        }
        try (Stream<Path> stream = Files.list(tempRoot)) {
            for (Path p : stream.toList()) {
                String name = p.getFileName() == null ? "" : p.getFileName().toString();
                if (name.contains("..") || name.contains("\0") || name.contains("/")) {
                    skipped++;
                    continue;
                }
                try {
                    if (name.endsWith(".lock")) {
                        Instant modified = Files.getLastModifiedTime(p).toInstant();
                        if (Instant.now().minus(maxLockAge).isAfter(modified)) {
                            Files.deleteIfExists(p);
                            deleted++;
                        } else {
                            keptLocks++;
                        }
                        continue;
                    }
                    if (name.endsWith(".pid") || name.endsWith(".tmp") || name.endsWith(".part")) {
                        Files.deleteIfExists(p);
                        deleted++;
                        continue;
                    }
                    if (name.startsWith("ffmpeg-") && name.endsWith(".pid")) {
                        Files.deleteIfExists(p);
                        deleted++;
                    }
                } catch (IOException | RuntimeException e) {
                    skipped++;
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // temp dir unreadable: skip silently, Safe Mode covers catastrophic cases
        }
        return new Result(deleted, keptLocks, skipped);
    }

    /** SafeMode guard helper: orphan lock detection (>= threshold => Safe Mode). */
    public static boolean hasOrphanLocks(Path tempRoot, Duration maxLockAge, int threshold) {
        int orphans = 0;
        if (tempRoot == null || !Files.isDirectory(tempRoot)) {
            return false;
        }
        try (Stream<Path> stream = Files.list(tempRoot)) {
            for (Path p : stream.toList()) {
                String name = p.getFileName() == null ? "" : p.getFileName().toString();
                if (name.endsWith(".lock")) {
                    try {
                        Instant modified = Files.getLastModifiedTime(p).toInstant();
                        if (Instant.now().minus(maxLockAge).isAfter(modified)) {
                            orphans++;
                        }
                    } catch (IOException | RuntimeException ignored) {
                        // unreadable entry doesn't count
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
            return false;
        }
        return orphans >= threshold;
    }
}
