package dev.rewind.core.capture;

/**
 * Resolution math for the capture pipeline (TC-F1-M2-02):
 *  - dimensions are always forced to even values (NV12/YUV420 requirement);
 *  - aspect ratio is preserved via letterbox / pillarbox;
 *  - 0x0 (minimized window) is rejected with {@link #isCapturable};
 *  - HiDPI/Retina handled by the caller passing physical pixels.
 */
public final class ResolutionAdapter {

    /** Computed capture geometry for one session. */
    public record Geometry(int srcWidth, int srcHeight, int outWidth, int outHeight,
                           int dstX0, int dstY0, int dstX1, int dstY1, boolean letterbox) {
        public boolean isValid() {
            return outWidth > 0 && outHeight > 0 && outWidth % 2 == 0 && outHeight % 2 == 0
                    && srcWidth > 0 && srcHeight > 0
                    && dstX1 > dstX0 && dstY1 > dstY0;
        }
    }

    private ResolutionAdapter() {
    }

    public static boolean isCapturable(int width, int height) {
        return width > 0 && height > 0;
    }

    /**
     * Blit plan from physical source to the session output size (already even).
     * GPU vflip is encoded by swapping dstY0/dstY1 in the blit rectangle.
     */
    public static Geometry plan(int srcW, int srcH, int outW, int outH) {
        int w = Math.max(2, even(outW));
        int h = Math.max(2, even(outH));
        double srcAspect = (double) srcW / (double) srcH;
        double outAspect = (double) w / (double) h;
        if (srcAspect > outAspect) {
            // source wider than output: letterbox (bars top/bottom, full width)
            int scaled = Math.max(2, even((int) Math.round(w / srcAspect)));
            if (scaled > h) {
                scaled = h;
            }
            int y0 = (h - scaled) / 2;
            return new Geometry(srcW, srcH, w, h, 0, y0, w, y0 + scaled, true);
        }
        if (srcAspect < outAspect) {
            // source taller than output: pillarbox (bars left/right, full height)
            int scaled = Math.max(2, even((int) Math.round(h * srcAspect)));
            if (scaled > w) {
                scaled = w;
            }
            int x0 = (w - scaled) / 2;
            return new Geometry(srcW, srcH, w, h, x0, 0, x0 + scaled, h, true);
        }
        return new Geometry(srcW, srcH, w, h, 0, 0, w, h, false);
    }

    /** Session output size for a target height, preserving source aspect, always even. */
    public static int[] sessionSize(int srcW, int srcH, int targetHeight) {
        if (srcW <= 0 || srcH <= 0 || targetHeight <= 0) {
            throw new IllegalArgumentException("invalid sizes");
        }
        int h = even(Math.max(2, targetHeight));
        int w = even(Math.max(2, (int) Math.round((double) srcW * h / srcH)));
        return new int[]{w, h};
    }

    public static int even(int v) {
        return v & ~1;
    }
}
