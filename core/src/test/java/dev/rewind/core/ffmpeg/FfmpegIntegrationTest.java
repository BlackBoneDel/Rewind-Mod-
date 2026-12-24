package dev.rewind.core.ffmpeg;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Nivel 4 — integración FFmpeg real (M1.1/M1.5B IT): genera media sintética,
 * muxea .mkv con stack bt709/tv y valida duración + color tags con la propia
 * salida de ffmpeg. Se salta limpiamente cuando no hay ffmpeg (sandbox), y
 * corre de verdad en CI (job local-harness instala ffmpeg) vía REWA_FFMPEG_BIN
 * o el PATH.
 */
public final class FfmpegIntegrationTest implements Case {
    @Override
    public void run() throws Exception {
        Path ffmpeg = locate();
        if (ffmpeg == null) {
            Mini.isTrue(true, "integration skipped: no ffmpeg on this machine");
            return;
        }
        Path dir = Files.createTempDirectory("rewa-it");
        TestMediaGenerator.writeWavTone(dir.resolve("tone.wav"), 48_000, 2.0d, 1000.0d,
                0.0d, 2.0d);
        TestMediaGenerator.writePpmSequence(dir.resolve("imgs"), 64, 36, 60, 30);

        Path out = dir.resolve("out.mkv");
        List<String> cmd = new ArrayList<>(List.of(ffmpeg.toString(),
                "-y", "-hide_banner", "-loglevel", "info",
                "-framerate", "30", "-i", dir.resolve("imgs").resolve("img%04d.ppm").toString(),
                "-i", dir.resolve("tone.wav").toString(),
                "-c:v", "mpeg4", "-q:v", "5", "-c:a", "flac",
                "-colorspace", "bt709", "-color_primaries", "bt709",
                "-color_trc", "bt709", "-color_range", "tv",
                out.toString()));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String output = new String(p.getInputStream().readAllBytes());
        p.waitFor(60, java.util.concurrent.TimeUnit.SECONDS);
        Mini.isTrue(Files.exists(out) && Files.size(out) > 0, "mkv produced");

        Path probe = dir.resolve("probe.txt");
        new ProcessBuilder(List.of(ffmpeg.toString(), "-hide_banner", "-i", out.toString()))
                .redirectErrorStream(true).redirectOutput(probe.toFile()).start()
                .waitFor(30, java.util.concurrent.TimeUnit.SECONDS);
        String info = Files.readString(probe);
        Mini.contains(info, "bt709", "TC-F1-M5B-IT01: color tags bt709 present");
        Mini.contains(info, "tv", "color range tv present");
        Mini.contains(info, "Duration: 00:00:02", "duration ~2 s");
        Mini.isTrue(!output.isBlank(), "ffmpeg produced output log");
    }

    private static Path locate() {
        String env = System.getenv("REWA_FFMPEG_BIN");
        if (env != null && Files.exists(Path.of(env))) {
            return Path.of(env);
        }
        for (String dir : System.getenv("PATH") == null ? new String[0]
                : System.getenv("PATH").split(java.io.File.pathSeparator)) {
            for (String name : new String[]{"ffmpeg", "ffmpeg.exe"}) {
                Path p = Path.of(dir, name);
                if (Files.exists(p)) {
                    return p;
                }
            }
        }
        return null;
    }
}
