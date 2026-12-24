package dev.rewind.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Chain-based configuration migrator (M0.2). Every migration receives the
 * previous schema map and returns the next one; the chain walks forward
 * (fromVersion+1 ... current). A migration that throws aborts the chain and
 * the original text is preserved as a .bak backup by {@link ConfigStore}.
 */
public final class ConfigMigratorRegistry {

    /** Single migration step: from a specific schemaVersion to the next. */
    public interface Migration {
        int fromVersion();

        Map<String, Object> apply(Map<String, Object> root);
    }

    private final List<Migration> chain = new ArrayList<>();

    public ConfigMigratorRegistry() {
        // v1 -> v1 identity placeholder kept explicit for the chain-walking test.
        register(new Migration() {
            @Override
            public int fromVersion() {
                return 1;
            }

            @Override
            public Map<String, Object> apply(Map<String, Object> root) {
                return root;
            }
        });
    }

    public void register(Migration m) {
        chain.add(m);
    }

    /** Registered steps, in registration order. */
    public List<Migration> migrations() {
        return List.copyOf(chain);
    }

    /**
     * Migrate a raw JSON config text to the current schema. Returns the migrated
     * map and whether any step actually transformed data. Unknown/broken input
     * yields Optional.empty() (caller keeps the .bak and starts a fresh config).
     */
    public Optional<Map<String, Object>> migrate(String jsonText) {
        Object parsed;
        try {
            parsed = Json.parse(jsonText);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        Map<String, Object> root = Json.asMap(parsed);
        long version = Json.asLong(root.get("schemaVersion"), 0L);
        if (version <= 0) {
            root.put("schemaVersion", 1L);
            version = 1;
        }
        boolean changed = false;
        while (version < RewindConfig.SCHEMA_VERSION) {
            Migration step = find((int) version);
            if (step == null) {
                return Optional.empty();
            }
            try {
                Map<String, Object> next = step.apply(root);
                if (next == null) {
                    return Optional.empty();
                }
                changed = true;
                root = next;
            } catch (RuntimeException e) {
                return Optional.empty();
            }
            root.put("schemaVersion", version + 1);
            version++;
        }
        return Optional.of(changed ? root : root);
    }

    private Migration find(int fromVersion) {
        for (Migration m : chain) {
            if (m.fromVersion() == fromVersion) {
                return m;
            }
        }
        return null;
    }

    /** Build a normalized (current-schema) config text from any input text. */
    public Optional<String> migrateToText(String jsonText) {
        Optional<Map<String, Object>> migrated = migrate(jsonText);
        if (migrated.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> root = new LinkedHashMap<>(migrated.get());
        root.putIfAbsent("general", RewindConfig.General.defaults().toMap());
        return Optional.of(Json.writePretty(root));
    }
}
