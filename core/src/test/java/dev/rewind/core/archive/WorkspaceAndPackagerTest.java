package dev.rewind.core.archive;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;

/** TC-F1-M4-04: .rwa-dir -> .rwa ZIP64 -> validate -> reopen. */
public final class WorkspaceAndPackagerTest implements Case {
    @Override
    public void run() throws Exception {
        Path root = Files.createTempDirectory("rewa-ws");
        Path clip = root.resolve(RwaWorkspaceWriter.defaultClipName(
                java.time.LocalDateTime.of(2026, 12, 23, 18, 5, 12)));
        Mini.eq("clip_2026-12-23_18-05-12.rwa-dir", clip.getFileName().toString(), "clip name format");

        RwaWorkspaceWriter ws = new RwaWorkspaceWriter(clip);
        ws.create();
        byte[] magic = Files.readAllBytes(clip.resolve("rwa.magic"));
        Mini.eq(RwaWorkspaceWriter.MAGIC.length + 4, magic.length, "magic file 12 bytes");
        Mini.eq((byte) 'R', magic[0], "magic R");
        Mini.eq((byte) 'W', magic[1], "magic W");
        Mini.eq((byte) 'A', magic[2], "magic A");
        Mini.eq((byte) 0, magic[4], "magic NUL");
        Mini.eq((byte) 1, magic[11], "schemaVersion 1");

        // fake media
        Files.writeString(clip.resolve("video/main.mkv"), "fake-mkv-" + "x".repeat(1000));
        Files.writeString(clip.resolve("audio/game.flac"), "fake-flac");
        Files.writeString(clip.resolve("cache/thumbnail.png"), "fake-png");

        // manifest privacy: no worldSeedHash in multiplayer (C24)
        RwaWorkspaceWriter.ManifestData data = new RwaWorkspaceWriter.ManifestData(
                "2026-12-23T18:05:12Z", 90.0, 1920, 1080, 60.0, "SCREEN_ONLY", "libopenh264",
                "seedhash123", "Hypixel", java.util.List.of("game.flac", "mic.flac"));
        ws.writeManifest(data, true);
        String mp = Files.readString(clip.resolve("manifest.json"));
        Mini.notContains(mp, "worldSeedHash", "C24: no world seed hash in multiplayer manifest");
        Mini.contains(mp, "Hypixel", "server label present in MP");
        ws.writeManifest(data, false);
        String sp = Files.readString(clip.resolve("manifest.json"));
        Mini.contains(sp, "worldSeedHash", "seed allowed in singleplayer");
        ws.writeManifest(data, false);
        Mini.isTrue(RwaWorkspaceWriter.isWellFormed(clip), "workspace well-formed");

        // pack to .rwa
        Path rwa = root.resolve("clip.rwa");
        var packed = RwaPackagerZip64.pack(clip, rwa);
        Mini.eq(6, packed.size(), "6 members: magic, manifest, mkv, flac, png, manifest.sha256");
        Mini.isTrue(packed.contains("manifest.sha256"), "sha256 manifest included");
        Mini.gt(Files.size(rwa), 0, "archive non-empty");

        // validate: accepted
        long freeDisk = Files.getFileStore(root).getTotalSpace();
        RwaArchiveValidator.Report report = RwaArchiveValidator.validate(rwa, freeDisk);
        Mini.isTrue(report.accepted(), "valid archive accepted: " + report.problems());
        Mini.isTrue(report.members().contains("rwa.magic"), "member list");
        Mini.isTrue(report.members().contains("manifest.json"), "manifest member");

        // reopen on a fresh dir
        Path reopened = root.resolve("reopened.rwa-dir");
        unpack(rwa, reopened);
        Mini.isTrue(RwaWorkspaceWriter.isWellFormed(reopened), "round trip reopened");
        Mini.eq(Files.readString(clip.resolve("audio/game.flac")),
                Files.readString(reopened.resolve("audio/game.flac")), "audio bytes identical");
        Mini.eq(Files.readString(clip.resolve("video/main.mkv")),
                Files.readString(reopened.resolve("video/main.mkv")), "video bytes identical");
        // sha256 sidecar validates content
        String shaList = Files.readString(reopened.resolve("manifest.sha256"));
        Mini.contains(shaList, "video/main.mkv", "sha list mentions video");
        for (String line : shaList.split("\n")) {
            if (line.isBlank()) {
                continue;
            }
            String[] parts = line.trim().split("\\s+", 2);
            byte[] bytes = Files.readAllBytes(reopened.resolve(parts[1]));
            Mini.eq(parts[0], dev.rewind.core.ffmpeg.Ed25519ManifestVerifier.sha256Hex(bytes),
                    "sha256 matches for " + parts[1]);
        }
    }

    /** minimal unpack honoring the validator rules (used by the test only). */
    private static void unpack(Path rwa, Path target) throws Exception {
        try (var in = Files.newInputStream(rwa);
             var zip = new java.util.zip.ZipInputStream(in, java.nio.charset.StandardCharsets.UTF_8)) {
            java.util.zip.ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                Path out = target.resolve(e.getName());
                Files.createDirectories(out.getParent());
                Files.write(out, zip.readAllBytes());
            }
        }
    }
}
