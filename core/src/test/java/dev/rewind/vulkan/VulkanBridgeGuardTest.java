package dev.rewind.vulkan;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** M2.4-PoC isolation guard + spike verdict derivation. */
public final class VulkanBridgeGuardTest implements Case {
    @Override
    public void run() {
        Mini.eq("rewindanything-vulkan-bridge", VulkanBridgeModule.MODULE_ID, "module id");
        Mini.isTrue(!VulkanBridgeModule.isActive(), "inactive by default");
        VulkanBridgeModule.activate("0.6.7+1.21.11");
        Mini.isTrue(VulkanBridgeModule.isActive(), "activates with version");
        Mini.eq("0.6.7+1.21.11", VulkanBridgeModule.supportedVulkanModVersion(), "version recorded");
        VulkanBridgeModule.deactivate();
        Mini.isTrue(!VulkanBridgeModule.isActive(), "deactivates");

        Mini.throwsA(() -> VulkanBridgeModule.assertNoOpenGLDependency(
                        org.lwjgl.opengl.GL11.class),
                SecurityException.class, "org.lwjgl.opengl forbidden");
        Mini.throwsA(() -> VulkanBridgeModule.assertNoOpenGLDependency(
                        net.minecraft.client.MinecraftClient.class),
                SecurityException.class, "net.minecraft forbidden");
        Mini.throwsA(() -> VulkanBridgeModule.assertNoOpenGLDependency(
                        com.mojang.blaze3d.systems.RenderSystem.class),
                SecurityException.class, "com.mojang forbidden");
        VulkanBridgeModule.assertNoOpenGLDependency(VulkanBridgeModule.class);
        VulkanBridgeModule.assertNoOpenGLDependency(String.class);

        VulkanCaptureSpike spike = new VulkanCaptureSpike();
        Mini.eq(VulkanCaptureSpike.Verdict.NOT_RUN, spike.verdict(), "not run initially");
        spike.record("staging VkBuffer host-visible coherent", true, "300 frames captured");
        spike.record("vkCmdCopyImageToBuffer", true, "ok");
        spike.record("layout barriers", true, "COLOR_ATTACHMENT->TRANSFER->restore");
        spike.record("BGRA/sRGB colors", true, "no channel swap");
        spike.record("swapchain recreate on F11/resize", true, "ok");
        Mini.eq(VulkanCaptureSpike.Verdict.GO, spike.finalizeVerdict(), "all pass -> GO");

        VulkanCaptureSpike partial = new VulkanCaptureSpike();
        partial.record("staging", true, "ok");
        partial.record("copy", true, "ok");
        partial.record("barriers", true, "ok");
        partial.record("colors", false, "B/R swap on one driver");
        partial.record("swapchain", true, "ok");
        Mini.eq(VulkanCaptureSpike.Verdict.EXPERIMENTAL, partial.finalizeVerdict(),
                "partial -> EXPERIMENTAL (opt-in flag)");

        VulkanCaptureSpike bad = new VulkanCaptureSpike();
        bad.record("staging", false, "crash");
        bad.record("copy", false, "crash");
        bad.record("barriers", false, "crash");
        Mini.eq(VulkanCaptureSpike.Verdict.NO_GO, bad.finalizeVerdict(), "most fail -> NO_GO");

        String md = spike.toMarkdown();
        Mini.contains(md, "**GO**", "markdown verdict");
        Mini.contains(md, "staging VkBuffer", "markdown item");
    }
}
