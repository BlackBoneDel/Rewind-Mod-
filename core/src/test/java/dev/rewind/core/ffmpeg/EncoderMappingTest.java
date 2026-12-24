package dev.rewind.core.ffmpeg;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F1-M1-04: OS/vendor mapping, Optimus guard, CPU fallback on probe failure. */
public final class EncoderMappingTest implements Case {
    @Override
    public void run() {
        HardwareEncoderMapper.Os win = HardwareEncoderMapper.Os.WINDOWS;
        HardwareEncoderMapper.Os mac = HardwareEncoderMapper.Os.MACOS;
        HardwareEncoderMapper.Os linux = HardwareEncoderMapper.Os.LINUX;

        // macOS ARM64 -> VideoToolbox
        HardwareEncoderMapper.Choice vt = HardwareEncoderMapper.map(mac, HardwareEncoderMapper.GpuVendor.APPLE,
                false, false, false, true, HardwareEncoderMapper.Codec.H264, true, false);
        Mini.eq("h264_videotoolbox", vt.encoder(), "macOS ARM64 -> h264_videotoolbox");

        // NVIDIA -> NVENC
        HardwareEncoderMapper.Choice nv = HardwareEncoderMapper.map(win, HardwareEncoderMapper.GpuVendor.NVIDIA,
                true, false, false, false, HardwareEncoderMapper.Codec.H264, true, false);
        Mini.eq("h264_nvenc", nv.encoder(), "NVIDIA -> h264_nvenc");

        // Intel iGPU without QSV runtime -> CPU openh264 (LGPL)
        HardwareEncoderMapper.Choice igpu = HardwareEncoderMapper.map(win, HardwareEncoderMapper.GpuVendor.INTEL,
                false, false, false, false, HardwareEncoderMapper.Codec.H264, true, false);
        Mini.eq("libopenh264", igpu.encoder(), "Intel w/o QSV -> libopenh264 (LGPL)");

        // AMD -> AMF on Windows
        HardwareEncoderMapper.Choice amf = HardwareEncoderMapper.map(win, HardwareEncoderMapper.GpuVendor.AMD,
                false, true, false, false, HardwareEncoderMapper.Codec.H264, true, false);
        Mini.eq("h264_amf", amf.encoder(), "AMD -> h264_amf");

        // ProRes always CPU
        HardwareEncoderMapper.Choice prores = HardwareEncoderMapper.map(win, HardwareEncoderMapper.GpuVendor.NVIDIA,
                true, true, true, true, HardwareEncoderMapper.Codec.PRORES, true, true);
        Mini.eq("prores_ks", prores.encoder(), "ProRes is CPU");

        // AV1 via NVENC
        HardwareEncoderMapper.Choice av1 = HardwareEncoderMapper.map(win, HardwareEncoderMapper.GpuVendor.NVIDIA,
                true, false, false, false, HardwareEncoderMapper.Codec.AV1, true, false);
        Mini.eq("av1_nvenc", av1.encoder(), "AV1 -> av1_nvenc");

        // license channel split on CPU fallback
        HardwareEncoderMapper.Choice cpuGpl = HardwareEncoderMapper.map(linux, HardwareEncoderMapper.GpuVendor.UNKNOWN,
                false, false, false, false, HardwareEncoderMapper.Codec.H265, false, true);
        Mini.eq("libx265", cpuGpl.encoder(), "GPL channel CPU h265");
        HardwareEncoderMapper.Choice cpuLgpl = HardwareEncoderMapper.map(linux, HardwareEncoderMapper.GpuVendor.UNKNOWN,
                false, false, false, false, HardwareEncoderMapper.Codec.H265, false, false);
        Mini.eq("libopenh264", cpuLgpl.encoder(), "LGPL channel has no h265 -> openh264 fallback");

        // vendor detection from GL_RENDERER strings (C09)
        Mini.eq(HardwareEncoderMapper.GpuVendor.NVIDIA,
                HardwareEncoderMapper.vendorFromRenderer("NVIDIA GeForce RTX 4080/PCIe"), "geforce vendor");
        Mini.eq(HardwareEncoderMapper.GpuVendor.AMD,
                HardwareEncoderMapper.vendorFromRenderer("AMD Radeon RX 7900 XT"), "radeon vendor");
        Mini.eq(HardwareEncoderMapper.GpuVendor.INTEL,
                HardwareEncoderMapper.vendorFromRenderer("Intel(R) Iris(R) Xe Graphics"), "intel vendor");
        Mini.eq(HardwareEncoderMapper.GpuVendor.APPLE,
                HardwareEncoderMapper.vendorFromRenderer("Apple M3 Max"), "apple vendor");
        Mini.eq(HardwareEncoderMapper.GpuVendor.UNKNOWN, HardwareEncoderMapper.vendorFromRenderer(null),
                "null renderer");
        Mini.eq(HardwareEncoderMapper.GpuVendor.UNKNOWN,
                HardwareEncoderMapper.vendorFromRenderer("llvmpipe (LLVM 17)"), "software renderer unknown");

        // OS detection
        Mini.eq(win, HardwareEncoderMapper.detectOs("Windows 11"), "win detect");
        Mini.eq(mac, HardwareEncoderMapper.detectOs("Mac OS X"), "mac detect");
        Mini.eq(linux, HardwareEncoderMapper.detectOs("Linux"), "linux detect");

        // GpuEncoderMatcher: parsing + Optimus guard + probe gating
        String encodersOutput = """
                 V....D libopenh264           OpenH264 via Cisco, http://www.openh264.org
                 V....D h264_nvenc           NVIDIA NVENC H.264 encoder
                 V....D h264_amf             AMD AMF H.264 encoder
                 V....D h264_videotoolbox    VideoToolbox H.264 Encoder
                """;
        var caps = new GpuEncoderMatcher.Capabilities(
                GpuEncoderMatcher.parseEncoders(encodersOutput),
                GpuEncoderMatcher.parseHwaccels("Hardware acceleration methods:\ncuda\nvideotoolbox\namf\n"));
        Mini.eq(4, caps.encoders().size(), "4 encoders parsed");
        Mini.isTrue(caps.hasEncoder("h264_nvenc"), "nvenc detected");
        Mini.isTrue(caps.hasHwAccel("cuda"), "cuda hwaccel detected");

        // Optimus trap: dGPU present but active renderer is Intel -> CPU fallback
        GpuEncoderMatcher.Capabilities fullCaps = caps;
        HardwareEncoderMapper.Choice optimus = GpuEncoderMatcher.decide(
                fullCaps, win, HardwareEncoderMapper.GpuVendor.NVIDIA,
                "Intel(R) Iris(R) Xe Graphics", true, false);
        Mini.eq("libopenh264", optimus.encoder(), "Optimus guard: NVENC blocked when renderer is iGPU");

        // matching vendor + passing probe -> NVENC allowed
        HardwareEncoderMapper.Choice ok = GpuEncoderMatcher.decide(
                fullCaps, win, HardwareEncoderMapper.GpuVendor.NVIDIA,
                "NVIDIA GeForce RTX 4080", true, false);
        Mini.eq("h264_nvenc", ok.encoder(), "NVENC enabled with matching renderer");

        // failed micro smoke probe -> CPU even with matching GPU
        HardwareEncoderMapper.Choice failedProbe = GpuEncoderMatcher.decide(
                fullCaps, win, HardwareEncoderMapper.GpuVendor.NVIDIA,
                "NVIDIA GeForce RTX 4080", false, false);
        Mini.eq("libopenh264", failedProbe.encoder(), "probe failure downgrades to CPU");

        // missing capability parser output -> CPU
        HardwareEncoderMapper.Choice emptyCaps = GpuEncoderMatcher.decide(
                new GpuEncoderMatcher.Capabilities(java.util.List.of(), java.util.List.of()),
                mac, HardwareEncoderMapper.GpuVendor.APPLE, "Apple M1", true, false);
        Mini.eq("libopenh264", emptyCaps.encoder(), "no videotoolbox in -encoders -> CPU");
    }
}
