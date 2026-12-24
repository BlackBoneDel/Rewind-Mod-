package dev.rewind.fabric.ui;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** M0.4 smoke level 5: applyBlur double-call detector for every main screen. */
public final class ScreenSmokeProbeTest implements Case {
    @Override
    public void run() {
        ScreenSmokeProbe.reset();
        Mini.isTrue(ScreenSmokeProbe.auditMainScreens(),
                "all 5 main screens open/close with balanced blur");
        ScreenSmokeProbe.reset();

        ScreenSmokeProbe.openScreen("RewindSettingsScreen");
        Mini.isTrue(!ScreenSmokeProbe.hasDoubleApplyBlur("RewindSettingsScreen"), "single apply OK");
        ScreenSmokeProbe.closeScreen("RewindSettingsScreen");
        Mini.isTrue(!ScreenSmokeProbe.hasDoubleApplyBlur("RewindSettingsScreen"), "closed balanced");

        ScreenSmokeProbe.openScreen("RewindEditorScreen");
        ScreenSmokeProbe.openScreen("RewindEditorScreen");
        Mini.isTrue(ScreenSmokeProbe.hasDoubleApplyBlur("RewindEditorScreen"),
                "double applyBlur detected");
        ScreenSmokeProbe.closeScreen("RewindEditorScreen");
        Mini.isTrue(!ScreenSmokeProbe.hasDoubleApplyBlur("RewindEditorScreen"), "close resets");

        for (int i = 0; i < 1000; i++) {
            ScreenSmokeProbe.openScreen("X");
        }
        Mini.lt(ScreenSmokeProbe.logSize(), 600, "log bounded at 512");
        ScreenSmokeProbe.reset();
        Mini.eq(0, ScreenSmokeProbe.logSize(), "reset empties");
    }
}
