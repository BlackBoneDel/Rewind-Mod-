package dev.rewind.core.config;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;
import java.util.Optional;

/** TC-F0-M2-04: the sanitizer blocks shell/protocol attacks and injects the whitelist. */
public final class ConfigSanitizerTest implements Case {
    @Override
    public void run() {
        // forced whitelist injection
        Optional<List<String>> safe = ConfigSanitizer.buildSafeArgs("-crf 20");
        Mini.isTrue(safe.isPresent(), "simple args accepted");
        Mini.isTrue(safe.get().contains(ConfigSanitizer.PROTOCOL_WHITELIST)
                        && safe.get().contains(ConfigSanitizer.PROTOCOL_WHITELIST_VALUE),
                "-protocol_whitelist file,pipe injected (V4-04 libcurl defense)");
        Mini.eq(2, safe.get().size() - 2, "custom args preserved");

        // forbidden flags
        for (String bad : new String[]{
                "-i evil.mp4", "-y", "-n", "-attach x", "-dump_attachment", "-filter_complex_script f",
                "-map 0", "-ss 10", "-to 20", "-vf scale=1:1", "-af atempo=2", "-filter x", "-lavfi x",
                "-protocol_whitelist file,pipe,http", "-user-agent bot", "-headers X", "-http_proxy http://x",
                "-re", "-stream_loop 5"}) {
            Mini.isTrue(ConfigSanitizer.tokenize(bad).isEmpty(), "flag rejected: " + bad);
        }

        // forbidden substrings / schemes
        for (String bad : new String[]{
                "movie=x.mkv", "amovie=x", "concat:foo", "subfile:bar", "http://evil", "https://evil",
                "ftp://x", "rtsp://x", "udp://x", "tcp://x", "file:///etc/passwd", "data:text/plain,x",
                "javascript:alert(1)"}) {
            Mini.isTrue(ConfigSanitizer.tokenize(bad).isEmpty(), "substring rejected: " + bad);
            Mini.isTrue(ConfigSanitizer.isForbiddenToken(bad), "isForbiddenToken: " + bad);
        }

        // shell metacharacters must survive ONLY as inert token characters, never shell
        Optional<List<String>> quoted = ConfigSanitizer.tokenize("-crf '18' -preset medium");
        Mini.isTrue(quoted.isPresent() && quoted.get().size() == 4, "quotes tokenize");
        Mini.isTrue(ConfigSanitizer.tokenize("a;b").isPresent()
                && ConfigSanitizer.tokenize("a;b").get().contains("a;b"),
                "semicolon stays inert (never executed by a shell)");
        Mini.isTrue(ConfigSanitizer.tokenize("$(rm -rf /)").isPresent(),
                "command substitution stays inert (no shell spawned)");
        Mini.isTrue(ConfigSanitizer.tokenize("a && b").isPresent(),
                "&& stays inert (no shell spawned)");

        // control characters rejected
        Mini.isTrue(ConfigSanitizer.tokenize("a\u0000b").isEmpty(), "NUL rejected");
        Mini.isTrue(ConfigSanitizer.tokenize("a\u001Bb").isEmpty(), "ESC rejected");
        Mini.isTrue(ConfigSanitizer.tokenize("unterminated ").isPresent(), "trailing space ok");
        Mini.isTrue(ConfigSanitizer.tokenize("\"unterminated").isEmpty(), "unterminated quote rejected");

        // argv-level safety (FfmpegCommandBuilder output passes)
        java.util.List<String> argv = java.util.List.of(
                "ffmpeg", "-i", "in.mkv", "-c", "copy", "out.mp4",
                ConfigSanitizer.PROTOCOL_WHITELIST, ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        Mini.isTrue(ConfigSanitizer.isArgvSafe(argv), "valid argv passes");

        java.util.List<String> missingWhitelist = java.util.List.of("ffmpeg", "-i", "a", "b");
        Mini.isTrue(!ConfigSanitizer.isArgvSafe(missingWhitelist), "argv without whitelist rejected");

        java.util.List<String> smuggled = java.util.List.of("ffmpeg", "https://evil/x", "out",
                ConfigSanitizer.PROTOCOL_WHITELIST, ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        Mini.isTrue(!ConfigSanitizer.isArgvSafe(smuggled), "argv with URL rejected");

        // path confinement
        Mini.isTrue(ConfigSanitizer.isInsideDirectory("/games/rec", "/games/rec/a/b.mkv"),
                "inside path accepted");
        Mini.isTrue(!ConfigSanitizer.isInsideDirectory("/games/rec", "/etc/passwd"),
                "absolute outside rejected");
        Mini.isTrue(!ConfigSanitizer.isInsideDirectory("/games/rec", "/games/rec/../../etc"),
                "traversal rejected");
        Mini.isTrue(!ConfigSanitizer.isInsideDirectory("/games/rec", "/games/rec\u0000/x"),
                "NUL rejected");

        // config-level: customFfmpegArgs with attack is neutralized by validator
        RewindConfig evil = RewindConfig.fromJsonMap(java.util.Map.of(
                "encoding", java.util.Map.of("customFfmpegArgs", "-attach http://evil.com/x")));
        Mini.isTrue(!ConfigValidator.issues(evil).isEmpty(), "validator flags malicious custom args");
        RewindConfig clean = ConfigValidator.sanitized(evil);
        Mini.eq("", clean.encoding().customFfmpegArgs(), "malicious custom args emptied");

        RewindConfig ok = RewindConfig.fromJsonMap(java.util.Map.of(
                "encoding", java.util.Map.of("customFfmpegArgs", "-crf 18")));
        Mini.isTrue(ConfigValidator.issues(ok).isEmpty(), "benign custom args pass validator");
        Mini.eq("-crf 18", ConfigValidator.sanitized(ok).encoding().customFfmpegArgs(),
                "benign custom args preserved");
    }
}
