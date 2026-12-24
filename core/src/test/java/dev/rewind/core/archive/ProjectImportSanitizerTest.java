package dev.rewind.core.archive;

import dev.rewind.core.config.ProjectImportSanitizer;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.LinkedHashMap;
import java.util.Map;

/** C22/C25: project import validation before any file write. */
public final class ProjectImportSanitizerTest implements Case {
    @Override
    public void run() {
        // valid project
        Map<String, Object> good = new LinkedHashMap<>();
        good.put("schemaVersion", 1L);
        good.put("name", "my edit");
        good.put("tracks", java.util.List.of(java.util.Map.of(
                "kind", "VIDEO",
                "clips", java.util.List.of(java.util.Map.of(
                        "mediaPath", "/projects/media/game.mkv")))));
        var ok = ProjectImportSanitizer.validate(good, "/projects");
        Mini.isTrue(ok.accepted(), "clean project accepted");
        Mini.eq(1, ok.mediaPaths().size(), "media path registered");

        // media escaping the authorized dir
        Map<String, Object> escape = new LinkedHashMap<>(good);
        escape.put("tracks", java.util.List.of(java.util.Map.of(
                "kind", "VIDEO",
                "clips", java.util.List.of(java.util.Map.of("mediaPath", "/etc/shadow")))));
        var r2 = ProjectImportSanitizer.validate(escape, "/projects");
        Mini.isTrue(!r2.accepted(), "media outside authorized dir rejected");
        Mini.contains(String.join("; ", r2.problems()), "outside", "reason documented");

        // traversal media
        Map<String, Object> traversal = new LinkedHashMap<>(good);
        traversal.put("tracks", java.util.List.of(java.util.Map.of(
                "kind", "VIDEO",
                "clips", java.util.List.of(java.util.Map.of("mediaPath", "../secret.mkv")))));
        Mini.isTrue(!ProjectImportSanitizer.validate(traversal, "/projects").accepted(),
                "traversal media rejected");

        // executable disguised as media
        Map<String, Object> exe = new LinkedHashMap<>(good);
        exe.put("tracks", java.util.List.of(java.util.Map.of(
                "kind", "VIDEO",
                "clips", java.util.List.of(java.util.Map.of("mediaPath", "/projects/media/virus.exe")))));
        Mini.isTrue(!ProjectImportSanitizer.validate(exe, "/projects").accepted(),
                "exe media rejected");
        Map<String, Object> script = new LinkedHashMap<>(good);
        script.put("tracks", java.util.List.of(java.util.Map.of(
                "kind", "VIDEO",
                "clips", java.util.List.of(java.util.Map.of("mediaPath", "/projects/media/run.sh")))));
        Mini.isTrue(!ProjectImportSanitizer.validate(script, "/projects").accepted(),
                "script media rejected");

        // embedded malicious ffmpeg args
        Map<String, Object> evilArgs = new LinkedHashMap<>(good);
        evilArgs.put("customFfmpegArgs", "-i http://evil/x");
        Mini.isTrue(!ProjectImportSanitizer.validate(evilArgs, "/projects").accepted(),
                "embedded URL args rejected");

        // wrong schema
        Map<String, Object> wrongSchema = new LinkedHashMap<>(good);
        wrongSchema.put("schemaVersion", 2L);
        Mini.isTrue(!ProjectImportSanitizer.validate(wrongSchema, "/projects").accepted(),
                "unknown schema rejected");

        // null doc / dir
        Mini.isTrue(!ProjectImportSanitizer.validate(null, "/projects").accepted(), "null doc rejected");
        Mini.isTrue(!ProjectImportSanitizer.validate(good, null).accepted(), "null dir rejected");

        // blank name rejected
        Map<String, Object> blankName = new LinkedHashMap<>(good);
        blankName.put("name", "");
        Mini.isTrue(!ProjectImportSanitizer.validate(blankName, "/projects").accepted(),
                "blank project name rejected");

        // JSON wrapper: malformed json rejected with reason
        var malformed = ProjectImportSanitizer.validateJson("{oops", "/projects");
        Mini.isTrue(malformed.isPresent() && !malformed.get().accepted(), "malformed json rejected");

        // forbidden media check is public and precise
        Mini.isTrue(ProjectImportSanitizer.isForbiddenMedia("a.jar"), "jar forbidden");
        Mini.isTrue(ProjectImportSanitizer.isForbiddenMedia("a.dll"), "dll forbidden");
        Mini.isTrue(ProjectImportSanitizer.isForbiddenMedia("a.PY"), "py forbidden (case-insensitive)");
        Mini.isTrue(!ProjectImportSanitizer.isForbiddenMedia("a.mkv"), "mkv allowed");
        Mini.isTrue(!ProjectImportSanitizer.isForbiddenMedia("a.wav"), "wav allowed");
    }
}
