package dev.rewind.core.ffmpeg;

import java.util.List;
import java.util.Locale;

/**
 * Cross-references `ffmpeg -encoders` / `-hwaccels` output with the active
 * GPU info and gates hardware encoders behind a 3-frame micro smoke test
 * (C09, TC-F1-M1-04). Avoids the classic Optimus laptop trap: picking NVENC
 * on a hybrid system whose active GL renderer is the Intel iGPU.
 */
public final class GpuEncoderMatcher {

    /** Result of probing the ffmpeg binary. */
    public record Capabilities(List<String> encoders, List<String> hwaccels) {
        public boolean hasEncoder(String name) {
            for (String e : encoders) {
                if (e.equalsIgnoreCase(name)) {
                    return true;
                }
            }
            return false;
        }

        public boolean hasHwAccel(String name) {
            for (String h : hwaccels) {
                if (h.equalsIgnoreCase(name)) {
                    return true;
                }
            }
            return false;
        }
    }

    private GpuEncoderMatcher() {
    }

    /** Parse `ffmpeg -encoders -hide_banner` output lines. */
    public static List<String> parseEncoders(String output) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (output == null) {
            return out;
        }
        for (String line : output.split("\n")) {
            // ffmpeg layout: " V....D name description" — type char + 5 flags
            String t = line.stripLeading();
            if (t.length() < 8) {
                continue;
            }
            char type = t.charAt(0);
            if (type != 'A' && type != 'V' && type != 'S') {
                continue;
            }
            String rest = t.substring(6).trim(); // skip flag column
            if (rest.isEmpty()) {
                continue;
            }
            String[] parts = rest.split("\\s+", 2);
            if (parts.length > 0 && !parts[0].isEmpty()) {
                out.add(parts[0].toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    /** Parse `ffmpeg -hwaccels` output (skips banner lines). */
    public static List<String> parseHwaccels(String output) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (output == null) {
            return out;
        }
        boolean started = false;
        for (String line : output.split("\n")) {
            String t = line.trim();
            if (t.startsWith("Hardware acceleration methods:")) {
                started = true;
                continue;
            }
            if (started && !t.isEmpty()) {
                out.add(t.toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    /**
     * Decide the runtime enablement for a hardware encoder. The micro smoke
     * test result (3 frames encoded without error) is required; a failing probe
     * always downgrades to CPU.
     */
    public static HardwareEncoderMapper.Choice decide(Capabilities caps,
                                                      HardwareEncoderMapper.Os os,
                                                      HardwareEncoderMapper.GpuVendor vendor,
                                                      String activeGlRenderer,
                                                      boolean smokeProbePassed,
                                                      boolean gplChannel) {
        HardwareEncoderMapper.Choice cpu = HardwareEncoderMapper.map(os, vendor, false, false,
                false, false, HardwareEncoderMapper.Codec.H264, false, gplChannel);
        if (caps == null || !smokeProbePassed) {
            return cpu;
        }
        // Optimus guard: hybrid laptops often expose NVENC even when the active
        // GL renderer is the iGPU. Require renderer/vendor agreement for NVIDIA.
        HardwareEncoderMapper.GpuVendor active = HardwareEncoderMapper.vendorFromRenderer(activeGlRenderer);
        HardwareEncoderMapper.Choice hw = HardwareEncoderMapper.map(os, vendor,
                caps.hasEncoder("h264_nvenc") && caps.hasHwAccel("cuda"),
                caps.hasEncoder("h264_amf") && caps.hasHwAccel("amf"),
                caps.hasEncoder("h264_qsv") && caps.hasHwAccel("qsv"),
                caps.hasEncoder("h264_videotoolbox") && caps.hasHwAccel("videotoolbox"),
                HardwareEncoderMapper.Codec.H264, true, gplChannel);
        boolean hardwareChosen = !hw.encoder().startsWith("lib");
        if (hardwareChosen && vendor == HardwareEncoderMapper.GpuVendor.NVIDIA
                && active != HardwareEncoderMapper.GpuVendor.NVIDIA) {
            return cpu; // renderer mismatch (Optimus): do not encode on the dGPU silently
        }
        if (hardwareChosen && !caps.hasEncoder(hw.encoder())) {
            return cpu;
        }
        return hw;
    }
}
