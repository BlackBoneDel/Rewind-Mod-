package dev.rewind.core.ffmpeg;

import java.util.List;
import java.util.Locale;

/**
 * Maps hwaccel preference + OS + renderer to a concrete encoder name, always
 * falling back to CPU when the capability probe is missing (TC-F1-M1-04, C42).
 *
 * LGPL channel: NVENC/AMF/QSV/VideoToolbox are hardware (bundled in ffmpeg),
 * CPU falls back to libopenh264 (LGPL). GPL channel additionally allows
 * libx264/libx265/libsvtav1. NEVER nonfree (fdk-aac).
 */
public final class HardwareEncoderMapper {

    public enum Os {
        WINDOWS,
        LINUX,
        MACOS
    }

    public enum GpuVendor {
        NVIDIA,
        AMD,
        INTEL,
        APPLE,
        UNKNOWN
    }

    public record Choice(String encoder, String hwAccelFlag, String reason) {
    }

    /** Video codec requested by the user. */
    public enum Codec {
        H264,
        H265,
        AV1,
        PRORES
    }

    /** Pick the best encoder for the environment; cpuFallback=true forces CPU. */
    public static Choice map(Os os, GpuVendor vendor, boolean nvidiaRuntimeAvailable,
                             boolean amdRuntimeAvailable, boolean intelQsvAvailable,
                             boolean macVideotoolboxAvailable, Codec codec,
                             boolean allowHardware, boolean gplChannel) {
        if (codec == Codec.PRORES) {
            return new Choice("prores_ks", "none", "ProRes is always CPU (mezzanine codec)");
        }
        String base = switch (codec) {
            case H264 -> "h264";
            case H265 -> "hevc";
            case AV1 -> "av1";
            default -> throw new IllegalStateException();
        };
        if (allowHardware) {
            if (os == Os.MACOS && vendor == GpuVendor.APPLE && macVideotoolboxAvailable) {
                String enc = codec == Codec.H264 ? "h264_videotoolbox" : "hevc_videotoolbox";
                return new Choice(enc, "videotoolbox", "Apple Silicon VideoToolbox");
            }
            if (vendor == GpuVendor.NVIDIA && nvidiaRuntimeAvailable) {
                String enc = codec == Codec.AV1 ? "av1_nvenc" : base + "_nvenc";
                return new Choice(enc, "cuda", "NVIDIA NVENC");
            }
            if (vendor == GpuVendor.AMD && amdRuntimeAvailable && os != Os.MACOS) {
                String enc = codec == Codec.AV1 ? "av1_amf" : base + "_amf";
                return new Choice(enc, "amf", "AMD AMF");
            }
            if (vendor == GpuVendor.INTEL && intelQsvAvailable && os != Os.MACOS) {
                String enc = codec == Codec.AV1 ? "av1_qsv" : base + "_qsv";
                return new Choice(enc, "qsv", "Intel QSV");
            }
        }
        // CPU fallback respecting license channel
        return switch (codec) {
            case H264 -> gplChannel
                    ? new Choice("libx264", "none", "CPU libx264 (GPLv3 channel)")
                    : new Choice("libopenh264", "none", "CPU libopenh264 (LGPL channel)");
            case H265 -> gplChannel
                    ? new Choice("libx265", "none", "CPU libx265 (GPLv3 channel)")
                    : new Choice("libopenh264", "none", "CPU libopenh264 (LGPL channel; no LGPL h265 encoder)");
            case AV1 -> new Choice("libsvtav1", "none", "CPU SVT-AV1 (LGPL/BSD)");
            case PRORES -> new Choice("prores_ks", "none", "ProRes");
        };
    }

    /** Vendor from GL_RENDERER / adapter strings (C09). */
    public static GpuVendor vendorFromRenderer(String renderer) {
        if (renderer == null) {
            return GpuVendor.UNKNOWN;
        }
        String r = renderer.toLowerCase(Locale.ROOT);
        if (r.contains("nvidia") || r.contains("geforce") || r.contains("quadro") || r.contains("rtx")
                || r.contains("gtx")) {
            return GpuVendor.NVIDIA;
        }
        if (r.contains("radeon") || r.contains("amd") || r.contains("rx ")) {
            return GpuVendor.AMD;
        }
        if (r.contains("intel") || r.contains("iris")) {
            return GpuVendor.INTEL;
        }
        if (r.contains("apple") || r.contains("m1") || r.contains("m2") || r.contains("m3")) {
            return GpuVendor.APPLE;
        }
        return GpuVendor.UNKNOWN;
    }

    /** Detect OS. */
    public static Os detectOs(String osName) {
        String s = (osName == null ? "" : osName.toLowerCase(Locale.ROOT));
        if (s.contains("win")) {
            return Os.WINDOWS;
        }
        if (s.contains("mac") || s.contains("darwin")) {
            return Os.MACOS;
        }
        return Os.LINUX;
    }

    /** Encoders allowed per channel; nonfree never appears. */
    public static List<String> allowedEncoders(boolean gplChannel) {
        return gplChannel
                ? List.of("libx264", "libx265", "libsvtav1", "h264_nvenc", "hevc_nvenc", "av1_nvenc",
                        "h264_amf", "h264_qsv", "h264_videotoolbox", "prores_ks")
                : List.of("libopenh264", "libsvtav1", "h264_nvenc", "hevc_nvenc", "av1_nvenc",
                        "h264_amf", "h264_qsv", "h264_videotoolbox", "prores_ks");
    }
}
