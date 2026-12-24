package dev.rewind.fabric.capture.gl;

/**
 * BT.709 limited-range (tv) conversion constants shared by the GPU shader and
 * the CPU verifier (TC-F1-M2-04): Y=16 is black, Y=235 is white, U=V=128 for
 * neutral color. The shader implements exactly these coefficients so ffprobe
 * reads colorspace=bt709/6-1-6 (SMPTE170M is NOT used).
 */
public final class Nv12ConversionTables {

    private Nv12ConversionTables() {
    }

    /** BT.709 limited-range luminance coefficients. */
    public static final double KR = 0.2126d;
    public static final double KG = 0.7152d;
    public static final double KB = 0.0722d;

    /** Studio swing offsets: Y in [16,235], C in [16,240]. */
    public static final int Y_BLACK = 16;
    public static final int Y_WHITE = 235;
    public static final int C_NEUTRAL = 128;
    public static final int C_MIN = 16;
    public static final int C_MAX = 240;

    /** Convert one RGBA pixel (0-255) to limited-range Y (BT.709). */
    public static int y709(int r, int g, int b) {
        double y = KR * r + KG * g + KB * b; // 0..255
        return clamp((int) Math.round(y * (219.0d / 255.0d)) + 16, 16, 235);
    }

    /** Convert one RGBA pixel to limited-range Cb (U). */
    public static int cb709(int r, int g, int b) {
        double cb = -0.1146d * r - 0.3854d * g + 0.5d * b;
        return clamp((int) Math.round(cb * (224.0d / 255.0d)) + 128, 16, 240);
    }

    /** Convert one RGBA pixel to limited-range Cr (V). */
    public static int cr709(int r, int g, int b) {
        double cr = 0.5d * r - 0.4542d * g - 0.0458d * b;
        return clamp((int) Math.round(cr * (224.0d / 255.0d)) + 128, 16, 240);
    }

    /** NV12 frame size (W*H*1.5). */
    public static int nv12FrameSize(int w, int h) {
        return w * h * 3 / 2;
    }

    /** Bandwidth saving vs RGBA (should be 62.5%). */
    public static double nv12SavingVsRgba() {
        return 1.0d - 1.5d / 4.0d;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
