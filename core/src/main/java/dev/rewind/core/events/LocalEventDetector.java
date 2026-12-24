package dev.rewind.core.events;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-local event detection for auto-markers (Q44, M3.1B, INV-01): every
 * signal is read from local client state — death screen, advancements,
 * dimension change, health drops and audio RMS peaks. NO network packets are
 * read, ever.
 */
public final class LocalEventDetector {

    public enum EventType {
        DEATH,
        ADVANCEMENT,
        DIMENSION_CHANGE,
        HEALTH_DROP,
        LOUD_SOUND,
        MANUAL_MARKER
    }

    /** One detected event (timestamp is recording-timeline microseconds). */
    public record Event(EventType type, long timestampUs, String label, double strength) {
    }

    private final long cooldownUs;
    private final double rmsThresholdDb;
    private final long rmsCooldownUs;
    private long lastEventUs = Long.MIN_VALUE;
    private long lastRmsEventUs = Long.MIN_VALUE;
    private final List<Event> events = new ArrayList<>();
    private double lastHealth = -1.0d;

    public LocalEventDetector(long cooldownUs, double rmsThresholdDb, long rmsCooldownUs) {
        this.cooldownUs = Math.max(0, cooldownUs);
        this.rmsThresholdDb = rmsThresholdDb;
        this.rmsCooldownUs = rmsCooldownUs;
    }

    public static LocalEventDetector withDefaults() {
        return new LocalEventDetector(2_000_000L, -6.0d, 5_000_000L);
    }

    public List<Event> events() {
        return List.copyOf(events);
    }

    public void clear() {
        events.clear();
        lastEventUs = Long.MIN_VALUE;
        lastRmsEventUs = Long.MIN_VALUE;
        lastHealth = -1.0d;
    }

    /** Death screen shown. */
    public boolean onDeath(long nowUs, String cause) {
        return accept(nowUs, EventType.DEATH, cause == null ? "death" : cause, 1.0d);
    }

    /** Advancement toast. */
    public boolean onAdvancement(long nowUs, String title) {
        return accept(nowUs, EventType.ADVANCEMENT, title, 1.0d);
    }

    /** Dimension change (ClientLevel.dimension()). */
    public boolean onDimensionChange(long nowUs, String dimensionKey) {
        return accept(nowUs, EventType.DIMENSION_CHANGE, dimensionKey, 1.0d);
    }

    /** Player health polling; detects drops with cooldown (M3.1B). */
    public boolean onHealth(long nowUs, double health) {
        boolean fired = false;
        if (lastHealth >= 0 && health < lastHealth && health > 0) {
            fired = accept(nowUs, EventType.HEALTH_DROP,
                    String.format("hp %.1f->%.1f", lastHealth, health), lastHealth - health);
        }
        lastHealth = health;
        return fired;
    }

    /** Audio RMS level in dBFS; fires when above threshold. */
    public boolean onRms(long nowUs, double dbfs) {
        if (dbfs >= rmsThresholdDb) {
            if (lastRmsEventUs == Long.MIN_VALUE
                    || nowUs - lastRmsEventUs >= rmsCooldownUs) {
                lastRmsEventUs = nowUs;
                return accept(nowUs, EventType.LOUD_SOUND, String.format("%.1f dBFS", dbfs), dbfs);
            }
        }
        return false;
    }

    /** Manual marker key (M) — always accepted, bypasses cooldown. */
    public boolean onManualMarker(long nowUs, String label) {
        events.add(new Event(EventType.MANUAL_MARKER, nowUs, label == null ? "marker" : label, 0));
        return true;
    }

    private boolean accept(long nowUs, EventType type, String label, double strength) {
        if (lastEventUs != Long.MIN_VALUE && nowUs - lastEventUs < cooldownUs) {
            return false; // cooldown active
        }
        lastEventUs = nowUs;
        events.add(new Event(type, nowUs, label, strength));
        return true;
    }

    /** Export as a compact JSON array string for cache/events.zst staging. */
    public String toJsonArray() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < events.size(); i++) {
            Event e = events.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"type\":\"").append(e.type().name())
                    .append("\",\"t\":").append(e.timestampUs())
                    .append(",\"label\":\"").append(e.label().replace("\"", ""))
                    .append("\"}");
        }
        return sb.append(']').toString();
    }
}
