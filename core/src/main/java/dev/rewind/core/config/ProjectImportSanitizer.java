package dev.rewind.core.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Hardened importer for third-party project files (.rwa-proj, .rwa) and
 * embedded media commands (C22, C25). Everything is validated BEFORE any file
 * is written; a rejected import never touches disk.
 */
public final class ProjectImportSanitizer {

    private static final List<String> FORBIDDEN_MEDIA_EXTENSIONS = List.of(
            ".exe", ".dll", ".so", ".dylib", ".bat", ".cmd", ".ps1", ".sh", ".jar", ".py", ".class");

    private ProjectImportSanitizer() {
    }

    /** Result of a project import validation. */
    public record Result(boolean accepted, List<String> problems, List<String> mediaPaths,
                         List<String> audioTracks) {

        static Result reject(String problem) {
            return new Result(false, List.of(problem), List.of(), List.of());
        }
    }

    /**
     * Validate a parsed project document (map form) plus its import directory.
     * Media paths must stay inside the authorized directory; embedded FFmpeg
     * args must pass {@link ConfigSanitizer}.
     */
    public static Result validate(Map<String, Object> projectDoc, String authorizedDirectory) {
        if (projectDoc == null) {
            return Result.reject("project document is null");
        }
        if (authorizedDirectory == null || authorizedDirectory.isBlank()) {
            return Result.reject("authorized directory missing");
        }
        Object schema = projectDoc.get("schemaVersion");
        if (!(schema instanceof Long v) || v != 1L) {
            return Result.reject("unsupported project schemaVersion");
        }
        List<String> problems = new ArrayList<>();
        List<String> media = new ArrayList<>();
        Object tracks = projectDoc.get("tracks");
        if (tracks instanceof List<?> list) {
            for (Object t : list) {
                Map<String, Object> track = Json.asMap(t);
                Object clips = track.get("clips");
                if (clips instanceof List<?> clipList) {
                    for (Object cObj : clipList) {
                        Map<String, Object> clip = Json.asMap(cObj);
                        String mediaPath = Json.asString(clip.get("mediaPath"), "");
                        if (!mediaPath.isEmpty()) {
                            if (isForbiddenMedia(mediaPath)) {
                                problems.add("forbidden media type: " + mediaPath);
                            } else if (!ConfigSanitizer.isInsideDirectory(authorizedDirectory, mediaPath)) {
                                problems.add("media outside authorized directory: " + mediaPath);
                            } else {
                                media.add(mediaPath);
                            }
                        }
                    }
                }
            }
        }
        Object args = projectDoc.get("customFfmpegArgs");
        if (args instanceof String s && !s.isBlank()) {
            var tokens = ConfigSanitizer.tokenize(s);
            if (tokens.isEmpty() || !ConfigSanitizer.isArgvSafe(tokens.get())) {
                problems.add("embedded ffmpeg args rejected by sanitizer");
            }
        }
        Object name = projectDoc.get("name");
        if (name instanceof String s && (s.isBlank() || s.contains("..") || s.contains("\0"))) {
            problems.add("invalid project name");
        }
        if (!problems.isEmpty()) {
            return new Result(false, List.copyOf(problems), List.of(), List.of());
        }
        return new Result(true, List.of(), List.copyOf(media), List.of());
    }

    /** Reject executable/script extensions even inside the authorized directory. */
    public static boolean isForbiddenMedia(String path) {
        String lower = path.toLowerCase();
        for (String ext : FORBIDDEN_MEDIA_EXTENSIONS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return lower.contains("\0");
    }

    /** Convenience: parse + validate raw JSON text. */
    public static Optional<Result> validateJson(String jsonText, String authorizedDirectory) {
        try {
            Object root = Json.parse(jsonText);
            if (!(root instanceof Map)) {
                return Optional.of(Result.reject("project root must be an object"));
            }
            return Optional.of(validate(Json.asMap(root), authorizedDirectory));
        } catch (RuntimeException e) {
            return Optional.of(Result.reject("malformed project JSON: " + e.getMessage()));
        }
    }
}
