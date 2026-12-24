package dev.rewind.fabric.platform;

/**
 * Portability contract (C45, M0.1): every Minecraft-version-specific render
 * integration implements this interface, so porting to 26.1+ means writing a
 * new module (:fabric-26-1) WITHOUT touching :core/:api.
 *
 * Implementations live behind the Loom build; this contract is exercised by
 * AdapterContractSimulator in tests (HiDPI/resize/reload transitions).
 */
public interface PlatformRenderAdapter {

    /** Physical framebuffer size (pixels, already HiDPI-correct). */
    FrameSize framebufferSize();

    /** Register the post-blit capture hook (before HUD overlay when excluding own HUD). */
    void installCaptureHook(CaptureHook hook);

    /** Install window resize / resource reload callbacks (rebuild on F3+T). */
    void installLifecycleCallbacks(LifecycleListener listener);

    /** Register a screen (gallery/editor/settings) in the version-specific way. */
    void registerScreens(Object... screens);

    /** Register keybindings (Shift+R, Shift+P, F10, M, Ctrl+Shift+E). */
    void registerKeybindings(Object... actions);

    /** Create a dynamic texture for previews. */
    Object createDynamicTexture(int width, int height);

    /** Release a dynamic texture (Screen#removed cleanup). */
    void releaseDynamicTexture(Object texture);

    /** Fullscreen state (F11) — capture pipeline must rebuild. */
    boolean isFullscreen();

    /** Contract surface used by tests. */
    record FrameSize(int width, int height) {
        public boolean isCapturable() {
            return width > 0 && height > 0;
        }
    }

    /** Post-blit hook: called once per rendered frame with the GL context current. */
    interface CaptureHook {
        void onFrameReady(long frameId, long wallClockUs);
    }

    /** Lifecycle: resize / resource reload / fullscreen toggle. */
    interface LifecycleListener {
        void onResized(int newWidth, int newHeight);

        void onResourceReload();

        void onFullscreenChanged(boolean fullscreen);
    }
}
