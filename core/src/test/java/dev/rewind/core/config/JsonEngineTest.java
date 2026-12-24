package dev.rewind.core.config;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;
import java.util.Map;

/** TC-F0-M2-01 (engine part): JSON parse/write round trips + depth guard. */
public final class JsonEngineTest implements Case {
    @Override
    public void run() {
        // primitives
        Mini.eq(123L, Json.parse("123"), "long parse");
        Mini.eq(1.5d, Json.parse("1.5"), "double parse");
        Mini.eq("a\"b", Json.parse("\"a\\\"b\""), "string escapes");
        Mini.eq(Boolean.TRUE, Json.parse("true"), "true parse");
        Mini.eq(null, Json.parse("null"), "null parse");

        // object/array round trip
        String json = "{\"a\":1,\"b\":[true,null,\"x\"],\"c\":{\"d\":-2}}";
        Map<String, Object> parsed = Json.asMap(Json.parse(json));
        Mini.eq(3, parsed.size(), "top-level keys");
        Mini.eq(1L, parsed.get("a"), "nested long");
        Mini.eq(3, Json.asList(parsed.get("b")).size(), "nested array");
        Mini.eq(json, Json.write(Json.parse(json)), "write(parse(x)) == x (normalized)");

        // unicode escape
        Mini.eq("ñ", Json.parse("\"\\u00f1\""), "unicode escape");

        // depth limit (TC-F0-M2-03): 17 nested arrays must fail, 16 must pass
        StringBuilder deep = new StringBuilder();
        for (int i = 0; i < 17; i++) {
            deep.append('[');
        }
        for (int i = 0; i < 17; i++) {
            deep.append(']');
        }
        Mini.throwsA(() -> Json.parse(deep.toString()), Json.JsonException.class, "17-level depth rejected");

        StringBuilder ok = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            ok.append('[');
        }
        ok.append('1');
        for (int i = 0; i < 16; i++) {
            ok.append(']');
        }
        Mini.isTrue(Json.parse(ok.toString()) instanceof List, "16-level depth accepted");

        // malformed inputs never throw out of parse's contract (they throw JsonException)
        for (String bad : List.of("", "{", "[1,", "{\"a\":}", "\"unterminated", "12.13.14", "tru",
                "01]", "{\"a\" 1}")) {
            Mini.throwsA(() -> Json.parse(bad), Json.JsonException.class, "malformed rejected: " + bad);
        }

        // pretty writer stays parseable
        Map<String, Object> cfg = RewindConfig.defaults().toJsonMap();
        String pretty = Json.writePretty(cfg);
        @SuppressWarnings("unchecked")
        Map<String, Object> reparsed = (Map<String, Object>) Json.parse(pretty);
        Mini.eq(normalize(cfg), normalize(reparsed), "pretty write round trip (numbers normalized)");

        // writer escapes control chars
        String escaped = Json.write("line\nbreak\ttab");
        Mini.notContains(escaped, "\n", "writer escapes newline");
        Mini.eq("line\nbreak\ttab", Json.parse(escaped), "escaped round trip");
    }

    /** Normalize numeric leaves to Double so 1.0 vs 1 serialize identically. */
    private static Map<String, Object> normalize(Map<String, Object> in) {
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        for (var e : in.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> cast = (Map<String, Object>) m;
                out.put(e.getKey(), normalize(cast));
            } else if (v instanceof List<?> l) {
                out.put(e.getKey(), l);
            } else if (v instanceof Number n) {
                out.put(e.getKey(), n.doubleValue());
            } else {
                out.put(e.getKey(), v);
            }
        }
        return out;
    }
}
