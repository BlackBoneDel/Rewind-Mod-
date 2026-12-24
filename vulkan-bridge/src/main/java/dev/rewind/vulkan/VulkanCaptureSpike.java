package dev.rewind.vulkan;

import java.util.ArrayList;
import java.util.List;

/**
 * M2.4-PoC validation state machine (C41): records the isolated spike verdict
 * for staging-host capture via VkBuffer + vkCmdCopyImageToBuffer, image
 * layout barriers, BGRA/sRGB color correctness and swapchain recreation on
 * F11/resize. The verdict gates whether the bridge ships as GO or EXPERIMENTAL
 * (opt-in feature flag) — never silently.
 */
public final class VulkanCaptureSpike {

    public enum Verdict {
        NOT_RUN,
        GO,
        EXPERIMENTAL,
        NO_GO
    }

    /** One checklist item of the spike. */
    public record CheckItem(String name, boolean passed, String note) {
    }

    private final List<CheckItem> checks = new ArrayList<>();
    private Verdict verdict = Verdict.NOT_RUN;

    public synchronized void record(String name, boolean passed, String note) {
        checks.add(new CheckItem(name, passed, note == null ? "" : note));
    }

    /** Derive the verdict from recorded checks (all pass => GO; partial => EXPERIMENTAL). */
    public synchronized Verdict finalizeVerdict() {
        if (checks.isEmpty()) {
            verdict = Verdict.NOT_RUN;
            return verdict;
        }
        long passed = checks.stream().filter(CheckItem::passed).count();
        if (passed == checks.size()) {
            verdict = Verdict.GO;
        } else if (passed >= checks.size() * 0.7d) {
            verdict = Verdict.EXPERIMENTAL;
        } else {
            verdict = Verdict.NO_GO;
        }
        return verdict;
    }

    public synchronized Verdict verdict() {
        return verdict;
    }

    public synchronized List<CheckItem> checksSnapshot() {
        return new ArrayList<>(checks);
    }

    /** Serialize the verdict for docs/compat_notes.md appendix. */
    public synchronized String toMarkdown() {
        StringBuilder sb = new StringBuilder("## VulkanMod capture spike (M2.4-PoC)\n\n");
        sb.append("Verdict: **").append(verdict.name()).append("**\n\n");
        for (CheckItem c : checks) {
            sb.append("- [").append(c.passed() ? "x" : " ").append("] ")
                    .append(c.name()).append(" — ").append(c.note()).append('\n');
        }
        return sb.toString();
    }
}
