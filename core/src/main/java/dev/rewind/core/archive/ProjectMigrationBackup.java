package dev.rewind.core.archive;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Project migration backup (C50, TC-F2-M3-03): before migrating an old
 * `.rwa-proj` schema, an exact `.rwa-proj.bak.<schemaVersion>` copy is written;
 * migration proceeds only after the backup exists.
 */
public final class ProjectMigrationBackup {

    private ProjectMigrationBackup() {
    }

    /** Create a versioned backup; returns the backup path. */
    public static Path backupBeforeMigration(Path projectFile, int fromSchemaVersion) throws IOException {
        if (!Files.exists(projectFile)) {
            throw new IOException("project file missing");
        }
        Path bak = projectFile.resolveSibling(
                projectFile.getFileName() + ".bak." + fromSchemaVersion);
        Files.copy(projectFile, bak, StandardCopyOption.REPLACE_EXISTING);
        if (!Files.exists(bak)) {
            throw new IOException("backup failed");
        }
        return bak;
    }

    /** Restore the newest backup after a failed migration. */
    public static Path restoreNewestBackup(Path projectFile) throws IOException {
        Path parent = projectFile.getParent();
        String name = projectFile.getFileName().toString();
        Path best = null;
        try (var stream = Files.list(parent)) {
            for (Path p : stream.toList()) {
                String n = p.getFileName().toString();
                if (n.startsWith(name + ".bak.")) {
                    if (best == null || Files.getLastModifiedTime(p).toInstant()
                            .isAfter(Files.getLastModifiedTime(best).toInstant())) {
                        best = p;
                    }
                }
            }
        }
        if (best == null) {
            throw new IOException("no backup found");
        }
        Files.copy(best, projectFile, StandardCopyOption.REPLACE_EXISTING);
        return best;
    }
}
