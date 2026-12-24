package dev.rewind.core.config;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * TC-F0-M2-01 (i18n part): en_us.json and es_es.json define EXACTLY the same
 * keys (INV-07). The test reads them straight from the repo sources so it runs
 * without Minecraft. JSON parsing uses a tiny embedded reader (no Gson).
 */
public final class I18nParityTest implements Case {
    @Override
    public void run() throws Exception {
        Path repo = findRepoRoot();
        Path en = repo.resolve("fabric-client/src/main/resources/assets/rewindanything/lang/en_us.json");
        Path es = repo.resolve("fabric-client/src/main/resources/assets/rewindanything/lang/es_es.json");
        Mini.isTrue(Files.exists(en), "en_us.json exists");
        Mini.isTrue(Files.exists(es), "es_es.json exists");

        Set<String> enKeys = keys(en);
        Set<String> esKeys = keys(es);
        Mini.eq(enKeys, esKeys, "en/es key parity");

        Set<String> missing = new TreeSet<>(enKeys);
        missing.removeAll(esKeys);
        Mini.isTrue(missing.isEmpty(), "no missing es keys: " + missing);

        // every key carries the rewindanything prefix
        boolean prefixed = enKeys.stream().allMatch(k -> k.startsWith("rewindanything."));
        Mini.isTrue(prefixed, "all keys namespaced under rewindanything.");

        // INV-03 message present in both languages (Shadow OFF by default wording)
        Mini.isTrue(enKeys.contains("rewindanything.settings.shadow.enabled"), "shadow key present");
        // at least 40 keys (the full surface)
        Mini.gt(enKeys.size(), 40, "i18n surface complete (" + enKeys.size() + " keys)");
    }

    private static Set<String> keys(Path file) throws Exception {
        String text = Files.readString(file);
        Object root = Json.parse(text);
        Mini.isTrue(root instanceof Map, "lang root is an object");
        return new TreeSet<>(((Map<String, Object>) root).keySet());
    }

    private static Path findRepoRoot() {
        Path p = Path.of(".").toAbsolutePath();
        for (int i = 0; i < 4; i++) {
            if (Files.exists(p.resolve("gradle/libs.versions.toml"))) {
                return p;
            }
            p = p.getParent();
        }
        return Path.of(".").toAbsolutePath();
    }
}
