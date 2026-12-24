package dev.rewind.core.timeline;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F3-M2-01: curves never NaN/Infinity; hold/linear semantics; angle unwrap. */
public final class KeyframeAndInterpolationTest implements Case {
    @Override
    public void run() {
        // curve behavior
        Mini.eq(0.0d, InterpolationMath.evaluate(InterpolationMath.Curve.HOLD, 0.5),
                "HOLD always 0");
        Mini.eq(0.0d, InterpolationMath.evaluate(InterpolationMath.Curve.LINEAR, 0), "linear 0");
        Mini.eq(1.0d, InterpolationMath.evaluate(InterpolationMath.Curve.LINEAR, 1), "linear 1");
        Mini.near(0.25d, InterpolationMath.evaluate(InterpolationMath.Curve.EASE_IN, 0.5), 0.001d,
                "ease_in 0.5 = 0.25");
        Mini.near(0.75d, InterpolationMath.evaluate(InterpolationMath.Curve.EASE_OUT, 0.5), 0.001d,
                "ease_out 0.5 = 0.75");
        Mini.near(0.5d, InterpolationMath.evaluate(InterpolationMath.Curve.EASE_IN_OUT, 0.5), 0.001d,
                "ease_in_out symmetric at 0.5");
        Mini.near(0.5d, InterpolationMath.evaluate(InterpolationMath.Curve.CATMULL_ROM, 0.5), 0.1d,
                "catmull_rom centered");
        Mini.eq(0.0d, InterpolationMath.evaluate(InterpolationMath.Curve.CUBIC_BEZIER, 0),
                "bezier 0 -> 0");
        Mini.eq(1.0d, InterpolationMath.evaluate(InterpolationMath.Curve.CUBIC_BEZIER, 1),
                "bezier 1 -> 1");
        Mini.near(0.80d, InterpolationMath.evaluate(InterpolationMath.Curve.CUBIC_BEZIER, 0.5), 0.05d,
                "bezier (ease controls) strongly advanced at 0.5");
        // no NaN/Inf for any curve and t
        for (InterpolationMath.Curve c : InterpolationMath.Curve.values()) {
            for (double t = -0.5; t <= 1.5; t += 0.01) {
                double v = InterpolationMath.evaluate(c, t);
                Mini.isTrue(!Double.isNaN(v) && !Double.isInfinite(v), "finite: " + c + " t=" + t);
                Mini.isTrue(v >= 0 && v <= 1.0000001, "bounded: " + c + " t=" + t);
            }
        }

        // angle unwrap (TC-F3-M3B-01)
        Mini.near(10.0d, InterpolationMath.unwrapAngleDelta(175, -175), 0.001d,
                "TC-F3-M3B-01: +175 -> -175 = +10 deg");
        Mini.near(-10.0d, InterpolationMath.unwrapAngleDelta(-175, 175), 0.001d, "reverse = -10 deg");
        Mini.near(90.0d, InterpolationMath.unwrapAngleDelta(0, 90), 0.001d, "quarter turn");
        Mini.near(0.0d, InterpolationMath.unwrapAngleDelta(45, 405), 0.001d, "mod 360");
        Mini.near(180.0d, InterpolationMath.unwrapAngleSeries(175, -175, 0.5), 0.01d,
                "interpolated through shortest path (+180 midpoint)");
        Mini.near(185.0d, InterpolationMath.unwrapAngleSeries(175, -175, 1.0), 0.001d,
                "series end (185 == -175 mod 360)");

        // keyframe track
        KeyframeTrack zoom = new KeyframeTrack();
        zoom.addKey(0, 1.0d, InterpolationMath.Curve.LINEAR);
        zoom.addKey(2_000_000, 2.0d, InterpolationMath.Curve.EASE_IN_OUT);
        Mini.near(1.0d, zoom.evaluate(0), 0.001d, "start value");
        Mini.near(2.0d, zoom.evaluate(2_000_000), 0.001d, "end value");
        Mini.near(1.5d, zoom.evaluate(1_000_000), 0.001d, "midpoint linear");
        Mini.near(1.0d, zoom.evaluate(-100), 0.001d, "before start holds");
        Mini.near(2.0d, zoom.evaluate(9_999_999), 0.001d, "after end holds");
        Mini.eq(2, zoom.size(), "two keys");
        Mini.near(1.25d, zoom.evaluate(500_000), 0.01d, "quarter point");
        zoom.clampValues(1.0d, 1.5d);
        Mini.near(1.5d, zoom.evaluate(2_000_000), 0.001d, "clamped values");
        Mini.eq(0.0d, new KeyframeTrack().evaluate(100), "empty track -> 0");
        zoom.addKey(1_000_000, 99, null); // null curve defaults LINEAR
        Mini.isTrue(zoom.keys().get(1).curveToNext() == InterpolationMath.Curve.LINEAR,
                "null curve defaults");
    }
}
