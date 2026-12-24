package dev.rewind.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal, strict JSON parser/writer for RewindConfig and .rwa metadata (INV-07).
 *
 * Security posture:
 *  - No reflective instantiation, no code execution, no external entities (it is not XML).
 *  - Hard depth limit (default 16, plan TC-F0-M2-03) protects against stack bombs.
 *  - Duplicate keys: last one wins ( LinkedHashMap ).
 *  - Numbers: integral values parse to Long (exact), everything else to Double.
 */
public final class Json {

    public static final int MAX_DEPTH = 16;

    private Json() {
    }

    public static final class JsonException extends RuntimeException {
        public JsonException(String message) {
            super(message);
        }
    }

    /** Parse with default depth limit ({@value #MAX_DEPTH}). */
    public static Object parse(String text) {
        return parse(text, MAX_DEPTH);
    }

    /** Parse with explicit depth limit; {@code maxDepth <= 0} rejects every container. */
    public static Object parse(String text, int maxDepth) {
        if (text == null) {
            throw new JsonException("null input");
        }
        Parser p = new Parser(text);
        p.skipWs();
        Object value = p.value(maxDepth);
        p.skipWs();
        if (!p.eof()) {
            throw new JsonException("trailing content at offset " + p.i);
        }
        return value;
    }

