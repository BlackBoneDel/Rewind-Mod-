package dev.rewind.core.config;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Nivel 2 de la pirámide (TC-F0-M2-03): propiedades jqwik sobre JSON,
 * sanitizador y confinamiento de rutas. Corre bajo Gradle (JUnit Platform);
 * el arnés ECJ offline lo excluye por no tener jqwik en su classpath.
 */
class ConfigPropertyFuzzTest {

    @Property(tries = 500)
    void jsonEscapesAnyStringRoundTrip(@ForAll String value) {
        String json = Json.write(value);
        assertEquals(value, Json.parse(json), "round trip of " + json);
        assertFalse(json.contains("\n"), "writer escapes control chars");
    }

    @Property(tries = 300)
    void sanitizerRejectsEveryForbiddenSubstring(@ForAll int seed) {
        for (String bad : ConfigSanitizer.forbiddenSubstrings()) {
            List<String> argv = new ArrayList<>(List.of("-flag", "clean" + seed));
            argv.add(bad);
            assertFalse(ConfigSanitizer.isArgvSafe(argv), "must reject: " + bad);
        }
        for (String flag : ConfigSanitizer.forbiddenFlags()) {
            List<String> argv = new ArrayList<>(List.of("ok", "ok"));
            argv.add(flag);
            argv.add("value");
            assertFalse(ConfigSanitizer.isArgvSafe(argv), "must reject flag: " + flag);
        }
    }

    @Property(tries = 300)
    void insideDirectoryAcceptsOnlyContainedPaths(@ForAll int seed, @ForAll int depth) {
        String root = "/games/rec";
        String rel = "a/b" + Math.abs(seed) % 97;
        assertTrue(ConfigSanitizer.isInsideDirectory(root, root + "/" + rel));
        assertTrue(ConfigSanitizer.isInsideDirectory(root, rel));
        assertFalse(ConfigSanitizer.isInsideDirectory(root, root + "/.." + Math.abs(depth)));
        assertFalse(ConfigSanitizer.isInsideDirectory(root, "/etc/p" + Math.abs(seed)));
    }
}
