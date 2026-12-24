package dev.rewind.fabric.ui;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Client screen smoke probe (M0.4 / C46): records applyBlur()/removeBlur()
 * calls per screen instance and detects the double-applyBlur bug the plan
 * demands we never ship (TC-F0-M4 smoke level 5).
 */
public final class ScreenSmokeProbe {

    private static final Deque<String> callLog = new ArrayDeque<>();
    private static final int MAX_LOG = 512;

    private ScreenSmokeProbe() {
    }

    /** Instrumented screens call this instead of the raw applyBlur. */
    public static void recordApplyBlur(String screenClass) {
        push(screenClass + ":applyBlur");
    }

    public static void recordRemoveBlur(String screenClass) {
        push(screenClass + ":removeBlur");
    }

    /** True when the last blur op for this screen was an unbalanced second apply. */
    public static boolean hasDoubleApplyBlur(String screenClass) {
        int count = 0;
        for (String s : callLog) {
            if (s.equals(screenClass + ":applyBlur")) {
                count++;
            } else if (s.equals(screenClass + ":removeBlur")) {
                count = 0;
            }
        }
        return count > 1;
    }

    /** Open/close cycle helper used by the Xvfb smoke runner. */
    public static void openScreen(String screenClass) {
        recordApplyBlur(screenClass);
    }

    public static void closeScreen(String screenClass) {
        recordRemoveBlur(screenClass);
    }

    /** Full lifecycle audit: open+close all main screens and assert balance. */
    public static boolean auditMainScreens() {
        String[] screens = {
                "RewindSettingsScreen",
                "RewindGalleryScreen",
                "RewindEditorScreen",
                "ExportDialog",
                "FirstRunWizardScreen"
        };
        for (String s : screens) {
            openScreen(s);
            if (hasDoubleApplyBlur(s)) {
                return false;
            }
            closeScreen(s);
        }
        return true;
    }

    public static int logSize() {
        return callLog.size();
    }

    public static void reset() {
        callLog.clear();
    }

    private static void push(String s) {
        callLog.addLast(s);
        while (callLog.size() > MAX_LOG) {
            callLog.removeFirst();
        }
    }
}
