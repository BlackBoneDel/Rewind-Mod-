package dev.rewind.core.ffmpeg;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Runs the real micro-probes of the located FFmpeg binary (C09):
 *  - `-encoders` / `-hwaccels` parsing;
 *  - a 3-frame micro smoke test of the chosen hardware encoder.
 * The class is synchronous and must NEVER run on the render thread (INV-06).
 */
public final class FfmpegCapabilityProbe {

    /** Test seam: runs a process, returns stdout. */
    public interface Runner {
        String run(java.util.List<String> argv, long timeoutMs) throws IOException;
    }

    private final Runner runner;

    public FfmpegCapabilityProbe(Runner runner) {
        this.runner = runner;
    }

    public GpuEncoderMatcher.Capabilities probe(String ffmpegBin) {
        try {
            String encoders = runner.run(java.util.List.of(ffmpegBin, "-hide_banner", "-encoders"), 15_000);
            String hwaccels = runner.run(java.util.List.of(ffmpegBin, "-hide_banner", "-hwaccels"), 15_000);
            return new GpuEncoderMatcher.Capabilities(
                    GpuEncoderMatcher.parseEncoders(encoders),
                    GpuEncoderMatcher.parseHwaccels(hwaccels));
        } catch (IOException | RuntimeException e) {
            return new GpuEncoderMatcher.Capabilities(java.util.List.of(), java.util.List.of());
        }
    }

    /**
     * 3-frame smoke test: encode raw NV12 64x64 frames to a null sink.
     * Returns true only when the process exits 0.
     */
    public boolean smokeTestEncoder(String ffmpegBin, String encoder) {
        java.util.List<String> argv = java.util.List.of(
                ffmpegBin, "-hide_banner", "-nostats", "-loglevel", "error",
                "-f", "rawvideo", "-pix_fmt", "nv12", "-s", "64x64", "-r", "30",
                "-i", "pipe:0", "-c:v", encoder, "-f", "null", "-");
        try {
            Process p = new ProcessBuilder(argv).start();
            // feed 3 frames of zeroed NV12 data
            byte[] frame = new byte[64 * 64 * 3 / 2];
            try (var out = p.getOutputStream()) {
                out.write(frame);
                out.write(frame);
                out.write(frame);
                out.flush();
            }
            byte[] err = p.getErrorStream().readAllBytes();
            boolean exited = p.waitFor(20, TimeUnit.SECONDS);
            if (!exited) {
                p.destroyForcibly();
                return false;
            }
            if (p.exitValue() != 0) {
                String msg = new String(err, StandardCharsets.UTF_8);
                System.getLogger("rewindanything").log(System.Logger.Level.DEBUG,
                        "encoder smoke probe failed: {0}", msg);
                return false;
            }
            return true;
        } catch (IOException | InterruptedException | RuntimeException e) {
            return false;
        }
    }
}
