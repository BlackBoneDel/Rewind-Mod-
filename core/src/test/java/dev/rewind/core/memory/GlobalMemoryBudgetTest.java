package dev.rewind.core.memory;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F0-M2-05: LOW wins when MaxDirectMemorySize is small even with 16 GB RAM. */
public final class GlobalMemoryBudgetTest implements Case {
    @Override
    public void run() {
        final long GB = 1024L * 1024 * 1024;
        GlobalMemoryBudgetManager.Probe p16Direct384 = new Probe(4 * GB, 384L * 1024 * 1024, 16 * GB);
        Mini.eq(MemoryBudgets.LOW, GlobalMemoryBudgetManager.choose(p16Direct384),
                "TC-F0-M2-05: direct 384m forces LOW on a 16 GB machine");

        GlobalMemoryBudgetManager.Probe p8 = new Probe(4 * GB, 512L * 1024 * 1024, 8 * GB);
        Mini.eq(MemoryBudgets.LOW, GlobalMemoryBudgetManager.choose(p8), "8 GB RAM -> LOW");

        GlobalMemoryBudgetManager.Probe p16 = new Probe(4 * GB, 1L * GB, 16 * GB);
        Mini.eq(MemoryBudgets.BALANCED, GlobalMemoryBudgetManager.choose(p16), "16 GB -> BALANCED");

        GlobalMemoryBudgetManager.Probe p32 = new Probe(4 * GB, 2 * GB, 32 * GB);
        Mini.eq(MemoryBudgets.CREATOR, GlobalMemoryBudgetManager.choose(p32), "32 GB + 2G direct -> CREATOR");

        GlobalMemoryBudgetManager.Probe p64Direct = new Probe(1 * GB, 2 * GB, 64 * GB);
        Mini.eq(MemoryBudgets.CREATOR, GlobalMemoryBudgetManager.choose(p64Direct),
                "2 GB direct + 64 GB RAM -> CREATOR (direct rule ignores heap)");
        GlobalMemoryBudgetManager.Probe p64UnknownDirect = new Probe(1 * GB, -1, 64 * GB);
        Mini.eq(MemoryBudgets.BALANCED, GlobalMemoryBudgetManager.choose(p64UnknownDirect),
                "unknown direct + small heap caps at BALANCED");

        // budget numbers match plan §3.3
        Mini.eq(32, MemoryBudgets.LOW.capturePoolMb(), "LOW capture 32 MB");
        Mini.eq(64, MemoryBudgets.LOW.ramHotBufferMb(), "LOW hot 64 MB");
        Mini.eq(168, MemoryBudgets.LOW.totalMb(), "LOW total ~168 MB");
        Mini.eq(64, MemoryBudgets.BALANCED.capturePoolMb(), "BALANCED capture 64 MB");
        Mini.eq(192, MemoryBudgets.BALANCED.ramHotBufferMb(), "BALANCED hot 192 MB");
        Mini.eq(160, MemoryBudgets.CREATOR.capturePoolMb(), "CREATOR capture 160 MB (4K ready)");
        Mini.eq(512, MemoryBudgets.CREATOR.ramHotBufferMb(), "CREATOR hot 512 MB");

        // resolve() honors explicit overrides
        Mini.eq(MemoryBudgets.LOW, GlobalMemoryBudgetManager.resolve(
                dev.rewind.core.config.RwEnums.MemoryProfile.LOW, p32), "explicit LOW honored");
        Mini.eq(MemoryBudgets.CREATOR, GlobalMemoryBudgetManager.resolve(
                dev.rewind.core.config.RwEnums.MemoryProfile.CREATOR, p8), "explicit CREATOR honored (user choice)");

        // pool under budget refuses allocations instead of overshooting
        dev.rewind.core.capture.DirectBufferPool pool =
                dev.rewind.core.capture.DirectBufferPool.forProfile(MemoryBudgets.LOW);
        int acquired = 0;
        while (pool.acquire() != null) {
            acquired++;
        }
        Mini.gt(acquired, 0, "pool allocated at least one buffer");
        Mini.isTrue(pool.allocatedBytes() <= MemoryBudgets.LOW.capturePoolMb() * 1024L * 1024L,
                "pool never exceeds budget");
        Mini.gt(pool.refused(), 0, "pool refused beyond budget");
        Mini.gt(MemoryBudgets.LOW.capturePoolMb() * 1024L * 1024L / (double) acquired,
                2 * 1024 * 1024, "triple-PBO ring gets multiple buffers");
    }

    private record Probe(long heap, long direct, long ram) implements GlobalMemoryBudgetManager.Probe {
        @Override
        public long maxHeapBytes() {
            return heap;
        }

        @Override
        public long maxDirectBytes() {
            return direct;
        }

        @Override
        public long physicalRamBytes() {
            return ram;
        }
    }
}
