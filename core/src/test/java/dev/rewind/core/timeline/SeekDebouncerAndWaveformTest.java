package dev.rewind.core.timeline;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;

/** TC-F1-M5A-02 (seek debounce) + TC-F3-M1A-03 (waveforms). */
public final class SeekDebouncerAndWaveformTest implements Case {
    @Override
    public void run() {
        // TC-F1-M5A-02: 100 scrub events inside 300 ms coalesce, the burst
        // lands exactly on the FINAL timestamp (window close + flush)
        SeekDebouncer d = SeekDebouncer.withDefaults();
        long t = 0;
        long last = -1;
        for (int i = 0; i < 100; i++) {
            last = d.onScrub(t, i * 100_000L);
            if (i > 0) {
                Mini.eq(-1L, last, "coalescing during burst at " + i);
            }
            t += 3_000;
        }
        Mini.eqLong(100, d.eventsSeen(), "100 events seen");
        Mini.eq(99 * 100_000L, d.flush(), "TC-F1-M5A-02: burst lands on FINAL timestamp");

        // flush path
        SeekDebouncer d2 = new SeekDebouncer(300_000);
        d2.onScrub(0, 42);
        Mini.eq(42L, d2.flush(), "flush returns pending target");
        Mini.eq(-1L, d2.flush(), "second flush empty");

        // slow drags each fire
        SeekDebouncer d3 = new SeekDebouncer(100_000);
        Mini.eq(-1L, d3.onScrub(0, 1), "first coalesces");
        Mini.eq(2L, d3.onScrub(200_000, 2), "window elapsed fires with latest target");

        // TC-F3-M1A-03: waveform buckets
        short[] silence = new short[4800]; // 100 ms at 48k
        List<AudioWaveformBuilder.Bucket> empty = AudioWaveformBuilder.build(silence, 48000);
        Mini.eq(10, empty.size(), "100 ms -> 10 buckets of 10 ms");
        Mini.isTrue(empty.get(0).isSilence(), "silence detected");

        short[] sine = new short[4800];
        for (int i = 0; i < sine.length; i++) {
            sine[i] = (short) (10000 * Math.sin(2 * Math.PI * 440.0d * i / 48000.0d));
        }
        List<AudioWaveformBuilder.Bucket> wave = AudioWaveformBuilder.build(sine, 48000);
        Mini.eq(10, wave.size(), "sine bucket count");
        for (AudioWaveformBuilder.Bucket b : wave) {
            Mini.gt(b.max(), 0, "sine has positive peaks");
            Mini.lt(b.min(), 0, "sine has negative peaks");
            Mini.gt(b.max() - b.min(), 15000, "amplitude captured");
        }
        Mini.eq(0, AudioWaveformBuilder.build(null, 48000).size(), "null input safe");
        Mini.eq(0, AudioWaveformBuilder.build(sine, 0).size(), "invalid rate safe");
        // RMS helper
        AudioWaveformBuilder.Bucket loud = new AudioWaveformBuilder.Bucket((short) -30000, (short) 30000);
        Mini.gt(AudioWaveformBuilder.bucketRms(loud), 0.5, "loud bucket high RMS");
        AudioWaveformBuilder.Bucket quiet = new AudioWaveformBuilder.Bucket((short) 0, (short) 0);
        Mini.eq(0.0d, AudioWaveformBuilder.bucketRms(quiet), "silent bucket zero RMS");
    }
}
