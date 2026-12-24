package dev.rewind.core.timeline;

/**
 * Pure evaluators for keyframe curves (M3.2, TC-F3-M2-01): never NaN, never
 * Infinity, always defined on t in [0,1].
 */
public final class InterpolationMath {

    private InterpolationMath() {
    }

    public enum Curve {
        HOLD,
        LINEAR,
        EASE_IN,
        EASE_OUT,
        EASE_IN_OUT,
        CATMULL_ROM,
        CUBIC_BEZIER
    }

    /** Evaluate curve at t in [0,1] returning eased progress in [0,1]. */
    public static double evaluate(Curve curve, double t) {
        if (t < 0) {
            t = 0;
        }
        if (t > 1) {
            t = 1;
        }
        if (Double.isNaN(t) || Double.isInfinite(t)) {
            return 0;
        }
        return switch (curve) {
            case HOLD -> 0.0d;
            case LINEAR -> t;
            case EASE_IN -> t * t;
            case EASE_OUT -> 1.0d - (1.0d - t) * (1.0d - t);
            case EASE_IN_OUT -> t < 0.5 ? 2.0d * t * t : 1.0d - 2.0d * (1.0d - t) * (1.0d - t);
            case CATMULL_ROM -> catmullRom(t);
            case CUBIC_BEZIER -> cubicBezier(t, 0.25d, 0.1d, 0.25d, 1.0d);
        };
    }

    /** Centripetal-ish Catmull-Rom easing approximation on the unit interval. */
    private static double catmullRom(double t) {
        double p0 = 0.0d;
        double p1 = 0.3d;
        double p2 = 0.7d;
        double p3 = 1.0d;
        double t2 = t * t;
        double t3 = t2 * t;
        return 0.5d * ((2.0d * p1)
                + (-p0 + p2) * t
                + (2.0d * p0 - 5.0d * p1 + 4.0d * p2 - p3) * t2
                + (-p0 + 3.0d * p1 - 3.0d * p2 + p3) * t3);
    }

    /** Cubic bezier with control points on both axes; solved by bisection (robust). */
    public static double cubicBezier(double t, double x1, double y1, double x2, double y2) {
        double x = t;
        for (int i = 0; i < 32; i++) {
            double bx = bezier(x, x1, x2);
            double diff = bx - t;
            if (Math.abs(diff) < 1e-7) {
                break;
            }
            x -= diff * 0.5d;
        }
        return bezier(x, y1, y2);
    }

    private static double bezier(double t, double c1, double c2) {
        double u = 1.0d - t;
        return 3.0d * u * u * t * c1 + 3.0d * u * t * t * c2 + t * t * t;
    }

    /** Linear interpolation with clamped t. */
    public static double lerp(double a, double b, double t) {
        if (Double.isNaN(t)) {
            return a;
        }
        return a + (b - a) * Math.max(0, Math.min(1, t));
    }

    /**
     * Angle unwrapping for camera paths (TC-F3-M3B-01): the shortest path
     * between +175 and -175 is +10 degrees, not -350.
     */
    public static double unwrapAngleDelta(double fromDeg, double toDeg) {
        double d = (toDeg - fromDeg) % 360.0d;
        if (d > 180.0d) {
            d -= 360.0d;
        }
        if (d < -180.0d) {
            d += 360.0d;
        }
        return d;
    }

    public static double unwrapAngleSeries(double fromDeg, double toDeg, double t) {
        return fromDeg + unwrapAngleDelta(fromDeg, toDeg) * Math.max(0, Math.min(1, t));
    }
}
