package dev.rewind.core.capture;

import dev.rewind.core.memory.MemoryBudgets;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.nio.ByteBuffer;

/** TC-F1-M2-03: budget-respecting pool, zero leaks, release->reuse. */
public final class DirectBufferPoolTest implements Case {
    @Override
    public void run() {
        DirectBufferPool pool = new DirectBufferPool(4 * 1024 * 1024, 1024 * 1024);
        ByteBuffer a = pool.acquire();
        ByteBuffer b = pool.acquire();
        ByteBuffer c = pool.acquire();
        ByteBuffer d = pool.acquire();
        ByteBuffer fifth = pool.acquire();
        Mini.eqLong(4 * 1024 * 1024, pool.allocatedBytes(), "4 x 1MB allocated");
        Mini.isTrue(d != null, "4th buffer within budget");
        Mini.isTrue(fifth == null, "5th buffer refused (budget)");
        Mini.eqLong(1, pool.refused(), "refusal counted");

        pool.release(b);
        ByteBuffer e = pool.acquire();
        Mini.isTrue(e != null, "released buffer reused");
        Mini.eqLong(4 * 1024 * 1024, pool.allocatedBytes(), "no new allocation after reuse");

        pool.release(a);
        pool.release(c);
        pool.release(d);
        pool.release(e);
        Mini.isTrue(pool.isBalanced(), "pool balanced after releases");
        Mini.eqLong(0, pool.liveBuffers(), "no live buffers left (0 leaks)");

        // profile pools
        DirectBufferPool low = DirectBufferPool.forProfile(MemoryBudgets.LOW);
        Mini.eqLong(MemoryBudgets.LOW.capturePoolMb() * 1024L * 1024L / 3, low.singleBufferBytes(),
                "LOW single buffer = pool/3 (triple PBO)");
        DirectBufferPool creator = DirectBufferPool.forProfile(MemoryBudgets.CREATOR);
        Mini.eqLong(MemoryBudgets.CREATOR.capturePoolMb() * 1024L * 1024L / 3, creator.singleBufferBytes(),
                "CREATOR single buffer");

        Mini.throwsA(() -> new DirectBufferPool(0, 1), IllegalArgumentException.class, "bad pool geometry");
        Mini.throwsA(() -> new DirectBufferPool(1024, 2048), IllegalArgumentException.class,
                "single > max rejected");
        Mini.isTrue(pool.acquire() != null, "reacquire after balance");
        pool.release(pool.acquire());
    }
}
