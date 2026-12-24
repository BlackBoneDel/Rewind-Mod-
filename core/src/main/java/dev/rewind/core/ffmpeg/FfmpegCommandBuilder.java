package dev.rewind.core.ffmpeg;

import dev.rewind.core.config.ConfigSanitizer;
import dev.rewind.core.config.RwEnums;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds every FFmpeg command line RewindAnything launches (M1.1, C44).
 *
 * Hard guarantees (INV-05 / V4-04):
 *  - `-protocol_whitelist file,pipe` is always appended last (libcurl-safe);
 *  - BT.709 range tv color flags on every encode (TC-F1-M1-03);
 *  - no `-vf vflip` anywhere (vflip happens in GPU blit, C06);
 *  - raw capture accepts nv12 or rgba/bgra from pipe:0.
 */
public final class FfmpegCommandBuilder {

    public static final String[] COLOR_FLAGS_TV = {
            "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-color_range", "tv"
    };

    private FfmpegCommandBuilder() {
    }

    /** Raw pixel format coming from the capture pipeline. */
    public enum RawFormat {
        NV12("nv12", 1.5d),
        RGBA("rgba", 4.0d),
        BGRA("bgra", 4.0d);

        public final String pixFmt;
        public final double bytesPerPixelEquivalent;

        RawFormat(String pixFmt, double factor) {
            this.pixFmt = pixFmt;
            this.bytesPerPixelEquivalent = factor;
        }

        public static RawFormat of(String name) {
            return switch (name.toLowerCase(Locale.ROOT)) {
                case "nv12" -> NV12;
                case "rgba" -> RGBA;
                case "bgra" -> BGRA;
                default -> throw new IllegalArgumentException("unknown raw format " + name);
            };
        }
    }

    /** Capture command: raw frames on stdin into a resilient Matroska live file. */
    public static List<String> buildCaptureCommand(String ffmpegBin, String outputMkv, int width, int height,
                                                   double fps, RawFormat raw, String videoCodec,
                                                   List<String> audioInputArgs) {
        List<String> argv = new ArrayList<>();
        argv.add(ffmpegBin);
        argv.add("-hide_banner");
        argv.add("-nostats");
        argv.add("-loglevel");
        argv.add("error");
        // stdin: rawvideo
        argv.add("-f");
        argv.add("rawvideo");
        argv.add("-pix_fmt");
        argv.add(raw.pixFmt);
        argv.add("-s");
        argv.add(width + "x" + height);
        argv.add("-r");
        argv.add(Double.toString(fps));
        argv.add("-i");
        argv.add("pipe:0");
        argv.addAll(audioInputArgs);
        argv.add("-c:v");
        argv.add(videoCodec);
        argv.add("-pix_fmt");
        argv.add("yuv420p");
        argv.addAll(List.of(COLOR_FLAGS_TV));
        argv.add("-f");
        argv.add("matroska");
        argv.add(outputMkv);
        // forced safety flags must be last
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        return List.copyOf(argv);
    }

    /** Instant remux of a live .mkv into .mp4 with faststart (stream copy). */
    public static List<String> buildRemuxCommand(String ffmpegBin, String inputMkv, String outputMp4) {
        List<String> argv = new ArrayList<>();
        argv.add(ffmpegBin);
        argv.add("-hide_banner");
        argv.add("-nostats");
        argv.add("-loglevel");
        argv.add("error");
        argv.add("-i");
        argv.add(inputMkv);
        argv.add("-c");
        argv.add("copy");
        argv.add("-movflags");
        argv.add("+faststart");
        argv.add(outputMp4);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        return List.copyOf(argv);
    }

    /**
     * Export command for a timeline render (M1.5B / M4.2): trim + optional
     * filter_complex from the compositor, BT.709, container-appropriate muxer.
     */
    public static List<String> buildExportCommand(String ffmpegBin, List<String> inputs,
                                                  List<String> filterComplex,
                                                  String videoEncoder, int crfOrCq,
                                                  List<String> audioMapsAndCodecs,
                                                  String outputPath,
                                                  RwEnums.Container container,
                                                  boolean twoPassLog) {
        List<String> argv = new ArrayList<>();
        argv.add(ffmpegBin);
        argv.add("-hide_banner");
        argv.add("-nostats");
        if (twoPassLog) {
            argv.add("-y"); // two-pass internal overwrite of the null log; user "custom args" cannot add -y
        }
        for (String in : inputs) {
            argv.add("-i");
            argv.add(in);
        }
        if (filterComplex != null && !filterComplex.isEmpty()) {
            argv.add("-filter_complex");
            argv.add(String.join(";", filterComplex));
        }
        argv.add("-c:v");
        argv.add(videoEncoder);
        argv.add("-crf");
        argv.add(Integer.toString(crfOrCq));
        argv.addAll(List.of(COLOR_FLAGS_TV));
        argv.addAll(audioMapsAndCodecs);
        argv.addAll(muxerArgs(container));
        argv.add(outputPath);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        return List.copyOf(argv);
    }

