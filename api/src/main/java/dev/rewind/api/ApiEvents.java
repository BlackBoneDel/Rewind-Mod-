package dev.rewind.api;

/** Public event payloads (M4.4). All timestamps are recording-timeline microseconds or wall ms as noted. */
public final class ApiEvents {

    private ApiEvents() {
    }

    public record RecordingStartedEvent(long wallClockMs, String mode, double fps,
                                        int width, int height) {
    }

    public record RecordingStoppedEvent(long wallClockMs, double durationSeconds,
                                        String outputDir, boolean recovered) {
    }

    public record ShadowClipSavedEvent(long wallClockMs, String clipPath,
                                       double bufferSeconds, int segmentCount) {
    }

    public record MarkerAddedEvent(long timelineUs, String label, String source) {
    }

    public record ExportFinishedEvent(long wallClockMs, String outputPath, String container,
                                      double durationSeconds, boolean success, String error) {
    }
}
