package dev.rewind.fabric.capture.gl;

import dev.rewind.core.capture.ResolutionAdapter;

/**
 * Capture pipeline planner (M1.2): decides the per-frame GPU work order from
 * adapter state + config, WITHOUT touching GL. The actual GL calls (blit with
 * vflip, NV12 shader, PBO triple buffer with glFenceSync timeout 0) are
 * executed by the version-specific implementation; this planner is pure and
 * fully tested.
 *
 * INV-06: the returned plan contains no blocking operations; IO/encoders run
 * on worker threads fed by the PBO ring.
 */
public final class FrameCapturePlanner {

    public enum Action {
        BLIT_AND_READ,     // normal path: FBO blit (vflip) + PBO readback
        DUPLICATE_LAST,    // renderer below target fps: reuse last valid frame
        SKIP_NOT_CAPTURABLE, // 0x0 minimized
        SKIP_LOADING,      // loadingScreenBehavior == SKIP_UNTIL_WORLD_RENDER
        REBUILD_PIPELINE   // resize/reload/fullscreen change
    }

    public record Plan(Action action, ResolutionAdapter.Geometry geometry, String rawFormat) {
    }

    private final dev.rewind.core.capture.LoadingSkipStateMachine loading;
    private final int targetHeight;

    public FrameCapturePlanner(dev.rewind.core.capture.LoadingSkipStateMachine loading, int targetHeight) {
        this.loading = loading;
        this.targetHeight = Math.max(2, ResolutionAdapter.even(targetHeight));
    }

    /** Plan one frame. */
    public Plan plan(long frameId, int fbWidth, int fbHeight, long[] lastSizeRef) {
        if (!ResolutionAdapter.isCapturable(fbWidth, fbHeight)) {
            return new Plan(Action.SKIP_NOT_CAPTURABLE, null, "none");
        }
        if (!loading.shouldCapture()) {
            return new Plan(Action.SKIP_LOADING, null, "none");
        }
        boolean sizeChanged = lastSizeRef == null || lastSizeRef.length < 2
                || lastSizeRef[0] != fbWidth || lastSizeRef[1] != fbHeight;
        if (sizeChanged) {
            if (lastSizeRef != null && lastSizeRef.length >= 2 && (lastSizeRef[0] != 0 || lastSizeRef[1] != 0)) {
                lastSizeRef[0] = fbWidth;
                lastSizeRef[1] = fbHeight;
                return new Plan(Action.REBUILD_PIPELINE, null, "nv12");
            }
            lastSizeRef[0] = fbWidth;
            lastSizeRef[1] = fbHeight;
        }
        int[] out = ResolutionAdapter.sessionSize(fbWidth, fbHeight, targetHeight);
        ResolutionAdapter.Geometry g = ResolutionAdapter.plan(fbWidth, fbHeight, out[0], out[1]);
        return new Plan(Action.BLIT_AND_READ, g, "nv12");
    }
}
