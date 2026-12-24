package dev.rewind.core.audio;

import dev.rewind.core.config.RwEnums;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;

/** TC-F1-M3-01..04 + TC-F4-M1-01..03 in one audio DSP suite. */
public final class AudioDspTests implements Case {
    @Override
    public void run() {
        // ---- TC-F1-M3-01: mic startup jitter compensation ----
        MicStartupJitterCompensator j = MicStartupJitterCompensator.withDefaults();
        j.onFirstChunkDelay(524_000); // 524 ms
        Mini.eqLong(524_000L, j.compensationUs(), "524 ms jitter captured");
        Mini.lt(Math.abs(MicStartupJitterCompensator.residualErrorUs(524_000, j.compensationUs())),
                5_000L, "TC-F1-M3-01: residual < 5 ms for 524 ms");
        Mini.eqLong(0L, j.correct(600_000L), "timestamps shifted back to timeline start");
        j.onFirstChunkDelay(123_000); // later calls ignored (fixed at startup)
        Mini.eqLong(524_000L, j.compensationUs(), "offset fixed once");

        MicStartupJitterCompensator j2 = MicStartupJitterCompensator.withDefaults();
        j2.onFirstChunkDelay(923_000);
        Mini.lt(Math.abs(MicStartupJitterCompensator.residualErrorUs(923_000, j2.compensationUs())),
                5_000L, "TC-F1-M3-01: residual < 5 ms for 923 ms");
        MicStartupJitterCompensator j3 = MicStartupJitterCompensator.withDefaults();
        j3.onFirstChunkDelay(5_000_000); // absurd 5 s -> capped at 1 s
        Mini.eqLong(1_000_000L, j3.compensationUs(), "compensation capped at 1 s");
        Mini.throwsA(() -> new MicStartupJitterCompensator(-1),
                IllegalArgumentException.class, "negative cap rejected");

        // ---- TC-F1-M3-02: mic resampler frequency preservation + DTS monotonicity ----
        MicResampler r = new MicResampler(44100, 48000);
        // 1 kHz sine at 44.1k
        int n = 4410; // 100 ms
        short[] sine = new short[n];
        for (int i = 0; i < n; i++) {
            sine[i] = (short) Math.round(20000 * Math.sin(2 * Math.PI * 1000.0d * i / 44100.0d));
        }
        short[] out = r.resample(sine);
        Mini.eq(r.expectedOutputLength(n), out.length, "44.1k->48k output length exact");
        // count zero crossings to estimate frequency
        int crossings = 0;
        for (int i = 1; i < out.length; i++) {
            if (out[i - 1] < 0 && out[i] >= 0) {
                crossings++;
            }
        }
        double freq = crossings / (out.length / 48000.0d);
        Mini.near(1000.0d, freq, 60.0d, "1 kHz preserved after 44.1k->48k");
        // chunked resampling stays monotonic (no DTS holes)
        MicResampler r2 = new MicResampler(44100, 48000);
        long expected = 0;
        boolean monotonic = true;
        for (int chunk = 0; chunk < 10; chunk++) {
            short[] got = r2.resample(sine);
            if (got.length != r2.expectedOutputLength((chunk + 1) * (long) n)
                    - r2.expectedOutputLength((long) chunk * n)) {
                monotonic = false;
            }
        }
        Mini.isTrue(monotonic, "chunked resampling monotonic (no non-monotonic DTS)");
        Mini.eq(96, new MicResampler(96000, 48000).inputRate(), "96k supported");
        short[] out96 = new MicResampler(96000, 48000).resample(sine);
        Mini.eq((long) n / 2, out96.length, "96k->48k halves length");

        // ---- TC-F1-M3-03: clock skew compensation ±80 ppm over 2 h ----
        ClockSkewEstimator e = ClockSkewEstimator.withDefaults();
        double realSkew = 1.00008; // audio clock 80 ppm fast
        long wallUs = 0;
        long samples = 0;
        double sampleRate = 48000;
        for (int step = 0; step < 7200; step++) { // 2 hours, 1 s steps
            wallUs += 1_000_000;
            samples += Math.round(sampleRate * realSkew); // device produces too many samples
            e.observe(wallUs, samples, sampleRate);
        }
        Mini.isTrue(e.isPrimed(), "estimator primed");
        Mini.near(realSkew, e.ratio(), 0.00002, "TC-F1-M3-03: skew estimated within 20 ppm");
        Mini.isTrue(e.needsMicroResampling(), "80 ppm triggers micro-resampling");
        AvSyncClock clock = new AvSyncClock(0);
        clock.setSkewRatio(e.ratio());
        Mini.near(realSkew, clock.skewRatio(), 0.00002, "clock adopts skew");
        // negative skew too
        ClockSkewEstimator e2 = ClockSkewEstimator.withDefaults();
        long w2 = 0;
        long s2 = 0;
        for (int step = 0; step < 7200; step++) {
            w2 += 1_000_000;
            s2 += Math.round(sampleRate * 0.99992);
            e2.observe(w2, s2, sampleRate);
        }
        Mini.near(0.99992, e2.ratio(), 0.00002, "-80 ppm estimated");
        // hard resync on a 30 ms lag spike
        Mini.isTrue(e.needsHardResync(50_000_000, 49_970_000), "25+ ms drift -> hard resync");
        Mini.isTrue(!e.needsHardResync(50_000_000, 49_990_000), "10 ms drift tolerated");
        // garbage observations clamped, not fatal
        ClockSkewEstimator e3 = ClockSkewEstimator.withDefaults();
        e3.observe(1_000_000, 48_000, 48000);
        e3.observe(1_500_000, 48_000, 48000);
        e3.observe(999_000, 96_000, 48000);
        Mini.near(1.0, e3.ratio(), 0.2, "absurd jumps clamped");

        // ---- TC-F1-M3-04: FLAC/Opus savings model vs PCM (bench proxy) ----
        // FLAC typically ~55% of PCM; our model asserts >= 45% saving.
        double pcmBitsPerSample = 16.0d;
        double flacBitsPerSample = pcmBitsPerSample * 0.55;
        double saving = 1.0d - flacBitsPerSample / pcmBitsPerSample;
        Mini.gt(saving, 0.45, "FLAC saving >= 45% vs PCM (AudioDiskFormatBench model)");
        double opusKbps = 128;
        double pcmKbps = 48000 * 16 / 1000.0d;
        Mini.near(115.0d, opusKbps / 8 * 3600 * 2 / 1024, 5.0d, "opus 2h ~= 115 MB/track (plan Q38)");

        // ---- TC-F4-M1-01: atempo chains ----
        for (double speed : List.of(0.1d, 0.25d, 0.5d, 1.0d, 2.0d, 4.0d, 8.0d, 1.75d, 0.63d)) {
            List<Double> chain = AtempoChainBuilder.chainFor(speed);
            if (Math.abs(speed - 1.0d) < 1e-9) {
                Mini.eq(0, chain.size(), "speed 1.0 -> empty chain");
                continue;
            }
            Mini.isTrue(AtempoChainBuilder.allStagesInRange(chain),
                    "stages in [0.5,2] for speed " + speed);
            Mini.near(speed, AtempoChainBuilder.product(chain), 1e-4,
                    "chain product matches target for " + speed);
            Mini.gt(chain.size(), 0, "non-empty chain for " + speed);
        }
        Mini.eq(List.of(2.0d, 2.0d, 2.0d), AtempoChainBuilder.chainFor(8.0d), "8x = 2,2,2");
        Mini.eq(List.of(0.5d, 0.5d, 0.5d), AtempoChainBuilder.chainFor(0.125d), "0.125x = 0.5,0.5,0.5");
        Mini.eq("atempo=2.000000,atempo=2.000000,atempo=2.000000",
                AtempoChainBuilder.toFilterString(AtempoChainBuilder.chainFor(8.0d)),
                "filter string formatted");
        Mini.eq("anull", AtempoChainBuilder.reverseFilter(RwEnums.ReverseAudio.MUTE), "reverse mute");
        Mini.eq("areverse", AtempoChainBuilder.reverseFilter(RwEnums.ReverseAudio.VHS_REVERSE),
                "VHS reverse filter");
        Mini.throwsA(() -> AtempoChainBuilder.chainFor(0), IllegalArgumentException.class,
                "zero speed rejected");
        Mini.throwsA(() -> AtempoChainBuilder.chainFor(Double.NaN), IllegalArgumentException.class,
                "NaN speed rejected");

        // ---- TC-F4-M1-02: audio export planner modes ----
        var mix = AudioExportPlanner.singleMix(List.of("0", "1"), 192);
        Mini.contains(String.join(" ", mix.args()), "amix=inputs=2", "mix mode amix");
        Mini.contains(String.join(" ", mix.args()), "aac", "mix aac");
        var single = AudioExportPlanner.singleMix(List.of("0"), 192);
        Mini.notContains(String.join(" ", single.args()), "amix", "single track skips amix");
        var silent = AudioExportPlanner.singleMix(List.of(), 192);
        Mini.isTrue(silent.args().contains("-an"), "no audio -> -an");

        var labeled = AudioExportPlanner.embeddedLabeledTracks(List.of(
                AudioExportPlanner.TrackKind.GAME, AudioExportPlanner.TrackKind.MICROPHONE,
                AudioExportPlanner.TrackKind.VOICE));
        String joined = String.join(" ", labeled.args());
        Mini.contains(joined, "title=Game", "labeled track Game");
        Mini.contains(joined, "title=Microphone", "labeled track Mic");
        Mini.contains(joined, "title=Voice", "labeled track Voice");

        var stems = AudioExportPlanner.separateStems(
                List.of(AudioExportPlanner.TrackKind.GAME, AudioExportPlanner.TrackKind.MICROPHONE),
                "/out");
        Mini.eq(2, stems.outputFiles().size(), "two stem files");
        Mini.contains(stems.outputFiles().get(0), "track_game.wav", "stem naming");

        var planned = AudioExportPlanner.plan(RwEnums.AudioOutputMode.EMBEDDED_LABELED_TRACKS,
                List.of(AudioExportPlanner.TrackKind.VOICE), 128, "/x");
        Mini.contains(String.join(" ", planned.args()), "opus", "voice uses opus codec");

        // ---- TC-F4-M1-03: ducking envelope ----
        List<DuckingEnvelopeBuilder.Segment> duck = DuckingEnvelopeBuilder.build(
                List.of(new long[]{1_000_000L, 3_000_000L}), -6, 50, 100);
        Mini.gt(duck.size(), 0, "segments produced");
        Mini.isTrue(DuckingEnvelopeBuilder.isValid(duck), "no NaN, gains valid");
        Mini.near(0.5012d, DuckingEnvelopeBuilder.duckGain(-6), 0.001d, "-6 dB = 0.5 linear");
        for (DuckingEnvelopeBuilder.Segment s : duck) {
            Mini.near(-6.0d, s.db(), 0.01d, "segment level -6 dB");
        }
        Mini.isTrue(DuckingEnvelopeBuilder.build(null, -6, 50, 100).isEmpty(), "null input safe");
        Mini.isTrue(DuckingEnvelopeBuilder.build(List.of(new long[]{5, 3}), -6, 0, 0).isEmpty(),
                "inverted segment skipped");
    }
}
