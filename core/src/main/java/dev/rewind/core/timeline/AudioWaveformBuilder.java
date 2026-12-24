package dev.rewind.core.timeline;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds min/max waveform envelopes every 10 ms (M3.1A, TC-F3-M1A-03),
 * persisted compressed (cache/peaks_*.zst via Zstd >= 1.6.0-2 by the caller).
 */
public final class AudioWaveformBuilder {

    /** One 10 ms bucket: [min, max] in s16 domain. */
    public record Bucket(short min, short max) {
        public boolean isSilence() {
            return min == 0 && max == 0;
        }
    }

    public static final int BUCKET_MS = 10;

    private AudioWaveformBuilder() {
    }

    /** Build buckets from a mono s16 chunk starting at source position 0. */
    public static List<Bucket> build(short[] samples, int sampleRate) {
        if (samples == null || sampleRate <= 0) {
            return List.of();
        }
        int samplesPerBucket = Math.max(1, sampleRate * BUCKET_MS / 1000);
        List<Bucket> out = new ArrayList<>((samples.length / samplesPerBucket) + 1);
        for (int start = 0; start < samples.length; start += samplesPerBucket) {
            int end = Math.min(samples.length, start + samplesPerBucket);
            short min = Short.MAX_VALUE;
            short max = Short.MIN_VALUE;
            for (int i = start; i < end; i++) {
                short v = samples[i];
                if (v < min) {
                    min = v;
                }
                if (v > max) {
                    max = v;
                }
            }
            if (min > max) {
                min = 0;
                max = 0;
            }
            out.add(new Bucket(min, max));
        }
        return out;
    }

    /** RMS (0..1) of a bucket, for LocalEventDetector loud-sound checks. */
    public static double bucketRms(Bucket b) {
        double mid = (b.max() + b.min()) / 2.0d;
        double amp = Math.abs(b.max() - b.min()) / 2.0d + Math.abs(mid) / 32768.0d;
        return Math.min(1.0, amp / 32768.0d);
    }
}
