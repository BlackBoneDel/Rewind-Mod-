package dev.rewind.core.timeline;

import dev.rewind.core.config.RwEnums;
import dev.rewind.core.ffmpeg.HardwareEncoderMapper;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;

/** TC-F1-M5B-02 + TC-F3-M2-02/03: export job builds and filter escaping. */
public final class ExportAndFilterTest implements Case {
    @Override
    public void run() {
        // compositor spec
        TimelineCompositorSpec spec = new TimelineCompositorSpec(
                new TimelineCompositorSpec.Range(2_000_000L, 7_000_000L), // trim 2s..7s
                1920, 1080, 60.0d, RwEnums.Container.MP4, false,
                TimelineCompositorSpec.VerticalMode.BLUR_FILL,
                List.of(new TimelineCompositorSpec.Effect("fade", 0, 1_000_000,
                        List.of(0.5d), InterpolationMath.Curve.LINEAR)),
                true, true, 1.0d, 0.8d, RwEnums.ColorStandard.BT709_TV);
        Mini.eq(5_000_000L, spec.range().durationUs(), "trim duration 5 s");
        Mini.eq(1080, spec.outHeight(), "1080p");

        // geometry presets (Q63)
        Mini.eq(1920, TimelineCompositorSpec.presetGeometry("1080p")[0], "1080p preset");
        Mini.eq(2160, TimelineCompositorSpec.presetGeometry("4k")[1], "4k preset");
        Mini.eq(1080, TimelineCompositorSpec.presetGeometry("9:16")[0], "9:16 preset width 1080");
        Mini.eq(1920, TimelineCompositorSpec.presetGeometry("9:16")[1], "9:16 preset height 1920");
        Mini.eq(1920, TimelineCompositorSpec.presetGeometry("unknown")[0], "unknown -> 1080p");

        // export job: video + game + mic
        ExportJobBuilder.Job job = ExportJobBuilder.build(spec,
                List.of("/clips/proxy.mkv", "/clips/game.flac", "/clips/mic.flac"),
                HardwareEncoderMapper.Os.LINUX, HardwareEncoderMapper.GpuVendor.UNKNOWN,
                false, "ffmpeg", "/fonts/Inter.ttf", "/out/final.mp4");
        String argv = String.join(" ", job.argv());
        Mini.contains(argv, "-colorspace bt709", "TC-F1-M5B-02: bt709 export");
        Mini.contains(argv, "amix=inputs=2", "audio mix of 2 tracks");
        Mini.contains(argv, "fps=60", "fps normalization");
        Mini.contains(argv, "scale=1920:1080", "output scaling");
        Mini.contains(argv, "-protocol_whitelist file,pipe", "sanitizer enforced");
        Mini.eq(5.0d, job.durationSeconds(), "job duration 5 s");
        Mini.eqLong(300L, job.estimatedTotalFrames(), "300 frames at 60fps");

        // video-only export
        ExportJobBuilder.Job silent = ExportJobBuilder.build(spec,
                List.of("/clips/proxy.mkv"), HardwareEncoderMapper.Os.LINUX,
                HardwareEncoderMapper.GpuVendor.UNKNOWN, false, "ffmpeg", "", "/out/silent.mp4");
        Mini.contains(String.join(" ", silent.argv()), "-an", "no audio -> -an");

        Mini.throwsA(() -> ExportJobBuilder.build(spec, List.of(), HardwareEncoderMapper.Os.LINUX,
                        HardwareEncoderMapper.GpuVendor.UNKNOWN, false, "ffmpeg", "", "/x.mp4"),
                IllegalArgumentException.class, "no inputs rejected");
        Mini.throwsA(() -> ExportJobBuilder.build(spec, List.of("/x.mkv"), HardwareEncoderMapper.Os.LINUX,
                        HardwareEncoderMapper.GpuVendor.UNKNOWN, false, "ffmpeg", "", "  "),
                IllegalArgumentException.class, "blank output rejected");

        // crf presets (Q64)
        Mini.eq(28, ExportJobBuilder.crfForPreset(RwEnums.QualityPreset.FAST, 20), "FAST crf 28");
        Mini.eq(20, ExportJobBuilder.crfForPreset(RwEnums.QualityPreset.BALANCED, 20), "BALANCED crf 20");
        Mini.eq(16, ExportJobBuilder.crfForPreset(RwEnums.QualityPreset.ULTRA, 20), "ULTRA crf 16");
        Mini.eq(33, ExportJobBuilder.crfForPreset(RwEnums.QualityPreset.CUSTOM, 33), "CUSTOM honored");

        // ---- filter compiler escaping (TC-F3-M2-02) ----
        Mini.eq("C\\:/fonts/Inter.ttf", FfmpegFilterCompiler.escapePath("C:/fonts/Inter.ttf"),
                "Windows drive colon escaped");
        Mini.contains(FfmpegFilterCompiler.escapePath("/tmp/a'b"),
                "\\'", "quote escaped");
        Mini.contains(FfmpegFilterCompiler.escapePath("/tmp/ñandú.ttf"),
                "ñandú", "accents preserved");
        Mini.contains(FfmpegFilterCompiler.escapeText("Hola \"mundo\""),
                "\\\"", "text quote escaped");
        Mini.contains(FfmpegFilterCompiler.escapeText("50% off"), "\\%", "percent escaped");
        Mini.contains(FfmpegFilterCompiler.escapeText("a:b"), "\\:", "colon escaped");

        String dt = FfmpegFilterCompiler.drawTextFilter("¡Hola ñandú!",
                "C:/fonts/Inter.ttf", 48, 100, 200, 0, 2_000_000, "#FFAA00", 60.0d);
        Mini.contains(dt, "fontfile='C\\:/fonts/Inter.ttf'", "fontfile= used (no fontconfig, C33)");
        Mini.contains(dt, "¡Hola ñandú!", "accented text preserved");
        Mini.contains(dt, "between(t", "time window");
        Mini.contains(dt, "fontcolor=FFAA00", "color sanitized");
        Mini.eq("", FfmpegFilterCompiler.drawTextFilter("", "/f.ttf", 24, 0, 0, 0, 1, "#FFFFFF", 30),
                "empty text -> no filter");

        // blur box clamping (TC-F3-M2-03)
        TimelineCompositorSpec.Effect box = new TimelineCompositorSpec.Effect("blurbox", 0, 1_000_000,
                List.of(-50.0d, -50.0d, 9999.0d, 9999.0d, 10.0d), InterpolationMath.Curve.LINEAR);
        String blur = FfmpegFilterCompiler.blurBoxFilter(box, 1920, 1080);
        Mini.contains(blur, "boxblur", "blur applied");
        Mini.notContains(blur, "-50", "negative coords clamped");
        Mini.contains(blur, "1920:1080", "clamped to frame bounds");

        // vertical filters
        TimelineCompositorSpec vSpec = new TimelineCompositorSpec(
                new TimelineCompositorSpec.Range(0, 1_000_000), 1080, 1920, 30.0d,
                RwEnums.Container.MP4, true, TimelineCompositorSpec.VerticalMode.SMART_CROP,
                List.of(), true, true, 1, 1, RwEnums.ColorStandard.BT709_TV);
        String crop = FfmpegFilterCompiler.verticalFilter(vSpec, 1920, 1080);
        Mini.contains(crop, "crop=", "smart crop active");
        TimelineCompositorSpec vSpec2 = new TimelineCompositorSpec(
                new TimelineCompositorSpec.Range(0, 1_000_000), 1080, 1920, 30.0d,
                RwEnums.Container.MP4, true, TimelineCompositorSpec.VerticalMode.BLUR_FILL,
                List.of(), true, true, 1, 1, RwEnums.ColorStandard.BT709_TV);
        String fill = FfmpegFilterCompiler.verticalFilter(vSpec2, 1920, 1080);
        Mini.contains(fill, "boxblur=20", "blur fill background");
        Mini.contains(fill, "overlay=", "centered overlay");

        // export-only filters (C34)
        var exportOnly = FfmpegFilterCompiler.exportOnlyFilters(true, true, 120.0d);
        Mini.contains(exportOnly.get(0), "minterpolate", "motion interpolation");
        Mini.contains(exportOnly.get(1), "afftdn", "strong denoise");
        Mini.eq(0, FfmpegFilterCompiler.exportOnlyFilters(false, false, 60).size(), "none requested");

        // invalid spec rejected
        Mini.throwsA(() -> new TimelineCompositorSpec(new TimelineCompositorSpec.Range(5, 2),
                        100, 100, 30, RwEnums.Container.MP4, false, null, null, true, true, 1, 1, null),
                IllegalArgumentException.class, "inverted range rejected");
        Mini.throwsA(() -> new TimelineCompositorSpec(new TimelineCompositorSpec.Range(0, 1),
                        0, 100, 30, RwEnums.Container.MP4, false, null, null, true, true, 1, 1, null),
                IllegalArgumentException.class, "zero width rejected");
    }
}
