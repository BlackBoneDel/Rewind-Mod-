package dev.rewind.core.config;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

/** Migrator chain + atomic store + .bak backups (C50). */
public final class ConfigMigratorAndStoreTest implements Case {
    @Override
    public void run() throws Exception {
        ConfigMigratorRegistry reg = new ConfigMigratorRegistry();

        // v1 identity: migrateToText normalizes schema
        RewindConfig def = RewindConfig.defaults();
        Optional<String> migrated = reg.migrateToText(def.toJson());
        Mini.isTrue(migrated.isPresent(), "v1 migrates");
        Mini.contains(migrated.get(), "\"schemaVersion\": 1", "schema pinned to current");

        // broken input returns empty (caller keeps .bak)
        Mini.isTrue(reg.migrateToText("{broken").isEmpty(), "broken input rejected");

        // a v0 legacy file (no schemaVersion) gets schemaVersion injected
        String legacy = "{\"shadowRewind\":{\"enabled\":false}}";
        Optional<Map<String, Object>> m = reg.migrate(legacy);
        Mini.isTrue(m.isPresent() && m.get().get("schemaVersion").equals(1L),
                "legacy file gains schemaVersion 1");

        // store: saveAtomic + load round trip
        Path dir = Files.createTempDirectory("rewa-cfg");
        Path file = dir.resolve("config/rewindanything.json");
        ConfigStore.saveAtomic(file, def.toJsonPretty());
        String loaded = ConfigStore.load(file).orElseThrow();
        Mini.eq(def.toJson(), RewindConfig.fromJson(loaded).toJson(), "atomic save/load round trip");

        // loadOrCreate with corrupted content: backs up + writes fresh default
        Files.writeString(file, "{definitely not json");
        RewindConfig recovered = ConfigStore.loadOrCreate(file, reg);
        Mini.eq(RewindConfig.defaults().toJson(), recovered.toJson(), "corrupt config -> default");
        boolean hasBak = false;
        try (var s = Files.list(dir.resolve("config"))) {
            hasBak = s.anyMatch(p -> p.getFileName().toString().contains(".bak."));
        }
        Mini.isTrue(hasBak, ".bak.<timestamp> backup created");

        // loadOrCreate on missing file creates a valid default file
        Path fresh = dir.resolve("fresh.json");
        ConfigStore.loadOrCreate(fresh, reg);
        Mini.isTrue(RewindConfig.tryFromJson(Files.readString(fresh)).isPresent(),
                "fresh config file is parseable");

        // migration backup helper
        Path proj = dir.resolve("old.rwa-proj");
        Files.writeString(proj, "{}");
        Path bak = ProjectImportSanitizerHelper.backup(proj);
        Mini.isTrue(bak != null && Files.exists(bak), "project .bak created");
        Mini.contains(bak.getFileName().toString(), ".bak.", "backup name has version suffix");
    }

    /** tiny shim so this test does not depend on archive package ordering */
    private static final class ProjectImportSanitizerHelper {
        static Path backup(Path p) {
            try {
                return dev.rewind.core.archive.ProjectMigrationBackup.backupBeforeMigration(p, 1);
            } catch (Exception e) {
                return null;
            }
        }
    }
}
