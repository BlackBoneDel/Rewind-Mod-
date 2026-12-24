package dev.rewind.core.ffmpeg;

import java.util.Locale;

/**
 * Tracks real export progress from `-progress pipe:1` (C11, C12, C15, TC-F1-M1-02).
 *
 * Rules:
 *  - parse ONLY `out_time_us` (the historical `out_time_ms` is wrong by 1000x
 *    in many FFmpeg builds and is ignored on purpose);
 *  - retain the last valid value when `N/A` appears (never move backwards);
 *  - progress is capped to 99.9% until the process exits with code 0;
 *  - audio-only renders (no frame=/fps= lines) work identically.
 */
public final class ProgressStateTracker {

    private final long totalDurationUs;
    private long lastValidOutTimeUs = -1;
    private long framesSeen = -1;
    private double fpsSeen = -1;
    private boolean finished;
    private boolean failed;
    private String lastStderrLine = "";

    public ProgressStateTracker(long totalDurationUs) {
        this.totalDurationUs = Math.max(1L, totalDurationUs);
    }

    /** Feed one line of stdout from `-progress pipe:1`. */
    public void onProgressLine(String line) {
        if (line == null) {
            return;
        }
        String t = line.trim();
        if (t.isEmpty() || t.startsWith("#")) {
            return;
        }
        int eq = t.indexOf('=');
        if (eq <= 0) {
            return;
        }
        String key = t.substring(0, eq).trim();
        String value = t.substring(eq + 1).trim();
        switch (key) {
            case "out_time_us" -> parseTime(value);
            case "out_time" -> {
                // HH:MM:SS.micro format fallback when out_time_us is absent
                if (lastValidOutTimeUs < 0) {
                    long parsed = parseHms(value);
                    if (parsed >= 0) {
                        lastValidOutTimeUs = parsed;
                    }
                }
            }
            case "frame" -> {
                try {
                    framesSeen = Long.parseLong(value);
                } catch (NumberFormatException ignored) {
                    // N/A or missing in audio-only renders
                }
            }
            case "fps" -> {
                try {
                    fpsSeen = Double.parseDouble(value);
                } catch (NumberFormatException ignored) {
                    // N/A
                }
            }
            case "progress" -> {
                if ("end".equalsIgnoreCase(value)) {
                    finished = true;
                }
            }
            default -> {
                // speed=, bitrate= etc. intentionally ignored
            }
        }
    }

    private void parseTime(String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        String v = value.toLowerCase(Locale.ROOT);
        if (v.equals("n/a") || v.equals("na") || v.equals("-")) {
            return; // retain last valid value
        }
        try {
            long us = Long.parseLong(v);
            if (us >= 0) {
                // never move backwards
                lastValidOutTimeUs = Math.max(lastValidOutTimeUs, us);
            }
        } catch (NumberFormatException ignored) {
            // retain last valid value
        }
    }

    private long parseHms(String value) {
        if (value == null || value.isBlank()) {
            return -1;
        }
        try {
            String[] parts = value.split(":");
            if (parts.length != 3) {
                return -1;
            }
            long h = Long.parseLong(parts[0].trim());
            long m = Long.parseLong(parts[1].trim());
            double s = Double.parseDouble(parts[2].trim());
            long us = ((h * 3600L + m * 60L) * 1_000_000L) + (long) (s * 1_000_000L);
            return Math.max(0, us);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** Attach the most recent stderr line for diagnostics (never parsed for %). */
    public void onStderrLine(String line) {
        if (line != null) {
            this.lastStderrLine = line;
        }
    }

    public String lastStderrLine() {
        return lastStderrLine;
    }

    public void markFailed() {
        this.failed = true;
    }

    /** Process exited successfully: allow 100%. */
    public void markExitedOk() {
        this.finished = true;
    }

    /** Current progress in [0, 99.9] until exit==0, then exactly 100. */
    public double percent() {
        if (failed) {
            return 0.0d;
        }
        if (finished) {
            return 100.0d;
        }
        double pct = lastValidOutTimeUs <= 0 ? 0.0d
                : (lastValidOutTimeUs / (double) totalDurationUs) * 100.0d;
        return Math.min(99.9d, Math.max(0.0d, pct));
    }

    public long outTimeUs() {
        return lastValidOutTimeUs;
    }

    public long framesSeen() {
        return framesSeen;
    }

    public double fpsSeen() {
        return fpsSeen;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isFailed() {
        return failed;
    }

    /** Estimated remaining seconds from observed fps ( -1 when unknown ). */
    public long etaSeconds(long totalFrames) {
        if (fpsSeen <= 0 || totalFrames <= 0 || failed) {
            return -1;
        }
        double remainingFrames = Math.max(0, totalFrames - Math.max(0, framesSeen));
        return (long) (remainingFrames / fpsSeen);
    }
}
