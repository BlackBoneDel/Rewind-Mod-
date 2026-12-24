package dev.rewind.core.recovery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Moves validated recovered segments into a `clip_..._RECOVERED.rwa-dir`
 * workspace (C29). Only files that still exist and pass basic sanity (size > 0)
 * are copied; the journal is archived alongside as evidence.
 */
public final class RecoveryExecutor {

    private RecoveryExecutor() {
    }

    /** Execute a recovery plan; returns the destination directory. */
    public static Path recover(StartupRecoveryScanner.RecoverableSession session,
                               Path outputRoot) throws IOException {
        if (session.records().isEmpty() || session.segmentFiles().isEmpty()) {
            return null;
        }
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        Path dest = outputRoot.resolve("clip_" + stamp + "_RECOVERED.rwa-dir");
        Files.createDirectories(dest.resolve("video"));
        List<String> copied = new ArrayList<>();
        for (Path seg : session.segmentFiles()) {
            try {
                if (Files.size(seg) <= 0) {
                    continue;
                }
                String name = seg.getFileName().toString();
                if (name.contains("..") || name.contains("/") || name.contains("\\")) {
                    continue;
                }
                Files.copy(seg, dest.resolve("video").resolve(name), StandardCopyOption.REPLACE_EXISTING);
                copied.add(name);
            } catch (IOException | RuntimeException ignored) {
                // single bad segment must not abort the rest
            }
        }
        if (copied.isEmpty()) {
            return null;
        }
        // manifest
        StringBuilder manifest = new StringBuilder("{\n  \"schemaVersion\": 1,\n  \"recovered\": true,\n");
        manifest.append("  \"segments\": [");
        for (int i = 0; i < copied.size(); i++) {
            if (i > 0) {
                manifest.append(", ");
            }
            manifest.append('"').append(copied.get(i)).append('"');
        }
        manifest.append("],\n  \"corruptedLines\": ").append(session.corruptedLines()).append("\n}\n");
        Files.writeString(dest.resolve("manifest.json"), manifest.toString());
        Files.copy(session.journal(), dest.resolve("recovery.wal"), StandardCopyOption.REPLACE_EXISTING);
        return dest;
    }
}