    /** Parse returning a top-level object map, or null when input is not an object. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String text, int maxDepth) {
        Object v = parse(text, maxDepth);
        return v instanceof Map ? (Map<String, Object>) v : null;
    }

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        writeValue(sb, value);
        return sb.toString();
    }

    public static String writePretty(Object value) {
        StringBuilder sb = new StringBuilder();
        writePretty(sb, value, 0);
        return sb.toString();
    }

    private static void writeValue(StringBuilder sb, Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String s) {
            writeString(sb, s);
        } else if (v instanceof Boolean b) {
            sb.append(b.booleanValue() ? "true" : "false");
        } else if (v instanceof Double d) {
            if (d.isNaN() || d.isInfinite()) {
                throw new JsonException("cannot serialize NaN/Infinity");
            }
            if (d == Math.floor(d) && !d.isInfinite() && Math.abs(d) < 9.0E15) {
                sb.append((long) (double) d);
            } else {
                sb.append(d.toString());
            }
        } else if (v instanceof Float f) {
            writeValue(sb, (double) f);
        } else if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {
            sb.append(((Number) v).longValue());
        } else if (v instanceof Enum<?> e) {
            writeString(sb, e.name());
        } else if (v instanceof Map<?, ?> m) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                writeString(sb, String.valueOf(e.getKey()));
                sb.append(':');
                writeValue(sb, e.getValue());
            }
            sb.append('}');
        } else if (v instanceof Iterable<?> it) {
            sb.append('[');
            boolean first = true;
            for (Object o : it) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                writeValue(sb, o);
            }
            sb.append(']');
        } else {
            throw new JsonException("unsupported type: " + v.getClass().getName());
        }
    }

    private static void writePretty(StringBuilder sb, Object v, int indent) {
        if (v instanceof Map<?, ?> m && !m.isEmpty()) {
            sb.append("{\n");
            int i = 0;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (i++ > 0) {
                    sb.append(",\n");
                }
                pad(sb, indent + 1);
                writeString(sb, String.valueOf(e.getKey()));
                sb.append(": ");
                writePretty(sb, e.getValue(), indent + 1);
            }
            sb.append('\n');
            pad(sb, indent);
            sb.append('}');
        } else if (v instanceof Iterable<?> it && it.iterator().hasNext()) {
            sb.append("[\n");
            int i = 0;
            for (Object o : it) {
                if (i++ > 0) {
                    sb.append(",\n");
                }
                pad(sb, indent + 1);
                writePretty(sb, o, indent + 1);
            }
            sb.append('\n');
            pad(sb, indent);
            sb.append(']');
        } else {
            writeValue(sb, v);
        }
    }

    private static void pad(StringBuilder sb, int levels) {
        for (int i = 0; i < levels; i++) {
            sb.append("  ");
        }
    }

    public static void writeString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    /* ---------------- typed read helpers ---------------- */

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object o) {
        if (o instanceof Map) {
            return (Map<String, Object>) o;
        }
        return Map.of();
    }

    public static List<Object> asList(Object o) {
        if (o instanceof List<?> l) {
            return new ArrayList<>(l);
        }
        return List.of();
    }

    public static String asString(Object o, String fallback) {
        return o instanceof String s ? s : fallback;
    }

    public static long asLong(Object o, long fallback) {
        if (o instanceof Long l) {
            return l;
        }
        if (o instanceof Double d && d == Math.floor(d) && !d.isInfinite()) {
            return (long) (double) d;
        }
        if (o instanceof String s && s.matches("-?\\d+")) {
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException e) {
                return fallback;
            }
        }
        return fallback;
    }

    public static double asDouble(Object o, double fallback) {
        if (o instanceof Double d) {
            return d;
        }
        if (o instanceof Long l) {
            return l.doubleValue();
        }
        if (o instanceof String s) {
            try {
                return Double.parseDouble(s);
            } catch (NumberFormatException e) {
                return fallback;
            }
        }
        return fallback;
    }

    public static boolean asBool(Object o, boolean fallback) {
        return o instanceof Boolean b ? b : fallback;
    }

    public static <E extends Enum<E>> E asEnum(Object o, Class<E> type, E fallback) {
        if (o instanceof String s) {
            try {
                return Enum.valueOf(type, s);
            } catch (IllegalArgumentException e) {
                return fallback;
            }
        }
        return fallback;
    }

    private static final class Parser {
        private final String s;
        private int i;

        Parser(String s) {
            this.s = s;
        }

        boolean eof() {
            return i >= s.length();
        }

        void skipWs() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    i++;
                } else {
                    break;
                }
            }
        }

        Object value(int depth) {
            if (eof()) {
                throw new JsonException("unexpected end of input");
            }
            char c = s.charAt(i);
            switch (c) {
                case '{':
                    return object(depth);
                case '[':
                    return array(depth);
                case '"':
                    return string();
                case 't':
                    expect("true");
                    return Boolean.TRUE;
                case 'f':
                    expect("false");
                    return Boolean.FALSE;
                case 'n':
                    expect("null");
                    return null;
                default:
                    return number();
            }
        }

        private Map<String, Object> object(int depth) {
            if (depth <= 0) {
                throw new JsonException("depth limit exceeded");
            }
            Map<String, Object> m = new LinkedHashMap<>();
            i++; // '{'
            skipWs();
            if (!eof() && s.charAt(i) == '}') {
                i++;
                return m;
            }
            while (true) {
                skipWs();
                if (eof() || s.charAt(i) != '"') {
                    throw new JsonException("expected key at offset " + i);
                }
                String key = string();
                skipWs();
                if (eof() || s.charAt(i) != ':') {
                    throw new JsonException("expected ':' at offset " + i);
                }
                i++;
                skipWs();
                m.put(key, value(depth - 1));
                skipWs();
                if (eof()) {
                    throw new JsonException("unterminated object");
                }
                char c = s.charAt(i);
                if (c == ',') {
                    i++;
                    continue;
                }
                if (c == '}') {
                    i++;
                    return m;
                }
                throw new JsonException("expected ',' or '}' at offset " + i);
            }
        }

        private List<Object> array(int depth) {
            if (depth <= 0) {
                throw new JsonException("depth limit exceeded");
            }
            List<Object> l = new ArrayList<>();
            i++; // '['
            skipWs();
            if (!eof() && s.charAt(i) == ']') {
                i++;
                return l;
            }
            while (true) {
                skipWs();
                l.add(value(depth - 1));
                skipWs();
                if (eof()) {
                    throw new JsonException("unterminated array");
                }
                char c = s.charAt(i);
                if (c == ',') {
                    i++;
                    continue;
                }
                if (c == ']') {
                    i++;
                    return l;
                }
                throw new JsonException("expected ',' or ']' at offset " + i);
            }
        }

        private String string() {
            StringBuilder sb = new StringBuilder();
            i++; // opening quote
            while (true) {
                if (eof()) {
                    throw new JsonException("unterminated string");
                }
                char c = s.charAt(i++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (eof()) {
                        throw new JsonException("unterminated escape");
                    }
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"' -> sb.append('"');
                        case '\\' -> sb.append('\\');
                        case '/' -> sb.append('/');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (i + 4 > s.length()) {
                                throw new JsonException("bad unicode escape");
                            }
                            String hex = s.substring(i, i + 4);
                            i += 4;
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException nfe) {
                                throw new JsonException("bad unicode escape");
                            }
                        }
                        default -> throw new JsonException("bad escape \\" + e);
                    }
                } else if (c < 0x20) {
                    throw new JsonException("raw control character in string");
                } else {
                    sb.append(c);
                }
            }
        }

        private Object number() {
            int start = i;
            if (!eof() && (s.charAt(i) == '-' || s.charAt(i) == '+')) {
                i++;
            }
            boolean integral = true;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c >= '0' && c <= '9') {
                    i++;
                } else if (c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
                    integral = false;
                    i++;
                } else {
                    break;
                }
            }
            if (i == start) {
                throw new JsonException("expected value at offset " + start);
            }
            String token = s.substring(start, i);
            try {
                if (integral) {
                    return Long.parseLong(token);
                }
                return Double.parseDouble(token);
            } catch (NumberFormatException e) {
                throw new JsonException("bad number '" + token + "'");
            }
        }

        private void expect(String literal) {
            if (!s.startsWith(literal, i)) {
                throw new JsonException("bad token at offset " + i);
            }
            i += literal.length();
        }
    }
}
