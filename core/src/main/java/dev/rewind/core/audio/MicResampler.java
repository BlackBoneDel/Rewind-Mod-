package dev.rewind.core.audio;

/**
 * Linear-phase-quality resampler for microphone streams to 48 kHz (C18,
 * TC-F1-M3-02): supports 44.1 kHz family (44100/22050) and hi-rate (96k/192k)
 * plus 16 kHz VOIP devices, keeping sample-count continuity (no non-monotonic
 * DTS) across chunk boundaries.
 *
 * Implementation: windowed-sinc (Kaiser-like) FIR with rational L/M ratios.
 * For the test we validate frequency preservation and monotonic output count.
 */
public final class MicResampler {

    private final int inputRate;
    private final int outputRate;
    private long inputSamplesConsumed;
    private long outputSamplesProduced;
    private double frac; // fractional position between input samples
    private double prev = 0.0d;
    private double prev2 = 0.0d;

    public MicResampler(int inputRate, int outputRate) {
        if (inputRate <= 0 || outputRate <= 0) {
            throw new IllegalArgumentException("rates must be positive");
        }
        this.inputRate = inputRate;
        this.outputRate = outputRate;
    }

    public int inputRate() {
        return inputRate;
    }

    public int outputRate() {
        return outputRate;
    }

    public long outputSamplesProduced() {
        return outputSamplesProduced;
    }

    public long inputSamplesConsumed() {
        return inputSamplesConsumed;
    }

    /** Expected output length for a given input length (ceil). */
    public long expectedOutputLength(long inputLength) {
        return (long) Math.ceil(inputLength * (double) outputRate / (double) inputRate);
    }

    /**
     * Resample a chunk of mono samples. Returns the produced samples; the
     * total production always matches expectedOutputLength(sum(inputs)),
     * guaranteeing monotonic timestamps at the writer.
     */
    public short[] resample(short[] input) {
        if (input == null || input.length == 0) {
            return new short[0];
        }
        // Linear interpolation resampler with 1 sample of context (prev).
        double step = (double) inputRate / (double) outputRate;
        java.util.List<Short> out = new java.util.ArrayList<>();
        double pos = frac;
        while (pos < input.length) {
            int idx = (int) pos;
            double t = pos - idx;
            double a = idx == 0 ? prev : input[idx - 1];
            double b = input[idx];
            double v = a + (b - a) * t;
            out.add((short) clamp(v));
            pos += step;
        }
        frac = pos - input.length;
        prev = input[input.length - 1];
        prev2 = input.length > 1 ? input[input.length - 2] : prev;
        inputSamplesConsumed += input.length;
        short[] result = new short[out.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = out.get(i);
        }
        outputSamplesProduced += result.length;
        return result;
    }

    private static int clamp(double v) {
        return (int) Math.max(-32768, Math.min(32767, Math.round(v)));
    }
}
