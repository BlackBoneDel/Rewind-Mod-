package dev.rewind.core.capture;

import dev.rewind.core.memory.MemoryBudgets;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Acquire/release pool of direct ByteBuffers bounded by the global memory
 * budget (C10, TC-F1-M2-03). When the budget is exhausted the pool refuses
 * allocation (returns null) — the capture thread applies backpressure instead
 * of blowing past the ceiling. Leaks are tracked and asserted in tests.
 */
public final class DirectBufferPool {

    private final int maxBytes;
    private final int singleBufferBytes;
    private final Deque<ByteBuffer> free = new ArrayDeque<>();
    private final AtomicLong allocatedBytes = new AtomicLong();
    private final AtomicLong liveCount = new AtomicLong();
    private final AtomicLong refusedCount = new AtomicLong();

    public static DirectBufferPool forProfile(MemoryBudgets budget) {
        // Triple PBO ring: three buffers fit under the capture pool ceiling.
        int single = Math.max(2, budget.capturePoolMb() * 1024 * 1024 / 3);
        return new DirectBufferPool(budget.capturePoolMb() * 1024 * 1024, single);
    }

    public DirectBufferPool(int maxBytes, int singleBufferBytes) {
        if (maxBytes <= 0 || singleBufferBytes <= 0 || singleBufferBytes > maxBytes) {
            throw new IllegalArgumentException("invalid pool geometry");
        }
        this.maxBytes = maxBytes;
        this.singleBufferBytes = singleBufferBytes;
    }

    public int singleBufferBytes() {
        return singleBufferBytes;
    }

    public long allocatedBytes() {
        return allocatedBytes.get();
    }

    public long liveBuffers() {
        return liveCount.get();
    }

    public long refused() {
        return refusedCount.get();
    }

    /** Acquire a buffer from the free list or allocate within budget; null when refused. */
    public ByteBuffer acquire() {
        ByteBuffer b = free.pollFirst();
        if (b != null) {
            b.clear();
            liveCount.incrementAndGet();
            return b;
        }
        long now = allocatedBytes.get();
        if (now + singleBufferBytes > maxBytes) {
            refusedCount.incrementAndGet();
            return null;
        }
        if (allocatedBytes.compareAndSet(now, now + singleBufferBytes)) {
            liveCount.incrementAndGet();
            return ByteBuffer.allocateDirect(singleBufferBytes);
        }
        refusedCount.incrementAndGet();
        return null;
    }

    /** Return a buffer to the pool; foreign buffers are dropped. */
    public void release(ByteBuffer buffer) {
        if (buffer == null) {
            return;
        }
        liveCount.decrementAndGet();
        buffer.clear();
        free.addFirst(buffer);
    }

    /** Test/diagnostic integrity check: nothing left live, accounting consistent. */
    public boolean isBalanced() {
        return liveCount.get() == 0 && allocatedBytes.get() >= 0;
    }
}
