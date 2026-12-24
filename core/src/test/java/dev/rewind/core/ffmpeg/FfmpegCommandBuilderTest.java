package dev.rewind.core.ffmpeg;

import dev.rewind.core.config.ConfigSanitizer;
import dev.rewind.core.config.RwEnums;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;

/** TC-F1-M1-03: whitelist always present, bt709 flags, no -vf vflip, mkv->mp4 remux. */
public final class FfmpegCommandBuilderTest implements Case {
    @Override
    public void run() {
        // capture command
        List<String> cap = FfmpegCommandBuilder.buildCaptureCommand(
                "ffmpeg", "/out/live.mkv", 1920, 1080, 60.0d, FfmpegCommandBuilder.RawFormat.NV12,
                "libopenh264", List.of("-an"));
        Mini.isTrue(ConfigSanitizer.isArgvSafe(cap), "capture argv passes sanitizer");
        Mini.contains(String.join(" ", cap), "-protocol_whitelist file,pipe", "whitelist present");
        Mini.contains(String.join(" ", cap), "-colorspace bt709", "bt709 colorspace");
        Mini.contains(String.join(" ", cap), "-color_range tv", "tv range");
        Mini.notContains(String.join(" ", cap), "-vf", "no -vf (GPU vflip only, C06)");
        Mini.notContains(String.join(" ", cap), "vflip", "no vflip anywhere");
        Mini.contains(String.join(" ", cap), "-pix_fmt nv12", "nv12 raw input");
        Mini.contains(String.join(" ", cap), "-s 1920x1080", "frame size");
        Mini.contains(String.join(" ", cap), "-f matroska", "live capture in Matroska (C14)");
        Mini.contains(String.join(" ", cap), "pipe:0", "frames from stdin");

        // RGBA path
        List<String> capRgba = FfmpegCommandBuilder.buildCaptureCommand(
                "ffmpeg", "/out/live.mkv", 1920, 1080, 60.0d, FfmpegCommandBuilder.RawFormat.RGBA,
                "libopenh264", List.of());
        Mini.contains(String.join(" ", capRgba), "-pix_fmt rgba", "rgba fallback input");

        // remux
        List<String> remux = FfmpegCommandBuilder.buildRemuxCommand("ffmpeg", "/out/live.mkv", "/out/live.mp4");
        Mini.isTrue(ConfigSanitizer.isArgvSafe(remux), "remux argv passes sanitizer");
        Mini.contains(String.join(" ", remux), "-c copy", "stream copy remux");
        Mini.contains(String.join(" ", remux), "+faststart", "faststart for web players");

        // export command with audio mix
        List<String> export = FfmpegCommandBuilder.buildExportCommand(
                "ffmpeg", List.of("proxy.mkv", "game.flac", "mic.flac"),
                List.of("scale=1920:1080"), "h264_nvenc", 20,
                List.of("-map", "[aout]", "-c:a", "aac"),
                "/out/final.mp4", RwEnums.Container.MP4, false);
        Mini.isTrue(ConfigSanitizer.isArgvSafe(export), "export argv passes sanitizer");
        Mini.contains(String.join(" ", export), "-colorspace bt709", "export bt709");

        // shadow segment command (M2.1): autonomous, concatenable
        List<String> seg = FfmpegCommandBuilder.buildShadowSegmentCommand(
                "ffmpeg", "/ring/seg_%06d.mkv", 60.0d, 2.0d, "libopenh264", List.of("-an"));
        String s = String.join(" ", seg);
        Mini.contains(s, "-g 120", "GOP = fps*segment (60*2)");
        Mini.contains(s, "-keyint_min 120", "keyint_min aligned");
        Mini.contains(s, "-sc_threshold 0", "no scene-cut keys");
        Mini.contains(s, "-segment_format matroska", "autonomous mkv segments (no init.mp4)");
        Mini.contains(s, "-reset_timestamps 1", "reset timestamps");
        Mini.contains(s, "-break_non_keyframes 0", "aligned to keyframes");
        Mini.isTrue(ConfigSanitizer.isArgvSafe(seg), "segment argv passes sanitizer");

        // concat
        List<String> concat = FfmpegCommandBuilder.buildConcatCommand("ffmpeg", "/ring/list.txt", "/out/clip.mp4");
        Mini.contains(String.join(" ", concat), "-f concat", "concat demuxer");
        Mini.contains(String.join(" ", concat), "-safe 0", "concat safe 0");
        Mini.isTrue(ConfigSanitizer.isArgvSafe(concat), "concat argv passes sanitizer");

        // muxers
        Mini.contains(String.join(" ", FfmpegCommandBuilder.muxerArgs(RwEnums.Container.MP4)), "mp4", "mp4 mux");
        Mini.contains(String.join(" ", FfmpegCommandBuilder.muxerArgs(RwEnums.Container.MKV)), "matroska", "mkv mux");
        Mini.contains(String.join(" ", FfmpegCommandBuilder.muxerArgs(RwEnums.Container.WEBM)), "webm", "webm mux");
        Mini.contains(String.join(" ", FfmpegCommandBuilder.muxerArgs(RwEnums.Container.GIF)), "gif", "gif mux");

        // raw format math
        Mini.near(1.5d, FfmpegCommandBuilder.RawFormat.NV12.bytesPerPixelEquivalent, 0.001d, "nv12 = 1.5 B/px");
        Mini.near(4.0d, FfmpegCommandBuilder.RawFormat.RGBA.bytesPerPixelEquivalent, 0.001d, "rgba = 4 B/px");
        Mini.eq(FfmpegCommandBuilder.RawFormat.NV12, FfmpegCommandBuilder.RawFormat.of("NV12"), "of() nv12");
        Mini.throwsA(() -> FfmpegCommandBuilder.RawFormat.of("yuv420"),
                IllegalArgumentException.class, "unknown raw format rejected");
    }
}
