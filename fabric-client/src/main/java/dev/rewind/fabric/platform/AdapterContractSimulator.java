package dev.rewind.fabric.platform;

import java.util.ArrayList;
import java.util.List;

/**
 * Simulated adapter for contract tests (TC-F4-M3-02): replays HiDPI changes,
 * resizes, F11 toggles and resource reloads against any PlatformRenderAdapter
 * consumer logic without a real Minecraft instance.
 */
public final class AdapterContractSimulator {

    /** Simulated adapter state. */
    public static final class Sim implements PlatformRenderAdapter {
        private PlatformRenderAdapter.FrameSize size = new PlatformRenderAdapter.FrameSize(1920, 1080);
        private CaptureHook hook;
        private final List<String> lifecycleLog = new ArrayList<>();
        private boolean fullscreen;
        private int reloads;

        @Override
        public FrameSize framebufferSize() {
            return size;
        }

        @Override
        public void installCaptureHook(CaptureHook hook) {
            this.hook = hook;
        }

        @Override
        public void installLifecycleCallbacks(LifecycleListener listener) {
            lifecycleLog.add("lifecycle-installed");
        }

        @Override
        public void registerScreens(Object... screens) {
            lifecycleLog.add("screens:" + screens.length);
        }

        @Override
        public void registerKeybindings(Object... actions) {
            lifecycleLog.add("keys:" + actions.length);
        }

        @Override
        public Object createDynamicTexture(int width, int height) {
            return new byte[Math.max(1, width * height / 8)];
        }

        @Override
        public void releaseDynamicTexture(Object texture) {
            lifecycleLog.add("texture-released");
        }

        @Override
        public boolean isFullscreen() {
            return fullscreen;
        }

        /* simulation controls */

        public void resize(int w, int h) {
            this.size = new FrameSize(w, h);
        }

        public void setFullscreen(boolean fullscreen) {
            this.fullscreen = fullscreen;
        }

        public void fireFrame(long frameId, long wallClockUs) {
            if (hook != null) {
                hook.onFrameReady(frameId, wallClockUs);
            }
        }

        public List<String> lifecycleLog() {
            return lifecycleLog;
        }

        public void markReload() {
            reloads++;
            lifecycleLog.add("reload:" + reloads);
        }
    }

    private AdapterContractSimulator() {
    }

    /** Typical stress sequence: HiDPI 2x, resize, F11, reload, resize to 0x0. */
    public static List<PlatformRenderAdapter.FrameSize> standardSequence(Sim sim) {
        List<PlatformRenderAdapter.FrameSize> seen = new ArrayList<>();
        seen.add(sim.framebufferSize());
        sim.resize(2560, 1440);
        seen.add(sim.framebufferSize());
        sim.setFullscreen(true);
        seen.add(sim.framebufferSize());
        sim.markReload();
        sim.resize(1280, 720);
        seen.add(sim.framebufferSize());
        sim.resize(0, 0); // minimized
        seen.add(sim.framebufferSize());
        sim.resize(1920, 1080);
        seen.add(sim.framebufferSize());
        return seen;
    }
}
