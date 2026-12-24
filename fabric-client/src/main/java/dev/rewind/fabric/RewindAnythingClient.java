package dev.rewind.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Fabric client bootstrap (environment: "client" only, fabric.mod.json).
 *
 * This bootstrap deliberately contains NO Minecraft rendering imports: all
 * version-specific wiring (capture hook into the render loop, HUD overlay
 * after capture, screens, keybindings) is implemented behind
 * {@link dev.rewind.fabric.platform.PlatformRenderAdapter} by the Loom build.
 * :core/:api stay pure Java 21 and build everywhere.
 */
@Environment(EnvType.CLIENT)
public final class RewindAnythingClient implements ClientModInitializer {

    public static final String MOD_ID = "rewindanything";

    @Override
    public void onInitializeClient() {
        // Phase 0 scope (M0.1-M0.4):
        //  - initialize RewindApi (dev.rewind.api.RewindApi.initialize)
        //  - load/validate config via ConfigStore + SafeModeGuard.onStartup()
        //  - install PlatformRenderAdapter for 1.21.11 (loom side)
        //  - register keybindings: Shift+R start/stop, Shift+P pause, F10 shadow
        //    save, M marker, Ctrl+Shift+E gallery/editor
        //  - ModMenu button entry (optional compileOnly dependency)
        //
        // Phase 1+ wiring is described in docs/ARCHITECTURE.md and happens on
        // the branches mapped to milestones M1.* in the master plan.
    }
}
