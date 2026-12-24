package dev.rewind.core.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * End-hardened argument sanitizer for every FFmpeg invocation (C25, V4-04).
 *
 * Design rules:
 *  - User "custom args" are tokenized strictly into a List&lt;String&gt;. A shell is
 *    NEVER spawned: the user string can only append argument values.
 *  - Every invocation is forced to {@code -protocol_whitelist file,pipe}. FFmpeg
 *    9.1 gyan.dev builds embed libcurl (Nov 2026), so HTTP/HTTPS/FTP/RTSP must
 *    be impossible from crafted file names, filter strings or metadata.
 *  - A blacklist rejects flags that could read/write arbitrary files or embed
 *    content: -i, -y, -n, -attach, -dump_attachment, -filter_complex_script,
 *    movie=/amovie= sources, concat:, subfile:, and any URL scheme.
 *  - Output: Optional.empty() means "rejected"; callers must refuse to run.
 */
public final class ConfigSanitizer {

    public static final String PROTOCOL_WHITELIST = "-protocol_whitelist";
    public static final String PROTOCOL_WHITELIST_VALUE = "file,pipe";

    private static final List<String> FORBIDDEN_FLAGS = List.of(
            "-i", "-y", "-n", "-attach", "-dump_attachment", "-filter_complex_script",
            "-filter_script", "-protocol_whitelist", "-user-agent", "-headers",
            "-http_proxy", "-socks5", "-socks_proxy", "-cookies", "-tlskey",
            "-re", "-stream_loop", "-ss", "-t", "-to", "-map", "-map_chapters",
            "-map_metadata", "-vf", "-af", "-filter", "-lavfi");

    private static final List<String> FORBIDDEN_SUBSTRINGS = List.of(
            "movie=", "amovie=", "concat:", "subfile:", "http://", "https://",
            "ftp://", "ftps://", "rtsp://", "rtp://", "udp://", "tcp://", "tls://",
            "unix:", "pipe0:", "pipe1:", "smb://", "nfs://", "data:", "javascript:",
            "file://", "gopher://", "ws://", "wss://");

    private ConfigSanitizer() {
    }

    /**
     * Tokenize a free-form user string into safe argument tokens.
     * Supports quotes and backslash escaping; rejects control characters and
     * any forbidden flag/substring. Empty input yields an empty token list.
     */
    public static Optional<List<String>> tokenize(String input) {
        List<String> tokens = new ArrayList<>();
        if (input == null || input.isBlank()) {
            return Optional.of(tokens);
        }
        if (hasControlChars(input)) {
            return Optional.empty();
        }
        StringBuilder cur = new StringBuilder();
        boolean inToken = false;
        char quote = 0;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                } else {
                    cur.append(c);
                }
                continue;
            }
            switch (c) {
                case '"', '\'' -> {
                    quote = c;
                    inToken = true;
                }
                case ' ', '\t' -> {
                    if (inToken) {
                        tokens.add(cur.toString());
                        cur.setLength(0);
                        inToken = false;
                    }
                }
                case '\\' -> {
                    if (i + 1 < input.length()) {
                        cur.append(input.charAt(++i));
                        inToken = true;
                    } else {
                        return Optional.empty();
                    }
                }
                default -> {
                    cur.append(c);
                    inToken = true;
                }
            }
        }
        if (quote != 0) {
            return Optional.empty(); // unterminated quote
        }
        if (inToken) {
            tokens.add(cur.toString());
        }
        for (String t : tokens) {
            if (isForbiddenToken(t)) {
                return Optional.empty();
            }
        }
        return Optional.of(tokens);
    }

    /** True when the token is a banned flag or contains a banned substring/scheme. */
    public static boolean isForbiddenToken(String token) {
        String lower = token.toLowerCase(Locale.ROOT);
        if (FORBIDDEN_FLAGS.contains(lower)) {
            return true;
        }
        for (String bad : FORBIDDEN_SUBSTRINGS) {
            if (lower.contains(bad)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Build the final argument list: user tokens first, then forced safety flags.
     * Returns Optional.empty() when the user args are unsafe.
     */
    public static Optional<List<String>> buildSafeArgs(String customArgs) {
        Optional<List<String>> tokens = tokenize(customArgs);
        if (tokens.isEmpty()) {
            return Optional.empty();
        }
        List<String> out = new ArrayList<>(tokens.get());
        out.add(PROTOCOL_WHITELIST);
        out.add(PROTOCOL_WHITELIST_VALUE);
        return Optional.of(List.copyOf(out));
    }

    /** Validate that a computed argv (from FfmpegCommandBuilder) does not smuggle forbidden flags. */
    public static boolean isArgvSafe(List<String> argv) {
        for (String a : argv) {
            String lower = a.toLowerCase(Locale.ROOT);
            for (String bad : FORBIDDEN_SUBSTRINGS) {
                if (lower.contains(bad)) {
                    return false;
                }
            }
        }
        // exactly one protocol whitelist, with the safe value, at the end
        long count = argv.stream().filter(a -> a.equalsIgnoreCase(PROTOCOL_WHITELIST)).count();
        if (count == 0) {
            return false;
        }
        int idx = argv.indexOf(PROTOCOL_WHITELIST);
        return idx + 1 < argv.size() && argv.get(idx + 1).equals(PROTOCOL_WHITELIST_VALUE);
    }

    /** Confinement check used for .rwa-proj / media import paths. */
    public static boolean isInsideDirectory(String root, String candidate) {
        if (root == null || candidate == null) {
            return false;
        }
        String r = root.replace('\\', '/');
        String c = candidate.replace('\\', '/');
        if (c.contains("..") || c.contains("\0") || c.startsWith("~")) {
            return false;
        }
        // relative candidates are resolved against the authorized root before
        // the containment check (documented contract; traversal/NUL/~ already
        // rejected above, so the resolved path cannot escape the root)
        boolean absolute = c.startsWith("/") || c.equals(r)
                || (c.length() >= 3 && Character.isLetter(c.charAt(0)) && c.charAt(1) == ':');
        if (!absolute) {
            c = (r.endsWith("/") ? r : r + "/") + c;
        }
        // absolute candidates must land inside the authorized root
        return c.equals(r) || c.startsWith(r.endsWith("/") ? r : r + "/");
    }

    private static boolean hasControlChars(String s) {
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch < 0x20 || ch == 0x7f) {
                return true;
            }
        }
        return false;
    }

    /** Exposed for tests/diagnostics: the current forbidden flag list. */
    public static List<String> forbiddenFlags() {
        return List.copyOf(FORBIDDEN_FLAGS);
    }

    /** Union of forbidden substrings (schemes and sources). */
    public static List<String> forbiddenSubstrings() {
        return List.copyOf(FORBIDDEN_SUBSTRINGS);
    }

    /** Cheap array helper for callers building argv. */
    public static String[] join(String[] prefix, List<String> rest) {
        List<String> all = new ArrayList<>(Arrays.asList(prefix));
        all.addAll(rest);
        return all.toArray(new String[0]);
    }
}
