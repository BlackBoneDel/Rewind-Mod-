package dev.rewind.vulkan;

/**
 * :vulkan-bridge module marker + hard isolation guard (M2.4-PoC).
 *
 * INVARIANT: this module must never import org.lwjgl.opengl.* or any
 * Minecraft class. The ArchAntiCheatTest enforces this at build time; this
 * runtime guard is defense in depth for reflective class loading.
 */
public final class VulkanBridgeModule {

    public static final String MODULE_ID = "rewindanything-vulkan-bridge";

    private static volatile boolean active;
    private static volatile String supportedVulkanModVersion = "";

    private VulkanBridgeModule() {
    }

    /** Activate the bridge for a verified VulkanMod version. */
    public static synchronized void activate(String vulkanModVersion) {
        if (vulkanModVersion != null && !vulkanModVersion.isBlank()) {
            active = true;
            supportedVulkanModVersion = vulkanModVersion;
        }
    }

    public static synchronized void deactivate() {
        active = false;
        supportedVulkanModVersion = "";
    }

    public static boolean isActive() {
        return active;
    }

    public static String supportedVulkanModVersion() {
        return supportedVulkanModVersion;
    }

    /** Guard: reject any GL dependency attempt at runtime (reflection safety net). */
    public static void assertNoOpenGLDependency(Class<?> requestedClass) {
        String name = requestedClass == null ? "" : requestedClass.getName();
        if (name.startsWith("org.lwjgl.opengl") || name.startsWith("net.minecraft")
                || name.startsWith("com.mojang")) {
            throw new SecurityException(
                    ":vulkan-bridge must not depend on OpenGL or Minecraft classes: " + name);
        }
    }
}
