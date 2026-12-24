package dev.rewind.core.audio;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds safe `atempo` chains for variable speed playback/export (Q49,
 * TC-F4-M1-01). A single atempo stage only supports [0.5, 2.0]; anything
 * outside must be decomposed into a chain whose product equals the target
 * speed within 1e-4.
 */
public final class AtempoChainBuilder {

    private static final double MIN = 0.5d;
    private static final double MAX = 2.0d;

    private AtempoChainBuilder() {
    }

    /**
     * Decompose a target speed into atempo stage values, each within [0.5, 2.0].
     * Returns an empty list for speed 1.0 (no filter needed).
     */
    public static List<Double> chainFor(double speed) {
        List<Double> chain = new ArrayList<>();
        if (!Double.isFinite(speed) || speed <= 0) {
            throw new IllegalArgumentException("speed must be finite and > 0");
        }
        if (Math.abs(speed - 1.0d) < 1e-9) {
            return chain;
        }
        double remaining = speed;
        // Scale up first (speeds > 2), then down.
        while (remaining > MAX + 1e-12) {
            chain.add(MAX);
            remaining /= MAX;
        }
        while (remaining < MIN - 1e-12) {
            chain.add(MIN);
            remaining /= MIN;
        }
        if (Math.abs(remaining - 1.0d) > 1e-9) {
            chain.add(remaining);
        }
        return chain;
    }

    /** Product of the chain (target speed). */
    public static double product(List<Double> chain) {
        double p = 1.0d;
        for (double d : chain) {
            p *= d;
        }
        return p;
    }

    /** Every stage inside [0.5, 2.0]? */
    public static boolean allStagesInRange(List<Double> chain) {
        for (double d : chain) {
            if (d < MIN - 1e-9 || d > MAX + 1e-9) {
                return false;
            }
        }
        return true;
    }

    /** Filter graph string, e.g. "atempo=2.0,atempo=2.0,atempo=2.0". */
    public static String toFilterString(List<Double> chain) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chain.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append("atempo=").append(String.format("%.6f", chain.get(i)));
        }
        return sb.toString();
    }

    /** Reverse playback audio policy (Q49): MUTE or VHS_REVERSE (areverse). */
    public static String reverseFilter(dev.rewind.core.config.RwEnums.ReverseAudio mode) {
        return switch (mode) {
            case MUTE -> "anull"; // consumer drops the track entirely
            case VHS_REVERSE -> "areverse";
        };
    }
}
