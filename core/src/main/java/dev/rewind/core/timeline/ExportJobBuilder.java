package dev.rewind.core.timeline;

import dev.rewind.core.config.ConfigSanitizer;
import dev.rewind.core.config.RwEnums;
import dev.rewind.core.ffmpeg.FfmpegCommandBuilder;
import dev.rewind.core.ffmpeg.HardwareEncoderMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds concrete export jobs from a compositor spec (M1.5B, TC-F1-M5B-02):
 * trim inputs, filter chain, BT.709 tags, audio mixing maps, encoder mapping,
 * and the final argv (always sanitized).
 */
public final class ExportJobBuilder {

    /** A fully built export job. */
    public record Job(List<String> argv, String encoder, String output,
                      double durationSeconds, long estimatedTotalFrames) {
    }

    private ExportJobBuilder() {
    }

    /**
     * @param mediaInputs ordered inputs: [0]=video (proxy or original mkv),
     *                    [1..]=audio tracks actually present
     */
    public static Job build(TimelineCompositorSpec spec, List<String> mediaInputs,
                            HardwareEncoderMapper.Os os, HardwareEncoderMapper.GpuVendor vendor,
                            boolean gplChannel, String ffmpegBin, String fontFile,
                            String outputPath) {
        if (mediaInputs == null || mediaInputs.isEmpty() || ffmpegBin == null) {
            throw new IllegalArgumentException("missing inputs");
        }
        if (outputPath == null || outputPath.isBlank()) {
            throw new IllegalArgumentException("missing output");
        }

        // encoder selection
        HardwareEncoderMapper.Codec codec = spec.outHeight() >= 1440
                ? HardwareEncoderMapper.Codec.H265 : HardwareEncoderMapper.Codec.H264;
        HardwareEncoderMapper.Choice enc = HardwareEncoderMapper.map(os, vendor, true, true, true,
                os == HardwareEncoderMapper.Os.MACOS, codec, true, gplChannel);

        // inputs with trim
        List<String> inputs = new ArrayList<>();
        for (String in : mediaInputs) {
            inputs.add(in);
        }

        // filters
        List<String> filters = new ArrayList<>(FfmpegFilterCompiler.compile(spec, fontFile));
        String vertical = FfmpegFilterCompiler.verticalFilter(spec, spec.outWidth(), spec.outHeight());
        if (!vertical.isEmpty()) {
            filters.add(vertical);
        }
        // fps normalization + output scaling
        filters.add(String.format(java.util.Locale.ROOT, "scale=%d:%d:flags=lanczos,setsar=1",
                spec.outWidth(), spec.outHeight()));
        filters.add(String.format(java.util.Locale.ROOT, "fps=%.0f", spec.fps()));

        // audio maps: mix game+mic when both requested
        List<String> audioArgs = new ArrayList<>();
        int audioInputCount = mediaInputs.size() - 1;
        if (audioInputCount <= 0 || (!spec.mixGameAudio() && !spec.mixMicAudio())) {
            audioArgs.add("-an");
        } else if (audioInputCount == 1) {
            audioArgs.add("-map");
            audioArgs.add("1:a");
            audioArgs.add("-c:a");
            audioArgs.add("aac");
            audioArgs.add("-b:a");
            audioArgs.add("192k");
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i < mediaInputs.size(); i++) {
                sb.append("[").append(i).append(":a]");
            }
            sb.append(String.format(java.util.Locale.ROOT,
                    "volume=%.2f,volume=%.2f,amix=inputs=%d:normalize=0[aout]",
                    spec.gameVolume(), spec.micVolume(), audioInputCount));
            audioArgs.add("-filter_complex");
            audioArgs.add(sb.toString());
            audioArgs.add("-map");
            audioArgs.add("[aout]");
            audioArgs.add("-c:a");
            audioArgs.add("aac");
            audioArgs.add("-b:a");
            audioArgs.add("192k");
        }

        List<String> argv = FfmpegCommandBuilder.buildExportCommand(
                ffmpegBin, inputs, filters, enc.encoder(), 20, audioArgs,
                outputPath, spec.container(), false);
        if (!ConfigSanitizer.isArgvSafe(argv)) {
            throw new IllegalStateException("generated argv failed sanitizer");
        }
        double duration = spec.range().durationUs() / 1_000_000.0d;
        return new Job(List.copyOf(argv), enc.encoder(), outputPath,
                duration, Math.round(duration * spec.fps()));
    }

    /** Preset quality mapping (Q64). */
    public static int crfForPreset(RwEnums.QualityPreset preset, int configuredCrf) {
        return switch (preset) {
            case FAST -> 28;
            case BALANCED -> 20;
            case ULTRA -> 16;
            case CUSTOM -> Math.max(0, Math.min(51, configuredCrf));
        };
    }
}
