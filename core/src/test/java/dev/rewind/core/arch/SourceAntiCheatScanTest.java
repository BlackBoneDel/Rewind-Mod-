package dev.rewind.core.arch;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Source-level anti-cheat scan (INV-01, local-harness twin of ArchAntiCheatTest):
 * no module may contain forbidden imports/targets. Runs everywhere including
 * restricted sandboxes.
 */
public final class SourceAntiCheatScanTest implements Case {
    private static final List<String> FORBIDDEN_ANYWHERE = List.of(
            "io.netty.", "net.minecraft.network.", "ClientCommonPacketListenerImpl",
            "PacketDecoder", "PacketEncoder", "LunarClient");
    private static final List<String> FORBIDDEN_IN_VULKAN = List.of(
            "org.lwjgl.opengl", "net.minecraft", "com.mojang");
    private static final List<String> FORBIDDEN_IN_CORE = List.of(
            "net.minecraft", "com.mojang", "org.lwjgl", "fabricmc");

    @Override
    public void run() throws Exception {
        Path root = repoRoot();
        Mini.isTrue(root != null, "repo root found");

        int filesScanned = 0;
        try (Stream<Path> walk = Files.walk(root)) {
            var sources = walk.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> p.toString().contains("/src/main/java/"))
                    .toList();
            filesScanned = sources.size();
            Mini.gt(filesScanned, 80, "scanning " + filesScanned + " java sources");
            for (Path p : sources) {
                String text = Files.readString(p);
                String rel = root.relativize(p).toString().replace('\\', '/');
                for (String bad : FORBIDDEN_ANYWHERE) {
                    if (text.contains(bad)) {
                        // allowed ONLY inside the anti-cheat scanners themselves (they name the ban)
                        boolean isScanner = rel.contains("arch/SourceAntiCheatScanTest")
                                || rel.contains("arch/ArchAntiCheatTest");
                        Mini.isTrue(isScanner, "INV-01: forbidden '" + bad + "' in " + rel);
                    }
                }
                if (rel.startsWith("vulkan-bridge/")) {
                    for (String bad : FORBIDDEN_IN_VULKAN) {
                        if (text.contains(bad)) {
                            boolean isScanner = rel.contains("VulkanBridgeModule");
                            Mini.isTrue(isScanner, ":vulkan-bridge isolation: '" + bad + "' in " + rel);
                        }
                    }
                }
                if (rel.startsWith("core/")) {
                    for (String bad : FORBIDDEN_IN_CORE) {
                        Mini.isTrue(!text.contains(bad), ":core purity: '" + bad + "' in " + rel);
                    }
                }
                if (rel.startsWith("fabric-client/")) {
                    Mini.isTrue(!text.contains("net.minecraft.network"),
                            "fabric-client: no network package");
                }
            }
        }
    }

    static Path repoRoot() {
        Path p = Path.of(".").toAbsolutePath();
        for (int i = 0; i < 5; i++) {
            if (Files.exists(p.resolve("gradle/libs.versions.toml"))) {
                return p;
            }
            p = p.getParent();
        }
        return null;
    }
}
