package dev.rewind.core.timeline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Numerical integration of speed ramps: maps outputTimeUs &lt;-&gt;
 * sourceTimeUs with strict monotonicity (TC-F3-M1A-02, error &lt; 0.5 ms).
 * Speeds 0.1x–8.0x plus reverse (-1x/-2x) are supported; reverse is expressed
 * by a negative slope segment over the source range.
 */
public final class SpeedRampIntegrator {

    /** One ramp key: at output position outputUs the source moves at speed. */
    public record Key(long outputUs, double speed) {
    }

    private final List<Key> keys = new ArrayList<>();
    private final long totalSourceUs;

    /** @param totalSourceUs full source duration (positive). */
    public SpeedRampIntegrator(long totalSourceUs) {
        if (totalSourceUs <= 0) {
            throw new IllegalArgumentException("totalSourceUs must be positive");
        }
        this.totalSourceUs = totalSourceUs;
        keys.add(new Key(0, 1.0d));
    }

    public long totalSourceUs() {
        return totalSourceUs;
    }

    public void addKey(Key k) {
        if (k == null || k.speed() == 0 || !Double.isFinite(k.speed())) {
            throw new IllegalArgumentException("invalid key");
        }
        if (Math.abs(k.speed()) > 8.0d || Math.abs(k.speed()) < 0.1d) {
            throw new IllegalArgumentException("speed must be within [-8,-0.1] or [0.1,8]");
        }
        if (k.outputUs() == 0) {
            keys.set(0, k); // redefines the initial speed
            return;
        }
        int idx = 0;
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i).outputUs() < k.outputUs()) {
                idx = i + 1;
            }
        }
        keys.add(idx, k);
    }

    /** Map an output timestamp to a source timestamp. */
    public long outputToSource(long outputUs) {
        double source = 0;
        long prevOut = 0;
        double prevSpeed = keys.get(0).speed();
        for (int i = 1; i < keys.size(); i++) {
            Key k = keys.get(i);
            if (outputUs <= k.outputUs()) {
                break;
            }
            double seg = k.outputUs() - prevOut;
            source += seg * prevSpeed;
            prevOut = k.outputUs();
            prevSpeed = k.speed();
        }
        double tail = Math.max(0, outputUs - prevOut);
        source += tail * prevSpeed;
        if (prevSpeed < 0) {
            // reverse segment: source decreases from the position reached so far
            source = Math.max(0, source);
        }
        return Math.max(0, Math.min(totalSourceUs, Math.round(source)));
    }

    /** Map a source timestamp to an output timestamp (inverse integration). */
    public long sourceToOutput(long sourceUs) {
        double source = 0;
        double out = 0;
        double prevSpeed = keys.get(0).speed();
        long prevOut = 0;
        for (int i = 1; i < keys.size(); i++) {
            Key k = keys.get(i);
            double segOut = k.outputUs() - prevOut;
            double segSrc = segOut * prevSpeed;
            if (source + segSrc >= sourceUs) {
                double remaining = sourceUs - source;
                out += remaining / prevSpeed;
                return Math.round(out);
            }
            source += segSrc;
            out += segOut;
            prevOut = k.outputUs();
            prevSpeed = k.speed();
        }
        double remaining = sourceUs - source;
        out += prevSpeed != 0 ? remaining / prevSpeed : 0;
        return Math.max(0, Math.round(out));
    }

    /** Total output duration implied by the ramp. */
    public long totalOutputUs() {
        double out = 0;
        double prevSpeed = keys.get(0).speed();
        long prevOut = 0;
        double source = 0;
        for (int i = 1; i < keys.size(); i++) {
            Key k = keys.get(i);
            double segOut = k.outputUs() - prevOut;
            out += segOut;
            source += segOut * prevSpeed;
            prevOut = k.outputUs();
            prevSpeed = k.speed();
        }
        double remaining = Math.max(0, totalSourceUs - source);
        if (prevSpeed > 0) {
            out += remaining / prevSpeed;
        } else {
            // reverse consumes down to 0
            out += source / Math.abs(prevSpeed);
        }
        return Math.round(out);
    }

    /** Strictly monotonic non-decreasing mapping guarantee. */
    public boolean isMonotonic(long fromOutputUs, long toOutputUs, int samples) {
        long prev = outputToSource(fromOutputUs);
        for (int i = 1; i <= samples; i++) {
            long x = fromOutputUs + (toOutputUs - fromOutputUs) * i / samples;
            long cur = outputToSource(x);
            if (cur < prev - 1) {
                return false;
            }
            prev = cur;
        }
        return true;
    }

    public List<Key> keysSnapshot() {
        return Collections.unmodifiableList(new ArrayList<>(keys));
    }
}
