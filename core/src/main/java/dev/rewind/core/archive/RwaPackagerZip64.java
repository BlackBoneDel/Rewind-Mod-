package dev.rewind.core.archive;

import dev.rewind.core.ffmpeg.Ed25519ManifestVerifier;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Packs a `.rwa-dir` into a single portable `.rwa` file (C21, TC-F1-M4-04):
 * ZIP64-safe, all entries STORED (already-compressed media stays cheap to
 * stream), every entry annotated with its SHA-256 in manifest.sha256.
 * Pack and unpack never follow symlinks outside the source directory.
 */
public final class RwaPackagerZip64 {

    private RwaPackagerZip64() {
    }

    /** Pack a workspace dir into target .rwa; returns the file list packed. */
    public static List<String> pack(Path rwaDir, Path targetRwa) throws IOException {
        if (!RwaWorkspaceWriter.isWellFormed(rwaDir)) {
            throw new IOException("not a valid .rwa-dir: " + rwaDir);
        }
        List<Path> files = new ArrayList<>();
        try (var walk = Files.walk(rwaDir)) {
            walk.filter(Files::isRegularFile).filter(p -> !isSymlink(p)).sorted(Comparator.naturalOrder())
                    .forEach(files::add);
        }
        Files.createDirectories(targetRwa.toAbsolutePath().getParent());
        List<String> packed = new ArrayList<>();
        try (OutputStream fos = Files.newOutputStream(targetRwa);
             ZipOutputStream zip = new ZipOutputStream(fos, StandardCharsets.UTF_8)) {
            zip.setMethod(ZipOutputStream.STORED);
            zip.setLevel(0); // STORED: media is already compressed
            StringBuilder shaList = new StringBuilder();
            for (Path p : files) {
                String rel = rwaDir.relativize(p).toString().replace('\\', '/');
                byte[] data = Files.readAllBytes(p);
                CRC32 crc = new CRC32();
                crc.update(data);
                ZipEntry e = new ZipEntry(rel);
                e.setMethod(ZipEntry.STORED);
                e.setSize(data.length);
                e.setCompressedSize(data.length);
                e.setCrc(crc.getValue());
                zip.putNextEntry(e);
                zip.write(data);
                zip.closeEntry();
                packed.add(rel);
                shaList.append(Ed25519ManifestVerifier.sha256Hex(data)).append("  ").append(rel).append('\n');
            }
            byte[] shaBytes = shaList.toString().getBytes(StandardCharsets.UTF_8);
            CRC32 crc2 = new CRC32();
            crc2.update(shaBytes);
            ZipEntry sha = new ZipEntry("manifest.sha256");
            sha.setMethod(ZipEntry.STORED);
            sha.setSize(shaBytes.length);
            sha.setCompressedSize(shaBytes.length);
            sha.setCrc(crc2.getValue());
            zip.putNextEntry(sha);
            zip.write(shaBytes);
            zip.closeEntry();
            packed.add("manifest.sha256");
        }
        return packed;
    }

    private static boolean isSymlink(Path p) {
        try {
            return Files.isSymbolicLink(p);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
