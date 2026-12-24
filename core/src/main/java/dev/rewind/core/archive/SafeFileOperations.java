package dev.rewind.core.archive;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

/**
 * Gallery-level file operations with Windows-reserved-name and traversal
 * protection (C43, TC-F2-M3-02).
 */
public final class SafeFileOperations {

    private static final List<String> WINDOWS_RESERVED = List.of(
            "con", "prn", "aux", "nul",
            "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
            "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9");

    private SafeFileOperations() {
    }

    /** Validate a user-provided file name (no extension). */
    public static boolean isValidName(String name) {
        if (name == null || name.isBlank() || name.length() > 255) {
            return false;
        }
        if (name.contains("\0")) {
            return false;
        }
        String[] forbidden = {"<", ">", ":", "\"", "/", "\\", "|", "?", "*"};
        for (String f : forbidden) {
            if (name.contains(f)) {
                return false;
            }
        }
        String base = name.toLowerCase(Locale.ROOT);
        int dot = base.indexOf('.');
        String stem = dot > 0 ? base.substring(0, dot) : base;
        if (WINDOWS_RESERVED.contains(stem)) {
            return false;
        }
        return !name.startsWith(" ") && !name.endsWith(" ") && !name.endsWith(".");
    }

    /** Rename a clip/project safely within the same directory. */
    public static Path rename(Path source, String newName) throws IOException {
        if (!isValidName(newName)) {
            throw new IOException("invalid name: " + newName);
        }
        if (source.getParent() == null) {
            throw new IOException("source has no parent");
        }
        String ext = extensionOf(source.getFileName().toString());
        String target = newName + ext;
        Path targetPath = source.getParent().resolve(target);
        if (Files.exists(targetPath)) {
            throw new IOException("target already exists: " + target);
        }
        return Files.move(source, targetPath, StandardCopyOption.ATOMIC_MOVE);
    }

    /** Move a file/dir into the OS trash via command plan (used with OsDesktopAdapter). */
    public static List<String> trashCommandPlan(Path path, dev.rewind.core.diagnostics.OsDesktopAdapter.OsKind os) {
        return dev.rewind.core.diagnostics.OsDesktopAdapter.trashCommand(os, path.toString());
    }

    /** Duplicate a clip directory (gallery "duplicate" button). */
    public static Path duplicateDir(Path source) throws IOException {
        Path parent = source.getParent();
        if (parent == null) {
            throw new IOException("no parent");
        }
        String name = source.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        Path target = parent.resolve(base + "_copy" + ext);
        int i = 1;
        while (Files.exists(target)) {
            target = parent.resolve(base + "_copy" + i + ext);
            i++;
        }
        copyTree(source, target);
        return target;
    }

    private static void copyTree(Path from, Path to) throws IOException {
        try (var walk = Files.walk(from)) {
            for (Path p : walk.toList()) {
                Path rel = from.relativize(p);
                Path t = to.resolve(rel.toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(t);
                } else if (Files.isRegularFile(p) && !Files.isSymbolicLink(p)) {
                    Files.createDirectories(t.getParent());
                    Files.copy(p, t, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    /** Extract the extension including the dot, respecting multi-dot suffixes. */
    public static String extensionOf(String name) {
        if (name.endsWith(".rwa-dir")) {
            return ".rwa-dir";
        }
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot) : "";
    }
}
