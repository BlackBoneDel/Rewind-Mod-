package dev.rewind.core.util;

/**
 * Deterministic monotonic clock for unit tests (M0.4 level 1). Production
 * uses System.nanoTime(); tests advance time explicitly so every timing
 * behavior is reproducible.
 */
public final class FakeMonotonicClock {

    private long nowUs;
    private long wallNowMs;

    public FakeMonotonicClock(long startUs, long startWallMs) {
        this.nowUs = startUs;
        this.wallNowMs = startWallMs;
    }

    public static FakeMonotonicClock atZero() {
        return new FakeMonotonicClock(0L, 0L);
    }

    public long nowUs() {
        return nowUs;
    }

    public long wallNowMs() {
        return wallNowMs;
    }

    public void advanceUs(long deltaUs) {
        if (deltaUs < 0) {
            throw new IllegalArgumentException("monotonic clock cannot go backwards");
        }
        nowUs += deltaUs;
        wallNowMs += deltaUs / 1000;
    }

    public void advanceMs(long deltaMs) {
        advanceUs(deltaMs * 1000);
    }

    public void setWallMs(long wallMs) {
        this.wallNowMs = wallMs;
    }
}
