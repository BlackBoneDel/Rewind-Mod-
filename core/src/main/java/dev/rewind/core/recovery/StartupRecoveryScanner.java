package dev.rewind.core.recovery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Scans the temp/workspace directories for orphan journals at client startup
 * (STR-05) and produces recovery plans. Actually moving the valid segments
 * into a RECOVERED .rwa-dir is performed by {@link RecoveryExecutor}.
 */
public final class StartupRecoveryScanner {

    /** One recoverable session found on disk. */
    public record RecoverableSession(Path journal, List<CrashRecoveryJournal.Record> records,
                                     List<Path> segmentFiles, int corruptedLines) {
    }

    private StartupRecoveryScanner() {
    }

    /** Find *.wal files under root (depth-limited) and analyze each. */
    public static List<RecoverableSession> scan(Path root) {
        List<RecoverableSession> out = new ArrayList<>();
        if (root == null || !Files.isDirectory(root)) {
            return out;
        }
        try (Stream<Path> stream = Files.walk(root, 3)) {
            stream.filter(p -> p.getFileName() != null
                            && p.getFileName().toString().endsWith(CrashRecoveryJournal.EXTENSION))
                    .forEach(wal -> {
                        CrashRecoveryJournal.RecoveryResult r = CrashRecoveryJournal.readRecoverable(wal);
                        List<Path> segments = new ArrayList<>();
                        for (CrashRecoveryJournal.Record rec : r.records()) {
                            if (CrashRecoveryJournal.SEGMENT.equals(rec.type())) {
                                Path p = extractPath(rec.data(), wal.getParent());
                                if (p != null && Files.exists(p)) {
                                    segments.add(p);
                                }
                            }
                        }
                        out.add(new RecoverableSession(wal, r.records(), segments, r.corruptedLines()));
                    });
        } catch (IOException | RuntimeException ignored) {
            // unreadable tree: startup continues without recovery (Safe Mode covers it)
        }
        return out;
    }

    private static Path extractPath(String json, Path baseDir) {
        int k = json.indexOf("\"path\":\"");
        if (k < 0) {
            return null;
        }
        int start = k + 8;
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '"') {
                break;
            }
            if (c == '\\' && i + 1 < json.length()) {
                i++;
                sb.append(json.charAt(i));
            } else {
                sb.append(c);
            }
        }
        String raw = sb.toString();
        if (raw.contains("..") || raw.contains("\0")) {
            return null;
        }
        Path p = Path.of(raw);
        return p.isAbsolute() ? p : baseDir.resolve(raw);
    }
}
