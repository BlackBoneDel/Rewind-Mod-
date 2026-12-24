package dev.rewind.core.archive;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/**
 * LRU thumbnail cache bounded by the global memory budget (TC-F2-M3-04).
 * Cost accounting is per-thumbnail estimated bytes (width*height*4).
 */
public final class ThumbnailLruCache {

    private final long maxBytes;
    private long bytes;
    private final ReentrantLock lock = new ReentrantLock();
    private final Map<String, byte[]> data = new LinkedHashMap<>(16, 0.75f, true);

    public ThumbnailLruCache(long maxBytes) {
        this.maxBytes = Math.max(1024, maxBytes);
    }

    public static ThumbnailLruCache forBudget(dev.rewind.core.memory.MemoryBudgets budget) {
        return new ThumbnailLruCache(budget.thumbnailCacheMb() * 1024L * 1024L);
    }

    public void put(String key, byte[] png) {
        if (key == null || png == null || png.length > maxBytes) {
            return;
        }
        lock.lock();
        try {
            byte[] old = data.put(key, png);
            bytes += png.length - (old == null ? 0 : old.length);
            evictIfNeeded();
        } finally {
            lock.unlock();
        }
    }

    public byte[] get(String key) {
        lock.lock();
        try {
            return data.get(key);
        } finally {
            lock.unlock();
        }
    }

    public int size() {
        lock.lock();
        try {
            return data.size();
        } finally {
            lock.unlock();
        }
    }

    public long bytes() {
        lock.lock();
        try {
            return bytes;
        } finally {
            lock.unlock();
        }
    }

    private void evictIfNeeded() {
        var it = data.entrySet().iterator();
        while (bytes > maxBytes && it.hasNext()) {
            var e = it.next();
            bytes -= e.getValue().length;
            it.remove();
        }
    }
}
