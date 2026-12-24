package dev.rewind.core.events;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F3-M1B-01: local event detection with cooldowns (client-only, INV-01). */
public final class LocalEventDetectorTest implements Case {
    @Override
    public void run() {
        LocalEventDetector d = LocalEventDetector.withDefaults(); // 2 s cooldown, -6 dBFS, 5 s rms

        // death fires
        Mini.isTrue(d.onDeath(0, "lava"), "death fires");
        // cooldown blocks immediate second event
        Mini.isTrue(!d.onDeath(1_000_000, "void"), "cooldown blocks 1 s later");
        Mini.isTrue(d.onDeath(3_000_000, "void"), "fires after 2 s cooldown");

        // advancement
        Mini.isTrue(d.onAdvancement(6_000_000, "Stone Age"), "advancement fires");
        Mini.isTrue(d.onDimensionChange(9_000_000, "minecraft:the_nether"), "dimension fires");

        // health drops: only when decreasing
        Mini.isTrue(!d.onHealth(12_000_000, 20.0), "initial health no event");
        Mini.isTrue(d.onHealth(13_000_000, 14.0), "health drop fires");
        Mini.isTrue(!d.onHealth(13_500_000, 14.0), "flat health no event");
        Mini.isTrue(!d.onHealth(13_600_000, 18.0), "health regain no event");

        // RMS loud sound with its own cooldown
        Mini.isTrue(d.onRms(20_000_000, -3.0), "loud sound fires");
        Mini.isTrue(!d.onRms(20_500_000, -3.0), "rms cooldown");
        Mini.isTrue(d.onRms(26_000_000, -3.0), "rms fires after 5 s");
        Mini.isTrue(!d.onRms(30_000_000, -20.0), "quiet sound ignored");

        // manual markers bypass cooldown
        Mini.isTrue(d.onManualMarker(20_100_000, "my mark"), "manual marker 1");
        Mini.isTrue(d.onManualMarker(20_200_000, "my mark 2"), "manual marker 2");
        Mini.eq(9, d.events().size(), "all events recorded");
        Mini.eq(LocalEventDetector.EventType.MANUAL_MARKER, d.events().get(d.events().size() - 1).type(),
                "manual marker type");

        // json export
        String json = d.toJsonArray();
        Mini.contains(json, "\"type\":\"DEATH\"", "json has death");
        Mini.contains(json, "\"label\":\"my mark\"", "json has marker");
        Mini.contains(json, "\"t\":", "json has timestamps");

        d.clear();
        Mini.eq(0, d.events().size(), "clear resets");
        Mini.isTrue(d.onDeath(0, "x"), "cooldown reset after clear");
    }
}
