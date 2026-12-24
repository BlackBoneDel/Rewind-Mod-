package dev.rewind.core.timeline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Animatable keyframe track (M3.2): sorted keys, curve interpolation, HOLD
 * semantics, no NaN output ever. Doubles only — booleans map to 0/1.
 */
public final class KeyframeTrack {

    /** One keyframe: time (us) and value. */
    public record Key(long timeUs, double value, InterpolationMath.Curve curveToNext) {
    }

    private final List<Key> keys = new ArrayList<>();

    public void addKey(long timeUs, double value, InterpolationMath.Curve curve) {
        if (curve == null) {
            curve = InterpolationMath.Curve.LINEAR;
        }
        int idx = 0;
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i).timeUs() < timeUs) {
                idx = i + 1;
            }
        }
        keys.add(idx, new Key(timeUs, value, curve));
    }

    public List<Key> keys() {
        return Collections.unmodifiableList(keys);
    }

    public int size() {
        return keys.size();
    }

    /** Evaluate at t (us). Before first key: first value; after last: last value (HOLD). */
    public double evaluate(long timeUs) {
        if (keys.isEmpty()) {
            return 0.0d;
        }
        if (timeUs <= keys.get(0).timeUs()) {
            return keys.get(0).value();
        }
        Key last = keys.get(keys.size() - 1);
        if (timeUs >= last.timeUs()) {
            return last.value();
        }
        for (int i = 0; i < keys.size() - 1; i++) {
            Key a = keys.get(i);
            Key b = keys.get(i + 1);
            if (timeUs >= a.timeUs() && timeUs <= b.timeUs()) {
                double span = b.timeUs() - a.timeUs();
                double t = span <= 0 ? 1.0d : (timeUs - a.timeUs()) / span;
                double eased = InterpolationMath.evaluate(a.curveToNext(), t);
                double v = InterpolationMath.lerp(a.value(), b.value(), eased);
                if (Double.isNaN(v) || Double.isInfinite(v)) {
                    return a.value();
                }
                return v;
            }
        }
        return last.value();
    }

    /** Clamp all key values into [min,max] (used by BlurBox etc.). */
    public void clampValues(double min, double max) {
        for (int i = 0; i < keys.size(); i++) {
            Key k = keys.get(i);
            double v = Math.max(min, Math.min(max, k.value()));
            keys.set(i, new Key(k.timeUs(), v, k.curveToNext()));
        }
    }
}
