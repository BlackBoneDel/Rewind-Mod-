package dev.rewind.core.diagnostics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Classifies installed mods into the compat matrix (M0.3): primary graphics
 * stack (Sodium/VulkanMod), shader layer (Iris), performance (Lithium), voice
 * (Simple Voice Chat / Plasmo Voice) and conflicting recorders
 * (ReplayMod / Flashback / Recordable).
 */
public final class ModConflictScanner {

    public enum Category {
        GRAPHICS_SODIUM,
        GRAPHICS_VULKAN,
        SHADERS_IRIS,
        PERFORMANCE_LITHIUM,
        VOICE_SIMPLE_VOICE_CHAT,
        VOICE_PLASMO,
        RECORDER_CONFLICT,
        UNKNOWN
    }

    /** One conflict/severity finding. */
    public record Finding(Category category, String modId, Severity severity, String note) {
    }

    public enum Severity {
        INFO,
        WARNING,
        CRITICAL
    }

    private ModConflictScanner() {
    }

    /** Scan a list of installed mod ids. */
    public static List<Finding> scan(List<String> installedModIds) {
        List<Finding> out = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (String id : installedModIds) {
            if (id != null) {
                ids.add(id.toLowerCase(Locale.ROOT));
            }
        }
        for (String id : ids) {
            switch (id) {
                case "sodium" -> out.add(new Finding(Category.GRAPHICS_SODIUM, id, Severity.INFO,
                        "primary GL stack; capture uses OpenGL 4.1 core profile"));
                case "vulkanmod" -> out.add(new Finding(Category.GRAPHICS_VULKAN, id, Severity.WARNING,
                        "OpenGL capture disabled; use :vulkan-bridge or SCREEN_ONLY via Vulkan path"));
                case "iris" -> out.add(new Finding(Category.SHADERS_IRIS, id, Severity.INFO,
                        "shaderpack active; verify BT.709 color output with a known pack"));
                case "lithium" -> out.add(new Finding(Category.PERFORMANCE_LITHIUM, id, Severity.INFO,
                        "no interaction with capture"));
                case "simple-voice-chat", "voicechat" -> out.add(new Finding(
                        Category.VOICE_SIMPLE_VOICE_CHAT, id, Severity.INFO,
                        "voice hook available (compileOnly API)"));
                case "plasmovoice", "plasma-voice" -> out.add(new Finding(Category.VOICE_PLASMO, id,
                        Severity.INFO, "voice hook available (client API)"));
                case "replaymod" -> out.add(new Finding(Category.RECORDER_CONFLICT, id, Severity.CRITICAL,
                        "ReplayMod records network packets; disable it while using RewindAnything"));
                case "flashback" -> out.add(new Finding(Category.RECORDER_CONFLICT, id, Severity.CRITICAL,
                        "Flashback records world state; disable it while using RewindAnything"));
                case "recordable" -> out.add(new Finding(Category.RECORDER_CONFLICT, id, Severity.WARNING,
                        "another screen recorder mod; double capture may halve FPS"));
                default -> out.add(new Finding(Category.UNKNOWN, id, Severity.INFO, ""));
            }
        }
        return out;
    }

    /** True when a critical conflict blocks capture. */
    public static boolean hasCriticalConflicts(List<Finding> findings) {
        for (Finding f : findings) {
            if (f.severity() == Severity.CRITICAL) {
                return true;
            }
        }
        return false;
    }
}
