package dev.rewind.core.archive;

import dev.rewind.core.config.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Creates and updates the live `.rwa-dir` workspace (C21, M1.4):
 * <pre>
 * clip_2026-12-23_18-05-12.rwa-dir/
 * ├── rwa.magic              "RWA1\0\r\n\x1a" + uint32 schemaVersion
 * ├── manifest.json          metadata (no worldSeedHash in MP — C24)
 * ├── video/main.mkv
 * ├── audio/game.flac | .opus | .pcm
 * ├── audio/mic.flac
 * ├── cache/thumbnail.png, proxy_540p.mkv, peaks_game.zst, events.zst
 * └── scene/                 only SCREEN_PLUS_SCENE
 * </pre>
 * Metadata updates are O(1) rewrites of small files, never of video bytes.
 */
public final class RwaWorkspaceWriter {

    public static final byte[] MAGIC = new byte[]{'R', 'W', 'A', '1', 0, '\r', '\n', 0x1a};
    public static final int SCHEMA_VERSION = 1;

    private final Path dir;

    public RwaWorkspaceWriter(Path dir) {
        this.dir = dir;
    }

    public Path dir() {
        return dir;
    }

    /** Create the directory skeleton; idempotent. */
    public Path create() throws IOException {
        Files.createDirectories(dir);
        Files.createDirectories(dir.resolve("video"));
        Files.createDirectories(dir.resolve("audio"));
        Files.createDirectories(dir.resolve("cache"));
        Path magic = dir.resolve("rwa.magic");
        if (!Files.exists(magic)) {
            byte[] buf = new byte[MAGIC.length + 4];
            System.arraycopy(MAGIC, 0, buf, 0, MAGIC.length);
            buf[MAGIC.length] = 0;
            buf[MAGIC.length + 1] = 0;
            buf[MAGIC.length + 2] = 0;
            buf[MAGIC.length + 3] = (byte) SCHEMA_VERSION;
            Files.write(magic, buf);
        }
        return dir;
    }

    /** Default clip name: clip_yyyy-MM-dd_HH-mm-ss.rwa-dir */
    public static String defaultClipName(LocalDateTime now) {
        return "clip_" + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".rwa-dir";
    }

    /** Write manifest.json atomically. Pass multiplayer=true to omit world seed data (C24). */
    public Path writeManifest(ManifestData data, boolean multiplayer) throws IOException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("schemaVersion", (long) SCHEMA_VERSION);
        m.put("createdAt", data.createdAtIso());
        m.put("durationSeconds", data.durationSeconds());
        m.put("width", (long) data.width());
        m.put("height", (long) data.height());
        m.put("fps", data.fps());
        m.put("mode", data.mode());
        m.put("videoCodec", data.videoCodec());
        // C24 / INV-07: seed only in singleplayer with explicit opt-in
        if (!multiplayer && data.worldSeedHash() != null && !data.worldSeedHash().isBlank()) {
            m.put("worldSeedHash", data.worldSeedHash());
        }
        // privacy: anonymized server label when configured
        m.put("serverOrWorldLabel", data.serverOrWorldLabel());
        m.put("audioTracks", data.audioTracks());
        Path target = dir.resolve("manifest.json");
        Path tmp = dir.resolve("manifest.json.tmp");
        Files.writeString(tmp, Json.writePretty(m), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return target;
    }

    /** Immutable manifest data holder. */
    public record ManifestData(String createdAtIso, double durationSeconds, int width, int height,
                               double fps, String mode, String videoCodec, String worldSeedHash,
                               String serverOrWorldLabel, java.util.List<String> audioTracks) {
    }

    /** Ensure a workspace directory is structurally valid (used before opening in the editor). */
    public static boolean isWellFormed(Path dir) {
        return Files.isDirectory(dir) && Files.exists(dir.resolve("rwa.magic"))
                && Files.exists(dir.resolve("manifest.json"))
                && Files.isDirectory(dir.resolve("video"));
    }
}
