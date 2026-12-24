package dev.rewind.core.memory;

import dev.rewind.core.config.RwEnums;

/**
 * Chooses the global memory profile (LOW / BALANCED / CREATOR) from the JVM
 * heap, the direct-memory ceiling and physical RAM (C10, C28, TC-F0-M2-05).
 *
 * Rule: the direct-memory ceiling wins over physical RAM. A JVM launched with
 * {@code -XX:MaxDirectMemorySize=384m} on a 16 GB machine still gets LOW,
 * because the capture pipeline allocates direct buffers.
 */
public final class GlobalMemoryBudgetManager {

    /** Probe surface, injectable for tests. */
    public interface Probe {
        long maxHeapBytes();

        long maxDirectBytes(); // <= 0 means unlimited/unknown

        long physicalRamBytes();
    }

    private final MemoryBudgets profile;
    private final Probe probe;

    public GlobalMemoryBudgetManager(Probe probe) {
        this.probe = probe;
        this.profile = choose(probe);
    }

    public static GlobalMemoryBudgetManager fromEnvironment() {
        return new GlobalMemoryBudgetManager(new JvmProbe());
    }

    public MemoryBudgets profile() {
        return profile;
    }

    public Probe probe() {
        return probe;
    }

    /** Explicit override resolution honoring config (AUTO | LOW | BALANCED | CREATOR). */
    public static MemoryBudgets resolve(RwEnums.MemoryProfile configured, Probe probe) {
        return switch (configured) {
            case LOW -> MemoryBudgets.LOW;
            case BALANCED -> MemoryBudgets.BALANCED;
            case CREATOR -> MemoryBudgets.CREATOR;
            case AUTO -> choose(probe);
        };
    }

    public static MemoryBudgets choose(Probe p) {
        long direct = p.maxDirectBytes();
        long ram = p.physicalRamBytes();
        long heap = p.maxHeapBytes();

        // Direct ceiling dominates: capture copies, preview ring and hot shadow
        // buffer are all direct allocations.
        if (direct > 0) {
            if (direct < 512L * 1024 * 1024) {
                return MemoryBudgets.LOW;
            }
            if (direct >= 2L * 1024 * 1024 * 1024 && ram >= 32L * 1024 * 1024 * 1024) {
                return MemoryBudgets.CREATOR;
            }
        }
        if (ram >= 32L * 1024 * 1024 * 1024 && heap >= 3L * 1024 * 1024 * 1024) {
            return MemoryBudgets.CREATOR;
        }
        if (ram <= 8L * 1024 * 1024 * 1024 || (direct > 0 && direct < 512L * 1024 * 1024)) {
            return MemoryBudgets.LOW;
        }
        return MemoryBudgets.BALANCED;
    }

    /** RAM hot-buffer MB to use for Shadow Rewind (config override 0 == auto). */
    public int shadowHotBufferMb(int configured) {
        return configured <= 0 ? profile.ramHotBufferMb() : configured;
    }

    /** JVM-backed probe used in production. */
    public static final class JvmProbe implements Probe {
        @Override
        public long maxHeapBytes() {
            return Runtime.getRuntime().maxMemory();
        }

        @Override
        public long maxDirectBytes() {
            try {
                Class<?> bits = Class.forName("java.nio.Bits");
                java.lang.reflect.Field f = bits.getDeclaredField("maxMemory");
                f.setAccessible(true);
                return f.getLong(null);
            } catch (Throwable t) {
                return -1; // unknown; fall back to RAM heuristics
            }
        }

        @Override
        public long physicalRamBytes() {
            try {
                java.lang.management.OperatingSystemMXBean os =
                        java.lang.management.ManagementFactory.getOperatingSystemMXBean();
                if (os instanceof com.sun.management.OperatingSystemMXBean sun) {
                    return sun.getTotalMemorySize();
                }
            } catch (Throwable ignored) {
                // fall through
            }
            return 0;
        }
    }
}
