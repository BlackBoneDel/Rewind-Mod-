package dev.rewind.core.memory;

/**
 * Budget numbers per profile (plan V4.0 §3.3).
 */
public enum MemoryBudgets {
    LOW(32, 64, 24, 48),
    BALANCED(64, 192, 48, 96),
    CREATOR(160, 512, 96, 256);

    private final int capturePoolMb;
    private final int ramHotBufferMb;
    private final int thumbnailCacheMb;
    private final int previewRingMb;

    MemoryBudgets(int capturePoolMb, int ramHotBufferMb, int thumbnailCacheMb, int previewRingMb) {
        this.capturePoolMb = capturePoolMb;
        this.ramHotBufferMb = ramHotBufferMb;
        this.thumbnailCacheMb = thumbnailCacheMb;
        this.previewRingMb = previewRingMb;
    }

    /** DirectBufferPool ceiling for GPU capture copies (MB). */
    public int capturePoolMb() {
        return capturePoolMb;
    }

    /** Shadow rewind hot ring kept in RAM (MB). */
    public int ramHotBufferMb() {
        return ramHotBufferMb;
    }

    /** Gallery thumbnail LRU budget (MB). */
    public int thumbnailCacheMb() {
        return thumbnailCacheMb;
    }

    /** Editor preview decoded-frame ring budget (MB). */
    public int previewRingMb() {
        return previewRingMb;
    }

    /** Sum of all budgets — the estimated worst-case extra heap+direct footprint. */
    public int totalMb() {
        return capturePoolMb + ramHotBufferMb + thumbnailCacheMb + previewRingMb;
    }
}
