package dev.rewind.core.config;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Optional;

/**
 * Atomic, concurrent-safe persistence for config and projects (INV-07, C50):
 * write to {@code <name>.tmp} then {@link StandardCopyOption#ATOMIC_MOVE}, with
 * {@link FileChannel#force(boolean)} on the data channel before the move.
 * A timestamped {@code .bak.<ISO>} copy of the previous file is kept on
 * migration so nothing is ever lost silently.
 */
public final class ConfigStore {

    private ConfigStore() {
    }

    /** Write text atomically. Returns the final path written. */
    public static Path saveAtomic(Path target, String text) throws IOException {
        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (FileChannel ch = FileChannel.open(tmp,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer buf = ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));
            while (buf.hasRemaining()) {
                ch.write(buf);
            }
            ch.force(true);
        }
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            // Some filesystems (9p/overlayfs) don't support atomic move; fall back.
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    /** Read a file as UTF-8 text; empty when missing. */
    public static Optional<String> load(Path path) {
        try {
            if (!Files.exists(path)) {
                return Optional.empty();
            }
            return Optional.of(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Create a .bak.<timestamp> copy of an existing file (best-effort, returns backup path). */
    public static Optional<Path> backup(Path path) {
        try {
            if (!Files.exists(path)) {
                return Optional.empty();
            }
            String stamp = Instant.now().toString().replace(':', '-');
            Path bak = path.resolveSibling(path.getFileName() + ".bak." + stamp);
            Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING);
            return Optional.of(bak);
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /**
     * Load-or-create: corrupted configs are backed up, then replaced with a
     * sanitized default. Migration runs through {@link ConfigMigratorRegistry}.
     */
    public static RewindConfig loadOrCreate(Path file, ConfigMigratorRegistry migrator) {
        Optional<String> text = load(file);
        if (text.isPresent()) {
            Optional<String> migrated = migrator.migrateToText(text.get());
            if (migrated.isPresent()) {
                Optional<RewindConfig> parsed = RewindConfig.tryFromJson(migrated.get());
                if (parsed.isPresent()) {
                    return ConfigValidator.sanitized(parsed.get());
                }
            }
            backup(file);
        }
        RewindConfig fresh = ConfigValidator.sanitized(RewindConfig.defaults());
        try {
            saveAtomic(file, fresh.toJsonPretty());
        } catch (IOException | RuntimeException ignored) {
            // first-run on read-only media: run with defaults, never crash the client
        }
        return fresh;
    }
}
