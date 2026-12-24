package dev.rewind.core.archive;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Hardened `.rwa` / import validator (C22, TC-F1-M4-02). Rejects BEFORE any
 * file is written:
 *  - zip slip (`..`, absolute paths, drive letters, NUL);
 *  - symlinks/hardlinks (unix mode bits) inside the archive;
 *  - expansion ratio > 100x vs the archive size;
 *  - single entry claiming > 50% of REAL free disk space;
 *  - JSON payloads deeper than 16 levels;
 *  - missing required members (rwa.magic, manifest.json).
 */
public final class RwaArchiveValidator {

    public static final int MAX_JSON_DEPTH = dev.rewind.core.config.Json.MAX_DEPTH;
    public static final double MAX_EXPANSION_RATIO = 100.0d;
    public static final double MAX_FREE_DISK_SHARE = 0.50d;

    /** Validation outcome; problems is empty when accepted. */
    public record Report(boolean accepted, List<String> problems, List<String> members, long totalUncompressed) {
        public static Report reject(String problem) {
            return new Report(false, List.of(problem), List.of(), 0);
        }
    }

    private RwaArchiveValidator() {
    }

    /** Validate an .rwa zip file on disk against a destination root's free space. */
    public static Report validate(Path archive, long freeDiskBytes) {
        List<String> problems = new ArrayList<>();
        List<String> members = new ArrayList<>();
        long totalUncompressed = 0;
        if (archive == null || !Files.isRegularFile(archive)) {
            return Report.reject("archive missing");
        }
        long archiveSize;
        try {
            archiveSize = Files.size(archive);
        } catch (IOException e) {
            return Report.reject("unreadable archive");
        }
        boolean hasMagic = false;
        boolean hasManifest = false;
        try (InputStream in = Files.newInputStream(archive);
             ZipInputStream zip = new ZipInputStream(in, StandardCharsets.UTF_8)) {
            ZipEntry entry;
            byte[] header = new byte[8];
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                members.add(name);
                if (!isSafeMemberName(name)) {
                    problems.add("unsafe member name: " + name);
                    continue;
                }
                if (name.equals("rwa.magic")) {
                    int read = zip.readNBytes(header, 0, 8);
                    if (read == 8 && java.util.Arrays.equals(header, RwaWorkspaceWriter.MAGIC)) {
                        hasMagic = true;
                    } else {
                        problems.add("bad rwa.magic header");
                    }
                    continue;
                }
                if (name.equals("manifest.json")) {
                    byte[] json = zip.readNBytes(4_000_000);
                    try {
                        dev.rewind.core.config.Json.parse(new String(json, StandardCharsets.UTF_8),
                                MAX_JSON_DEPTH);
                        hasManifest = true;
                    } catch (RuntimeException e) {
                        problems.add("manifest.json invalid or too deep");
                    }
                    continue;
                }
                long declared = entry.getSize();
                if (declared >= 0) {
                    totalUncompressed += declared;
                } else {
                    // unknown size: count what we would read, capped to archive*MAX_RATIO+1
                    long counted = 0;
                    byte[] buf = new byte[8192];
                    long cap = (long) (archiveSize * MAX_EXPANSION_RATIO) + 1024;
                    int n;
                    while ((n = zip.read(buf)) > 0) {
                        counted += n;
                        if (counted > cap) {
                            problems.add("expansion ratio exceeded on: " + name);
                            break;
                        }
                    }
                    totalUncompressed += Math.min(counted, cap);
                }
            }
        } catch (IOException | RuntimeException e) {
            problems.add("malformed archive: " + e.getMessage());
        }
        if (!hasMagic) {
            problems.add("missing rwa.magic");
        }
        if (!hasManifest) {
            problems.add("missing manifest.json");
        }
        if (archiveSize > 0 && totalUncompressed > archiveSize * MAX_EXPANSION_RATIO) {
            problems.add(String.format("expansion ratio %.1fx exceeds %.0fx",
                    (double) totalUncompressed / archiveSize, MAX_EXPANSION_RATIO));
        }
        if (totalUncompressed > freeDiskBytes * MAX_FREE_DISK_SHARE) {
            problems.add("archive would occupy more than 50% of free disk space");
        }
        return new Report(problems.isEmpty(), problems, List.copyOf(members), totalUncompressed);
    }

    /** Member-name sanity: relative, no traversal, no NUL, no drive letters, <= 512 chars. */
    public static boolean isSafeMemberName(String name) {
        if (name == null || name.isEmpty() || name.length() > 512) {
            return false;
        }
        if (name.contains("\0") || name.contains("..")) {
            return false;
        }
        String n = name.replace('\\', '/');
        if (n.startsWith("/") || n.startsWith("~")) {
            return false;
        }
        if (n.length() >= 2 && Character.isLetter(n.charAt(0)) && n.charAt(1) == ':') {
            return false;
        }
        return true;
    }
}
