package dev.rewind.core.timeline;

import dev.rewind.core.memory.MemoryBudgets;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Background proxy parameters (C31, M1.5A): a lightweight re-encode the editor
 * scrubs against while the original stays untouched. Height depends on the
 * memory profile (360p LOW, 540p default), GOP is short (15) for fast random
 * access, and the preset is always an ultrafast-class encoder.
 */
public final class ProxySpec {

    public record Spec(int height, int gop, String speedPreset, String fileName) {
    }

    private ProxySpec() {
    }

    public static Spec forProfile(MemoryBudgets profile) {
        int height = profile == MemoryBudgets.LOW ? 360 : 540;
        return new Spec(height, 15, "ultrafast", "proxy_" + height + "p.mkv");
    }

    /** cache/proxy_540p.mkv inside the clip workspace. */
    public static Path proxyPath(Path clipDir, Spec spec) {
        return clipDir.resolve("cache").resolve(spec.fileName().toLowerCase(Locale.ROOT));
    }

    /** Exact frame index for a timestamp at the proxy's own fps (24 for scrubbing). */
    public static long frameForTimestampUs(long timestampUs, double proxyFps) {
        if (proxyFps <= 0) {
            return 0;
        }
        return Math.max(0, Math.round(timestampUs / 1_000_000.0d * proxyFps));
    }
}
