package dev.rewind.fabric.ui;

import dev.rewind.core.capture.LoadingSkipStateMachine;
import dev.rewind.core.config.RwEnums;
import dev.rewind.fabric.audio.AudioBackendPlanner;
import dev.rewind.fabric.capture.gl.FrameCapturePlanner;
import dev.rewind.fabric.capture.gl.Nv12ConversionTables;
import dev.rewind.fabric.platform.AdapterContractSimulator;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F4-M3-01/02 + NV12/BT.709 math (TC-F1-M2-04 core side). */
public final class FrameCaptureAndAudioPlannerTest implements Case {
    @Override
    public void run() {
        FrameCapturePlanner planner = new FrameCapturePlanner(
                new LoadingSkipStateMachine(LoadingSkipStateMachine.Mode.RECORD_AS_IS), 1080);
        long[] lastSize = {0, 0};

        var plan1 = planner.plan(1, 1920, 1080, lastSize);
        Mini.eq(FrameCapturePlanner.Action.BLIT_AND_READ, plan1.action(), "first frame blits");
        Mini.eq(1920, plan1.geometry().outWidth(), "1080p width");
        Mini.eq("nv12", plan1.rawFormat(), "nv12 default");

        var plan2 = planner.plan(2, 1920, 1080, lastSize);
        Mini.eq(FrameCapturePlanner.Action.BLIT_AND_READ, plan2.action(), "same size continues");

        var planResize = planner.plan(3, 2560, 1440, lastSize);
        Mini.eq(FrameCapturePlanner.Action.REBUILD_PIPELINE, planResize.action(), "resize rebuilds");

        var planZero = planner.plan(4, 0, 0, lastSize);
        Mini.eq(FrameCapturePlanner.Action.SKIP_NOT_CAPTURABLE, planZero.action(), "0x0 skipped");

        LoadingSkipStateMachine loading = new LoadingSkipStateMachine(
                LoadingSkipStateMachine.Mode.SKIP_UNTIL_WORLD_RENDER);
        loading.onLoadingScreenStarted();
        FrameCapturePlanner skipping = new FrameCapturePlanner(loading, 1080);
        long[] s2 = {1920, 1080};
        var p = skipping.plan(5, 1920, 1080, s2);
        Mini.eq(FrameCapturePlanner.Action.SKIP_LOADING, p.action(), "loading frames skipped");

        // adapter contract (TC-F4-M3-02)
        var sim = new AdapterContractSimulator.Sim();
        var seq = AdapterContractSimulator.standardSequence(sim);
        Mini.eq(6, seq.size(), "standard sequence captured");
        Mini.isTrue(seq.stream().allMatch(f -> f.width() >= 0 && f.height() >= 0),
                "sizes never negative");
        Mini.eq(1920, seq.get(5).width(), "resizes back to 1920");
        sim.registerScreens(new Object(), new Object());
        sim.fireFrame(1, 0);
        Mini.contains(String.join(";", sim.lifecycleLog()), "screens:2", "screens registered");
        Mini.contains(String.join(";", sim.lifecycleLog()), "reload:", "reload logged");
        sim.releaseDynamicTexture(sim.createDynamicTexture(16, 16));
        Mini.contains(String.join(";", sim.lifecycleLog()), "texture-released", "texture cleanup");

        // audio backend planner
        Mini.eq(RwEnums.GameAudioBackend.OPENAL_LOOPBACK_MASTER,
                AudioBackendPlanner.resolve(RwEnums.GameAudioBackend.AUTO, true,
                        AudioBackendPlanner.Availability.AVAILABLE,
                        AudioBackendPlanner.Availability.UNSUPPORTED_OS, false),
                "AUTO picks loopback master");
        Mini.eq(RwEnums.GameAudioBackend.OS_APP_LOOPBACK,
                AudioBackendPlanner.resolve(RwEnums.GameAudioBackend.AUTO, true,
                        AudioBackendPlanner.Availability.DEVICE_TAKEN_BY_OTHER_MOD,
                        AudioBackendPlanner.Availability.AVAILABLE, false),
                "yield to other mod -> OS loopback");
        Mini.eq(RwEnums.GameAudioBackend.DISABLED,
                AudioBackendPlanner.resolve(RwEnums.GameAudioBackend.AUTO, false,
                        AudioBackendPlanner.Availability.DEVICE_TAKEN_BY_OTHER_MOD,
                        AudioBackendPlanner.Availability.UNSUPPORTED_OS, false),
                "no yield + no OS -> DISABLED");
        Mini.eq(RwEnums.GameAudioBackend.DISABLED,
                AudioBackendPlanner.resolve(RwEnums.GameAudioBackend.OPENAL_LOOPBACK_MASTER, true,
                        AudioBackendPlanner.Availability.AVAILABLE,
                        AudioBackendPlanner.Availability.AVAILABLE, true),
                "Safe Mode disables audio");
        Mini.eq(RwEnums.GameAudioBackend.DISABLED,
                AudioBackendPlanner.resolve(RwEnums.GameAudioBackend.DISABLED, true,
                        AudioBackendPlanner.Availability.AVAILABLE,
                        AudioBackendPlanner.Availability.AVAILABLE, false),
                "explicit DISABLED honored");
        Mini.isTrue(AudioBackendPlanner.shouldReengage(RwEnums.GameAudioBackend.OS_APP_LOOPBACK,
                AudioBackendPlanner.Availability.AVAILABLE), "re-engage after F3+T when loopback free");
        Mini.isTrue(!AudioBackendPlanner.shouldReengage(RwEnums.GameAudioBackend.DISABLED,
                AudioBackendPlanner.Availability.AVAILABLE), "no re-engage when disabled");

        // NV12/BT.709 constants
        Mini.eq(16, Nv12ConversionTables.y709(0, 0, 0), "Y=16 black (BT.709 tv)");
        Mini.eq(235, Nv12ConversionTables.y709(255, 255, 255), "Y=235 white");
        Mini.eq(128, Nv12ConversionTables.cb709(255, 255, 255), "U=128 neutral");
        Mini.eq(128, Nv12ConversionTables.cr709(255, 255, 255), "V=128 neutral");
        Mini.eq(128, Nv12ConversionTables.cb709(0, 0, 0), "U black neutral");
        Mini.gt(Nv12ConversionTables.y709(255, 0, 0), 55, "red has Y (~62 tv-range)");
        Mini.lt(Nv12ConversionTables.y709(255, 0, 0), 70, "red Y below mid");
        Mini.lt(Nv12ConversionTables.y709(0, 255, 0), 180, "green Y above red's (BT.709)");
        Mini.gt(Nv12ConversionTables.y709(0, 0, 255), 16, "blue above black");
        Mini.eq(1920 * 1080 * 3 / 2, Nv12ConversionTables.nv12FrameSize(1920, 1080),
                "NV12 size = W*H*1.5");
        Mini.near(0.625d, Nv12ConversionTables.nv12SavingVsRgba(), 0.001d,
                "-62.5% bandwidth vs RGBA (plan formula)");
    }
}
