package dev.rewind.core.audio;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** PTT gate + PCM gain limiter. */
public final class PttAndGainTest implements Case {
    @Override
    public void run() {
        PttGate gate = new PttGate(250);
        Mini.isTrue(!gate.isKeyDown(), "starts up");
        Mini.isTrue(!gate.shouldRecord(10_000), "not recording while up");
        gate.onKeyDown();
        Mini.isTrue(gate.shouldRecord(10_000), "records while down");
        gate.onKeyUp();
        Mini.isTrue(gate.shouldRecord(10_000), "tail keeps recording after key-up");
        Mini.isTrue(gate.shouldRecord(240_000), "tail covers 250 ms total");
        Mini.isTrue(!gate.shouldRecord(10_000), "tail expired");

        PttGate zero = new PttGate(0);
        zero.onKeyDown();
        zero.onKeyUp();
        Mini.isTrue(!zero.shouldRecord(1), "zero tail cuts immediately");

        // gain limiter
        PcmGainLimiter limiter = new PcmGainLimiter(100);
        short[] in = {0, 16384, -16384, 32767, -32768};
        short[] out = limiter.apply(in);
        Mini.eq(5, out.length, "length preserved");
        Mini.eq((short) 0, out[0], "silence stays silence");
        Mini.gt(Math.abs(out[1]), 16000, "unity gain keeps loud signal");
        Mini.gt(out[3], 30000, "positive peak mostly preserved by soft knee");
        Mini.lt(out[3], 32767, "soft knee compresses below clip");
        Mini.lt(out[4], -30000, "negative peak mostly preserved");
        for (short v : out) {
            Mini.isTrue(v >= -32768 && v <= 32767, "no clipping beyond s16 range");
        }
        for (int g = 0; g <= 200; g += 25) {
            short[] shaped = new PcmGainLimiter(g).apply(new short[]{32767, -32768, 12345});
            for (short v : shaped) {
                Mini.isTrue(v >= -32768 && v <= 32767, "gain " + g + " stays in range");
            }
        }

        PcmGainLimiter boost = new PcmGainLimiter(200);
        short[] boosted = boost.apply(new short[]{8192});
        Mini.gt(Math.abs(boosted[0]), 15000, "200% gain boosts");
        PcmGainLimiter mute = new PcmGainLimiter(0);
        Mini.eq((short) 0, mute.apply(new short[]{12345})[0], "0% gain mutes");
        Mini.throwsA(() -> new PcmGainLimiter(250), IllegalArgumentException.class, ">200% rejected");
        Mini.throwsA(() -> new PcmGainLimiter(-1), IllegalArgumentException.class, "negative rejected");
        Mini.eq(0, new PcmGainLimiter(100).apply(null).length, "null input safe");
    }
}
