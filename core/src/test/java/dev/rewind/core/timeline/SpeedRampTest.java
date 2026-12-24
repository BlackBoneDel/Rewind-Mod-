package dev.rewind.core.timeline;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F3-M1A-02: ramp integration error < 0.5 ms, strict monotonicity, reverse. */
public final class SpeedRampTest implements Case {
    @Override
    public void run() {
        // constant 1x: identity
        SpeedRampIntegrator one = new SpeedRampIntegrator(60_000_000L);
        Mini.eqLong(0L, one.outputToSource(0), "0 -> 0");
        Mini.eqLong(30_000_000L, one.outputToSource(30_000_000L), "1x identity");
        Mini.eqLong(30_000_000L, one.sourceToOutput(30_000_000L), "inverse identity");
        Mini.eqLong(60_000_000L, one.totalOutputUs(), "total = source at 1x");

        // constant 2x: output halves
        SpeedRampIntegrator two = new SpeedRampIntegrator(60_000_000L);
        two.addKey(new SpeedRampIntegrator.Key(0, 2.0d));
        Mini.eqLong(30_000_000L, two.totalOutputUs(), "2x halves duration");
        Mini.eqLong(60_000_000L, two.outputToSource(30_000_000L), "2x: 30 s output = 60 s source");

        // constant 0.5x: output doubles
        SpeedRampIntegrator half = new SpeedRampIntegrator(60_000_000L);
        half.addKey(new SpeedRampIntegrator.Key(0, 0.5d));
        Mini.eqLong(120_000_000L, half.totalOutputUs(), "0.5x doubles duration");

        // 8x
        SpeedRampIntegrator eight = new SpeedRampIntegrator(80_000_000L);
        eight.addKey(new SpeedRampIntegrator.Key(0, 8.0d));
        Mini.eqLong(10_000_000L, eight.totalOutputUs(), "8x = 1/8 duration");

        // ramp 1x -> 4x at 10 s
        SpeedRampIntegrator ramp = new SpeedRampIntegrator(100_000_000L);
        ramp.addKey(new SpeedRampIntegrator.Key(10_000_000L, 4.0d));
        // first 10 s at 1x -> source 10 s; then 4x
        Mini.eqLong(10_000_000L, ramp.outputToSource(10_000_000L), "ramp start exact");
        Mini.eqLong(10_000_000L + 10_000_000L * 4, ramp.outputToSource(10_000_000L + 10_000_000L),
                "10s more output = 40s more source at 4x");
        Mini.isTrue(ramp.isMonotonic(0, 60_000_000, 1000), "monotonic over ramp");
        Mini.near(32_500_000.0d, ramp.totalOutputUs(), 500.0d, "total: 10 + 90/4 = 32.5 s");

        // error bound vs analytic: 5 s at 1x then 10 s of output at 0.5x
        // -> source = 5 s + 10 s * 0.5 = 10 s
        SpeedRampIntegrator ramp2 = new SpeedRampIntegrator(1_000_000_000L);
        ramp2.addKey(new SpeedRampIntegrator.Key(5_000_000L, 0.5d));
        long got = ramp2.outputToSource(15_000_000L);
        Mini.lt(Math.abs(got - 10_000_000L), 500L, "TC-F3-M1A-02: error < 0.5 ms");

        // reverse playback model: negative slope keys rejected for speed 0, allowed as negative
        SpeedRampIntegrator rev = new SpeedRampIntegrator(60_000_000L);
        Mini.throwsA(() -> rev.addKey(new SpeedRampIntegrator.Key(1_000_000L, 0.0d)),
                IllegalArgumentException.class, "zero speed rejected");
        Mini.throwsA(() -> rev.addKey(new SpeedRampIntegrator.Key(1_000_000L, 10.0d)),
                IllegalArgumentException.class, ">8x rejected");
        Mini.throwsA(() -> rev.addKey(new SpeedRampIntegrator.Key(1_000_000L, 0.05d)),
                IllegalArgumentException.class, "<0.1x rejected");
        Mini.throwsA(() -> new SpeedRampIntegrator(0), IllegalArgumentException.class,
                "zero source rejected");
    }
}
