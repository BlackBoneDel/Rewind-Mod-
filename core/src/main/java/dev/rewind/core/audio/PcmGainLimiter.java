package dev.rewind.core.audio;

/**
 * Soft-clipping gain limiter for PCM s16 tracks (Q38): applies configurable
 * gain (0–200%) with a tanh-style soft knee so hot signals never produce
 * digital harshness or NaN.
 */
public final class PcmGainLimiter {

    private final double gain;

    public PcmGainLimiter(int gainPercent) {
        if (gainPercent < 0 || gainPercent > 200) {
            throw new IllegalArgumentException("gain must be within [0,200]");
        }
        this.gain = gainPercent / 100.0d;
    }

    public double gain() {
        return gain;
    }

    public short[] apply(short[] samples) {
        if (samples == null) {
            return new short[0];
        }
        short[] out = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            double x = samples[i] / 32768.0d * gain;
            double k = 0.85d;
            if (x > k) {
                x = k + (1.0d - k) * Math.tanh((x - k) / (1.0d - k));
            } else if (x < -k) {
                x = -(k + (1.0d - k) * Math.tanh((-x - k) / (1.0d - k)));
            }
            out[i] = (short) Math.max(-32768, Math.min(32767, Math.round(x * 32767.0d)));
        }
        return out;
    }
}