    /** Container-appropriate muxer arguments. */
    public static List<String> muxerArgs(RwEnums.Container container) {
        return switch (container) {
            case MP4 -> List.of("-f", "mp4");
            case MKV -> List.of("-f", "matroska");
            case WEBM -> List.of("-f", "webm");
            case MOV -> List.of("-f", "mov");
            case GIF -> List.of("-f", "gif");
            case PNG_SEQ -> List.of("-f", "image2");
        };
    }

    /**
     * Shadow Rewind segmenting command (M2.1): autonomous .mkv segments aligned
     * to IDR keyframes, 100% concatenable with `-f concat -c copy` (no init.mp4).
     */
    public static List<String> buildShadowSegmentCommand(String ffmpegBin, String outputDirPattern,
                                                         double fps, double segmentSeconds,
                                                         String videoCodec, List<String> audioInputArgs) {
        int g = Math.max(1, (int) Math.round(fps * segmentSeconds));
        List<String> argv = new ArrayList<>();
        argv.add(ffmpegBin);
        argv.add("-hide_banner");
        argv.add("-nostats");
        argv.add("-loglevel");
        argv.add("error");
        argv.add("-f");
        argv.add("rawvideo");
        argv.add("-pix_fmt");
        argv.add("nv12");
        argv.add("-i");
        argv.add("pipe:0");
        argv.addAll(audioInputArgs);
        argv.add("-c:v");
        argv.add(videoCodec);
        argv.add("-g");
        argv.add(Integer.toString(g));
        argv.add("-keyint_min");
        argv.add(Integer.toString(g));
        argv.add("-sc_threshold");
        argv.add("0");
        argv.add("-pix_fmt");
        argv.add("yuv420p");
        argv.addAll(List.of(COLOR_FLAGS_TV));
        argv.add("-f");
        argv.add("segment");
        argv.add("-segment_time");
        argv.add(Double.toString(segmentSeconds));
        argv.add("-segment_format");
        argv.add("matroska");
        argv.add("-reset_timestamps");
        argv.add("1");
        argv.add("-break_non_keyframes");
        argv.add("0");
        argv.add(outputDirPattern);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        return List.copyOf(argv);
    }

    /** Concat list command (segments -> single file, stream copy). */
    public static List<String> buildConcatCommand(String ffmpegBin, String concatListPath, String outputPath) {
        List<String> argv = new ArrayList<>();
        argv.add(ffmpegBin);
        argv.add("-hide_banner");
        argv.add("-nostats");
        argv.add("-loglevel");
        argv.add("error");
        argv.add("-f");
        argv.add("concat");
        argv.add("-safe");
        argv.add("0");
        argv.add("-i");
        argv.add(concatListPath);
        argv.add("-c");
        argv.add("copy");
        argv.add(outputPath);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST);
        argv.add(ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        return List.copyOf(argv);
    }

    /** Two-pass GIF (palettegen/paletteuse). */
    public static List<String> buildGifCommands(String ffmpegBin, String input,
                                                String palettePath, String outputGif) {
        List<String> pass1 = new ArrayList<>();
        pass1.add(ffmpegBin);
        pass1.add("-hide_banner");
        pass1.add("-nostats");
        pass1.add("-i");
        pass1.add(input);
        pass1.add("-vf");
        pass1.add("palettegen=max_colors=256");
        pass1.add("-y");
        pass1.add(palettePath);
        pass1.add(ConfigSanitizer.PROTOCOL_WHITELIST);
        pass1.add(ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        List<String> pass2 = new ArrayList<>();
        pass2.add(ffmpegBin);
        pass2.add("-hide_banner");
        pass2.add("-nostats");
        pass2.add("-i");
        pass2.add(input);
        pass2.add("-i");
        pass2.add(palettePath);
        pass2.add("-lavfi");
        pass2.add("paletteuse=dither=sierra2_4a");
        pass2.add(outputGif);
        pass2.add(ConfigSanitizer.PROTOCOL_WHITELIST);
        pass2.add(ConfigSanitizer.PROTOCOL_WHITELIST_VALUE);
        return List.copyOf(pass1);
    }

    /** Validate a computed argv against the sanitizer (defense in depth). */
    public static boolean isSafeArgv(List<String> argv) {
        return ConfigSanitizer.isArgvSafe(argv);
    }
}
