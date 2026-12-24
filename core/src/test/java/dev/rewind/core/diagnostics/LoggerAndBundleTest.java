package dev.rewind.core.diagnostics;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F0-M3-05: anonymization, rate limiting, bundle cleanliness. */
public final class LoggerAndBundleTest implements Case {
    @Override
    public void run() {
        // anonymization
        Mini.eq("<USER>/saves", RewindLogger.anonymize("/home/johndoe/games/mc/saves"),
                "user path anonymized (username dropped)");
        Mini.notContains(RewindLogger.anonymize("/home/johndoe/games/mc/saves"), "johndoe",
                "username never appears");
        Mini.eq("connected to <IP>", RewindLogger.anonymize("connected to 192.168.1.100"),
                "ipv4 anonymized");
        Mini.eq("addr <IP6>", RewindLogger.anonymize("addr 2001:db8::1"), "ipv6 anonymized");
        Mini.eq("server=<ANON>", RewindLogger.anonymize("server=mc.hypixel.net:25565"),
                "server label anonymized");
        Mini.contains(RewindLogger.anonymize("C:\\Users\\bob\\secret.txt"), "<PATH>",
                "windows path anonymized");
        Mini.eq("plain message", RewindLogger.anonymize("plain message"), "clean message untouched");

        // rate limiting
        RewindLogger logger = new RewindLogger();
        for (int i = 0; i < 20; i++) {
            logger.warn("capture", "frame drop " + i);
        }
        Mini.eq(5, logger.recentEvents().size(), "rate limit keeps first 5 per window");
        Mini.eqLong(15, logger.suppressedCount(), "suppressed counted");
        for (int i = 0; i < 3; i++) {
            logger.info("audio", "buffer ok");
        }
        Mini.eq(8, logger.recentEvents().size(), "different category unaffected");

        // ring buffer of last 100 (distinct categories bypass the per-category
        // rate limit so every event is stored)
        RewindLogger big = new RewindLogger();
        for (int i = 0; i < 150; i++) {
            big.info("cat-" + i, "event " + i);
        }
        Mini.eq(100, big.recentEvents().size(), "ring buffer capped at 100");
        Mini.contains(big.recentEvents().get(99).message(), "event 149", "newest kept");
        Mini.contains(big.recentEvents().get(0).message(), "event 50", "oldest evicted correctly");

        // bundle builder (TC-F0-M3-05)
        DiagnosticBundleBuilder builder = new DiagnosticBundleBuilder(
                new DiagnosticBundleBuilder.EnvironmentInfo("LINUX", "NVIDIA GeForce RTX 4080",
                        "BALANCED", false, "LGPL_RECOMMENDED", "0.0.1-alpha", false), logger);
        builder.addFinding("sodium: primary GL stack");
        builder.addFinding("replaymod: CONFLICT");
        String bundle = builder.build();
        Mini.contains(bundle, "RewindAnything Diagnostic Bundle", "bundle header");
        Mini.contains(bundle, "NVIDIA GeForce RTX 4080", "gpu info");
        Mini.contains(bundle, "memoryProfile: BALANCED", "memory profile");
        Mini.contains(bundle, "ffmpegChannel: LGPL_RECOMMENDED", "ffmpeg channel");
        Mini.contains(bundle, "replaymod: CONFLICT", "finding included");
        Mini.isTrue(DiagnosticBundleBuilder.isClean(bundle), "bundle has no IPs or paths");
        Mini.isTrue(!DiagnosticBundleBuilder.isClean("call 10.0.0.1 now"), "IP detected as dirty");
        Mini.isTrue(!DiagnosticBundleBuilder.isClean("C:\\Users\\bob\\x"), "windows path dirty");
        Mini.isTrue(!DiagnosticBundleBuilder.isClean(null), "null dirty");

        // conflict scanner
        var findings = ModConflictScanner.scan(java.util.List.of(
                "sodium", "lithium", "iris", "vulkanmod", "voicechat", "plasmovoice", "replaymod",
                "flashback", "recordable", " JEI "));
        Mini.eq(10, findings.size(), "all mods classified");
        Mini.isTrue(findings.stream().anyMatch(f ->
                        f.category() == ModConflictScanner.Category.RECORDER_CONFLICT
                                && f.severity() == ModConflictScanner.Severity.CRITICAL),
                "ReplayMod flagged CRITICAL");
        Mini.isTrue(findings.stream().anyMatch(f ->
                        f.modId().equals("sodium")), "sodium INFO");
        Mini.isTrue(findings.stream().anyMatch(f ->
                        f.category() == ModConflictScanner.Category.GRAPHICS_VULKAN
                                && f.severity() == ModConflictScanner.Severity.WARNING),
                "VulkanMod WARNING");
        Mini.isTrue(ModConflictScanner.hasCriticalConflicts(findings), "critical conflicts detected");
        Mini.isTrue(!ModConflictScanner.hasCriticalConflicts(ModConflictScanner.scan(
                java.util.List.of("sodium", "iris"))), "no false criticals");
    }
}
