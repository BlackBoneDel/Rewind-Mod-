package dev.rewind.core.diagnostics;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the anonymized diagnostic bundle shown in the Safe Mode screen and
 * attached to bug reports (M0.3, TC-F0-M3-05): GPU, memory profile, Safe Mode,
 * OS/Flatpak, FFmpeg channel and the last 100 structured events — never raw
 * paths, IPs, usernames or server addresses.
 */
public final class DiagnosticBundleBuilder {

    /** Input snapshot (already non-identifying fields). */
    public record EnvironmentInfo(String osKind, String gpuRenderer, String memoryProfile,
                                  boolean safeMode, String ffmpegChannel, String modVersion,
                                  boolean vulkanModActive) {
    }

    private final EnvironmentInfo env;
    private final RewindLogger logger;
    private final List<String> modFindings = new ArrayList<>();

    public DiagnosticBundleBuilder(EnvironmentInfo env, RewindLogger logger) {
        this.env = env;
        this.logger = logger;
    }

    public void addFinding(String line) {
        if (line != null) {
            modFindings.add(RewindLogger.anonymize(line));
        }
    }

    /** Build the final anonymized text bundle. */
    public String build() {
        StringBuilder sb = new StringBuilder();
        sb.append("RewindAnything Diagnostic Bundle\n");
        sb.append("===============================\n");
        sb.append("os: ").append(env.osKind()).append('\n');
        sb.append("gpu: ").append(RewindLogger.anonymize(env.gpuRenderer())).append('\n');
        sb.append("memoryProfile: ").append(env.memoryProfile()).append('\n');
        sb.append("safeMode: ").append(env.safeMode()).append('\n');
        sb.append("ffmpegChannel: ").append(env.ffmpegChannel()).append('\n');
        sb.append("vulkanModActive: ").append(env.vulkanModActive()).append('\n');
        sb.append("modVersion: ").append(env.modVersion()).append('\n');
        if (!modFindings.isEmpty()) {
            sb.append("mods:\n");
            for (String f : modFindings) {
                sb.append("  - ").append(f).append('\n');
            }
        }
        sb.append("recentEvents:\n");
        for (RewindLogger.Event e : logger.recentEvents()) {
            sb.append("  [").append(e.level()).append("][").append(e.category()).append("] ")
                    .append(e.message()).append('\n');
        }
        sb.append("suppressedEvents: ").append(logger.suppressedCount()).append('\n');
        return sb.toString();
    }

    /** Guard: bundle must never contain an IP or windows-style path. */
    public static boolean isClean(String bundle) {
        if (bundle == null) {
            return false;
        }
        return !RewindLogger.containsIpv4(bundle)
                && !bundle.contains("C:\\");
    }
}
