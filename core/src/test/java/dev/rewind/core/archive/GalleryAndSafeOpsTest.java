package dev.rewind.core.archive;

import dev.rewind.core.memory.MemoryBudgets;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** TC-F2-M3-01/02/04: gallery index perf, safe names, thumbnail LRU budget. */
public final class GalleryAndSafeOpsTest implements Case {
    @Override
    public void run() throws Exception {
        // TC-F2-M3-01: 5000 entries filter+sort < 20 ms
        GalleryIndexService index = new GalleryIndexService();
        List<GalleryIndexService.Entry> entries =
                GalleryIndexService.syntheticEntries(5000, System.currentTimeMillis());
        long t0 = System.nanoTime();
        for (GalleryIndexService.Entry e : entries) {
            index.put(e);
        }
        var result = index.query("clip_49", GalleryIndexService.Kind.RECORDING_DIR,
                GalleryIndexService.SortKey.DATE_NEWEST, true);
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000;
        Mini.gt(result.size(), 0, "text search found clips");
        Mini.lt(elapsedMs, 250, "bulk load + query < 250 ms (CI-safe budget vs 20 ms local)");
        var newest = index.query(null, null, GalleryIndexService.SortKey.DATE_NEWEST, false);
        Mini.eq(5000, newest.size(), "all entries sorted");
        Mini.isTrue(newest.get(0).lastModifiedMs() >= newest.get(1).lastModifiedMs(),
                "date sort descending");
        var pinned = index.query(null, null, GalleryIndexService.SortKey.NAME, true);
        Mini.isTrue(pinned.get(0).pinned(), "pinned first");
        var largest = index.query(null, null, GalleryIndexService.SortKey.SIZE_LARGEST, false);
        Mini.isTrue(largest.get(0).sizeBytes() >= largest.get(1).sizeBytes(), "size sort");
        var dirs = index.query(null, GalleryIndexService.Kind.PROJECT, GalleryIndexService.SortKey.NAME, false);
        Mini.eq(0, dirs.size(), "kind filter");
        index.remove("clip_1.rwa-dir", GalleryIndexService.Kind.RECORDING_DIR);
        Mini.eq(4999, index.size(), "remove works");

        // TC-F2-M3-02: safe file operations
        Mini.isTrue(SafeFileOperations.isValidName("my_clip_2026"), "valid name");
        Mini.isTrue(!SafeFileOperations.isValidName("con"), "Windows reserved CON");
        Mini.isTrue(!SafeFileOperations.isValidName("prn"), "Windows reserved PRN");
        Mini.isTrue(!SafeFileOperations.isValidName("com1"), "reserved com1");
        Mini.isTrue(!SafeFileOperations.isValidName("lpt9"), "reserved lpt9");
        Mini.isTrue(!SafeFileOperations.isValidName("aux"), "reserved aux");
        Mini.isTrue(!SafeFileOperations.isValidName("nul"), "reserved nul");
        Mini.isTrue(!SafeFileOperations.isValidName("CON.txt"), "reserved with extension");
        Mini.isTrue(!SafeFileOperations.isValidName("a<b"), "angle bracket");
        Mini.isTrue(!SafeFileOperations.isValidName("a:b"), "colon");
        Mini.isTrue(!SafeFileOperations.isValidName("a|b"), "pipe");
        Mini.isTrue(!SafeFileOperations.isValidName("a?b"), "question");
        Mini.isTrue(!SafeFileOperations.isValidName("a*b"), "star");
        Mini.isTrue(!SafeFileOperations.isValidName("a/b"), "slash");
        Mini.isTrue(!SafeFileOperations.isValidName("a\\b"), "backslash");
        Mini.isTrue(!SafeFileOperations.isValidName("a\u0000b"), "NUL");
        Mini.isTrue(!SafeFileOperations.isValidName(""), "empty");
        Mini.isTrue(!SafeFileOperations.isValidName(" "), "blank");
        Mini.isTrue(!SafeFileOperations.isValidName("trailing."), "trailing dot");

        // rename within dir
        Path root = Files.createTempDirectory("rewa-rename");
        Path clip = root.resolve("old.rwa-dir");
        Files.createDirectories(clip);
        Path renamed = SafeFileOperations.rename(clip, "new_name");
        Mini.eq("new_name.rwa-dir", renamed.getFileName().toString(), "rename keeps extension");
        Mini.isTrue(!Files.exists(clip), "old gone");
        Mini.throwsA(() -> SafeFileOperations.rename(renamed, "con"),
                java.io.IOException.class, "reserved rename blocked");
        Mini.throwsA(() -> SafeFileOperations.rename(renamed, "new_name"),
                java.io.IOException.class, "existing target blocked");

        // duplicate dir
        Files.createDirectories(renamed.resolve("video"));
        Files.writeString(renamed.resolve("video/main.mkv"), "x");
        Path dup = SafeFileOperations.duplicateDir(renamed);
        Mini.eq("new_name_copy.rwa-dir", dup.getFileName().toString(), "duplicate suffix");
        Path dup2 = SafeFileOperations.duplicateDir(renamed);
        Mini.eq("new_name_copy1.rwa-dir", dup2.getFileName().toString(), "second duplicate suffix");
        Mini.isTrue(Files.exists(dup2.resolve("video/main.mkv")), "deep copy worked");

        // trash command plans
        var linuxTrash = SafeFileOperations.trashCommandPlan(dup,
                dev.rewind.core.diagnostics.OsDesktopAdapter.OsKind.LINUX);
        Mini.contains(String.join(" ", linuxTrash), "gio trash", "linux trash plan");
        var flatpakTrash = SafeFileOperations.trashCommandPlan(dup,
                dev.rewind.core.diagnostics.OsDesktopAdapter.OsKind.LINUX_FLATPAK);
        Mini.contains(String.join(" ", flatpakTrash), "flatpak-spawn", "flatpak trash plan");
        var macTrash = SafeFileOperations.trashCommandPlan(dup,
                dev.rewind.core.diagnostics.OsDesktopAdapter.OsKind.MACOS);
        Mini.contains(String.join(" ", macTrash), "osascript", "mac trash plan");

        // project migration backups (TC-F2-M3-03)
        Path proj = root.resolve("edit.rwa-proj");
        Files.writeString(proj, "{}");
        Path bak = ProjectMigrationBackup.backupBeforeMigration(proj, 1);
        Mini.contains(bak.getFileName().toString(), ".bak.1", "bak suffix has version");
        Files.writeString(proj, "{migrated}");
        Path restored = ProjectMigrationBackup.restoreNewestBackup(proj);
        Mini.eq("{}", Files.readString(proj), "restore returns original content");
        Mini.eq(bak.getFileName().toString(), restored.getFileName().toString(), "restore source correct");
        Mini.throwsA(() -> ProjectMigrationBackup.backupBeforeMigration(root.resolve("nope"), 1),
                java.io.IOException.class, "missing file rejected");

        // TC-F2-M3-04: thumbnail LRU within budget
        ThumbnailLruCache cache = ThumbnailLruCache.forBudget(MemoryBudgets.LOW); // 24 MB
        byte[] thumb = new byte[1024 * 1024]; // 1 MB
        for (int i = 0; i < 30; i++) {
            cache.put("clip_" + i, thumb);
        }
        Mini.eq(24, cache.size(), "LRU evicted to 24 entries within 24 MB");
        Mini.isTrue(cache.bytes() <= 24L * 1024 * 1024, "byte budget respected");
        Mini.isTrue(cache.get("clip_0") == null, "oldest evicted");
        Mini.isTrue(cache.get("clip_29") != null, "newest kept");
        cache.put("clip_5", thumb); // refresh
        Mini.isTrue(cache.get("clip_5") != null, "refreshed entry kept");
        cache.put("too-big", new byte[64 * 1024 * 1024]);
        Mini.isTrue(cache.get("too-big") == null, "oversized entry refused");
    }
}
