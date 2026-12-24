package dev.rewind.core.config;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** TC-F0-M2-03: 500 malformed JSON configs never crash; the engine degrades to defaults. */
public final class ConfigFuzzTest implements Case {
    @Override
    public void run() {
        Random rnd = new Random(42);
        List<String> corpus = new ArrayList<>();
        // structured mutations of a valid config
        String base = RewindConfig.defaults().toJson();
        corpus.add("");
        corpus.add("{");
        corpus.add("}");
        corpus.add(base.substring(0, base.length() / 2));
        corpus.add(base + "garbage");
        corpus.add(base.replace(':', ';'));
        corpus.add("{\"schemaVersion\":999}");
        corpus.add("null");
        corpus.add("[]");
        corpus.add("3.14");
        corpus.add("{\"capture\":{\"targetFps\":1e999}}");
        corpus.add("{\"audio\":{\"game\":{\"gainPercent\":\"notanumber\"}}}");
        // random mutations
        for (int i = 0; i < 488; i++) {
            StringBuilder sb = new StringBuilder(base);
            int ops = 1 + rnd.nextInt(6);
            for (int o = 0; o < ops; o++) {
                int pos = rnd.nextInt(Math.max(1, sb.length()));
                int kind = rnd.nextInt(3);
                switch (kind) {
                    case 0 -> sb.insert(pos, (char) (rnd.nextInt(96) + 32));
                    case 1 -> sb.deleteCharAt(Math.min(sb.length() - 1, pos));
                    default -> sb.setCharAt(Math.min(sb.length() - 1, pos),
                            (char) (rnd.nextInt(96) + 32));
                }
            }
            corpus.add(sb.toString());
        }
        Mini.eq(500, corpus.size(), "fuzz corpus of 500");

        int degraded = 0;
        for (String s : corpus) {
            java.util.Optional<RewindConfig> parsed = RewindConfig.tryFromJson(s);
            if (parsed.isEmpty()) {
                degraded++;
                // must never throw out of tryFromJson
            } else {
                // when it parses, sanitize must succeed and keep invariants
                RewindConfig safe = ConfigValidator.sanitized(parsed.get());
                Mini.isTrue(safe.capture().targetFps() >= 15 && safe.capture().targetFps() <= 240,
                        "sanitized fps in range");
                Mini.isTrue(!safe.shadowRewind().enabled() || s.contains("\"enabled\":true"),
                        "shadow stays off unless explicitly true");
            }
        }
        Mini.gt(degraded, 0, "at least some fuzz inputs degraded to defaults safely");

        // depth-bomb inside a config
        StringBuilder bomb = new StringBuilder("{\"a\":");
        for (int i = 0; i < 30; i++) {
            bomb.append('[');
        }
        bomb.append('1');
        for (int i = 0; i < 30; i++) {
            bomb.append(']');
        }
        bomb.append('}');
        Mini.isTrue(RewindConfig.tryFromJson(bomb.toString()).isEmpty(), "depth bomb -> safe default");
    }
}
