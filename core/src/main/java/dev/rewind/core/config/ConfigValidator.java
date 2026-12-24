package dev.rewind.core.config;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates and clamps a {@link RewindConfig} into its safe, in-range form
 * (INV-07). Clamping is deliberate: a hostile or corrupted JSON must degrade
 * into a working config, never into a broken session.
 */
public final class ConfigValidator {

    private ConfigValidator() {
    }

    /** Range checks reported as human-readable issues (empty list == valid). */
    public static List<String> issues(RewindConfig c) {
        List<String> out = new ArrayList<>();
        check(out, c.capture().targetFps() >= 15 && c.capture().targetFps() <= 240,
                "capture.targetFps must be within [15,240]");
        check(out, c.capture().resolutionScale() > 0.05d && c.capture().resolutionScale() <= 2.0d,
                "capture.resolutionScale must be within (0.05,2.0]");
        check(out, c.capture().customWidth() >= 0 && c.capture().customWidth() <= 16384
                && c.capture().customHeight() >= 0 && c.capture().customHeight() <= 16384,
                "capture.customWidth/customHeight out of range");
        check(out, c.capture().maxRecordingDurationSeconds() >= 0 && c.capture().maxFileSizeMb() >= 0,
                "capture limits must be >= 0 (0 = unlimited)");
        check(out, c.shadowRewind().bufferDurationSeconds() >= 30 && c.shadowRewind().bufferDurationSeconds() <= 86_400,
                "shadowRewind.bufferDurationSeconds must be within [30,86400]");
        check(out, c.shadowRewind().ramHotBufferMb() >= 32 && c.shadowRewind().ramHotBufferMb() <= 2048,
                "shadowRewind.ramHotBufferMb must be within [32,2048]");
        check(out, c.shadowRewind().diskCapGb() >= 1 && c.shadowRewind().diskCapGb() <= 1000,
                "shadowRewind.diskCapGb must be within [1,1000]");
        check(out, c.shadowRewind().segmentLengthSeconds() >= 1 && c.shadowRewind().segmentLengthSeconds() <= 10,
                "shadowRewind.segmentLengthSeconds must be within [1,10]");
        check(out, c.shadowRewind().minFreeDiskReserveMb() >= 256 && c.shadowRewind().minFreeDiskReserveMb() <= 1_000_000,
                "shadowRewind.minFreeDiskReserveMb out of range");
        check(out, c.audio().game().sampleRate() == 48000 || c.audio().game().sampleRate() == 44100,
                "audio.game.sampleRate must be 44100 or 48000");
        check(out, c.audio().game().gainPercent() >= 0 && c.audio().game().gainPercent() <= 200,
                "audio.game.gainPercent must be within [0,200]");
        check(out, c.audio().mic().pttReleaseTailMs() >= 0 && c.audio().mic().pttReleaseTailMs() <= 2000,
                "audio.mic.pttReleaseTailMs must be within [0,2000]");
        check(out, c.encoding().crfOrCq() >= 0 && c.encoding().crfOrCq() <= 51,
                "encoding.crfOrCq must be within [0,51]");
        check(out, c.encoding().bitrateKbps() >= 0 && c.encoding().bitrateKbps() <= 10_000_000,
                "encoding.bitrateKbps out of range");
        check(out, c.hud().scalePercent() >= 50 && c.hud().scalePercent() <= 200,
                "hud.scalePercent must be within [50,200]");
        check(out, c.editor().proxyHeight() == 360 || c.editor().proxyHeight() == 540 || c.editor().proxyHeight() == 720,
                "editor.proxyHeight must be 360, 540 or 720");
        check(out, c.editor().autoSaveProjectSeconds() >= 5 && c.editor().autoSaveProjectSeconds() <= 600,
                "editor.autoSaveProjectSeconds must be within [5,600]");
        check(out, c.sceneCache().snapshotIntervalTicks() >= 1 && c.sceneCache().snapshotIntervalTicks() <= 200,
                "sceneCache.snapshotIntervalTicks must be within [1,200]");
        check(out, c.sceneCache().maxEntityDistance() >= 8 && c.sceneCache().maxEntityDistance() <= 256,
                "sceneCache.maxEntityDistance must be within [8,256]");
        check(out, c.sceneCache().maxEntitiesPerSnapshot() >= 32 && c.sceneCache().maxEntitiesPerSnapshot() <= 4096,
                "sceneCache.maxEntitiesPerSnapshot must be within [32,4096]");
        check(out, c.sceneCache().freecamBaseSpeed() >= 0.1d && c.sceneCache().freecamBaseSpeed() <= 16.0d,
                "sceneCache.freecamBaseSpeed must be within [0.1,16]");
        check(out, c.advanced().zstdLevel() >= 1 && c.advanced().zstdLevel() <= 19,
                "advanced.zstdLevel must be within [1,19]");
        check(out, c.advanced().maxParallelWorkers() >= 0 && c.advanced().maxParallelWorkers() <= 16,
                "advanced.maxParallelWorkers must be 0 (AUTO) or within [1,16]");
        check(out, c.general().safeModeAutoDisableThreshold() >= 1 && c.general().safeModeAutoDisableThreshold() <= 10,
                "general.safeModeAutoDisableThreshold must be within [1,10]");
        check(out, !hasControlChars(c.encoding().ffmpegPath()),
                "encoding.ffmpegPath contains control characters");
        check(out, customArgsSafe(c.encoding().customFfmpegArgs()),
                "encoding.customFfmpegArgs contains a forbidden token");
        return out;
    }

    private static boolean hasControlChars(String s) {
        if (s == null) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch < 0x20 || ch == 0x7f) {
                return true;
            }
        }
        return false;
    }

    private static boolean customArgsSafe(String args) {
        return ConfigSanitizer.tokenize(args).isPresent();
    }

    private static void check(List<String> out, boolean ok, String message) {
        if (!ok) {
            out.add(message);
        }
    }

    /** Clamp every numeric option into its valid range; also downgrade unsafe toggles. */
    public static RewindConfig sanitized(RewindConfig c) {
        RewindConfig.Capture cap = c.capture();
        cap = new RewindConfig.Capture(
                cap.defaultMode(),
                cap.recordFromMenus(),
                cap.loadingScreenBehavior(),
                clamp(cap.targetFps(), 15, 240),
                clamp(cap.resolutionScale(), 0.05d, 2.0d),
                clamp(cap.customWidth(), 0, 16384),
                clamp(cap.customHeight(), 0, 16384),
                cap.captureBackend(),
                cap.useGpuNv12Shader(),
                cap.manualStartOverShadow(),
                Math.max(0L, cap.maxRecordingDurationSeconds()),
                Math.max(0L, cap.maxFileSizeMb()),
                cap.memoryProfile());

        RewindConfig.ShadowRewind sh = c.shadowRewind();
        sh = new RewindConfig.ShadowRewind(
                sh.enabled(),
                clamp(sh.bufferDurationSeconds(), 30, 86_400),
                clamp(sh.ramHotBufferMb(), 32, 2048),
                clamp(sh.diskCapGb(), 1, 1000),
                clamp(sh.minFreeDiskReserveMb(), 256, 1_000_000),
                sh.fifoCleanupPolicy(),
                clamp(sh.segmentLengthSeconds(), 1, 10),
                sh.pauseInMenusWhenShadow());

        RewindConfig.GameAudio g = c.audio().game();
        g = new RewindConfig.GameAudio(g.enabled(), g.backend(), g.captureFormat(),
                clamp(g.gainPercent(), 0, 200),
                g.sampleRate() == 44100 ? 44100 : 48000,
                g.yieldDeviceToOtherMod());
        RewindConfig.MicAudio mic = c.audio().mic();
        mic = new RewindConfig.MicAudio(mic.enabled(), mic.deviceName(), mic.captureFormat(),
                clamp(mic.gainPercent(), 0, 200), mic.pushToTalk(),
                clamp(mic.pttReleaseTailMs(), 0, 2000), mic.noiseSuppression(), mic.separateTrack());
        RewindConfig.Audio audio = new RewindConfig.Audio(g, mic, c.audio().voiceChat(),
                c.audio().sync(), c.audio().playbackBehavior());

        RewindConfig.Encoding enc = c.encoding();
        enc = new RewindConfig.Encoding(
                enc.ffmpegPath() == null ? "" : enc.ffmpegPath(),
                enc.ffmpegChannel(),
                enc.defaultContainer(),
                enc.videoCodec(),
                enc.hwAccel(),
                enc.qualityPreset(),
                clamp(enc.crfOrCq(), 0, 51),
                clamp(enc.bitrateKbps(), 0, 10_000_000),
                enc.colorStandard(),
                enc.separateAudioTracks(),
                ConfigSanitizer.tokenize(enc.customFfmpegArgs()).isEmpty()
                        ? "" : enc.customFfmpegArgs());

        RewindConfig.Hud hud = new RewindConfig.Hud(
                c.hud().indicatorVisible(), c.hud().indicatorStyle(), c.hud().excludeOwnHudFromCapture(),
                c.hud().position(), clamp(c.hud().customX(), -4096, 4096), clamp(c.hud().customY(), -4096, 4096),
                clamp(c.hud().scalePercent(), 50, 200), Math.max(0L, c.hud().showDiskWarningMb()),
                c.hud().showShadowBufferBar(), c.hud().soundCueOnStartStopSave(), c.hud().toastNotifications());

        RewindConfig.Editor ed = new RewindConfig.Editor(
                c.editor().theme(), c.editor().colorblindPalette(), c.editor().layoutMode(),
                c.editor().autoGenerateProxies(),
                c.editor().proxyHeight() <= 410 ? 360 : (c.editor().proxyHeight() <= 620 ? 540 : 720),
                c.editor().timelineSnap(),
                clamp(c.editor().autoSaveProjectSeconds(), 5, 600));

        RewindConfig.SceneCache sc = new RewindConfig.SceneCache(
                c.sceneCache().enabled(), c.sceneCache().showCompetitiveWarning(),
                c.sceneCache().excludedServerDomains(),
                clamp(c.sceneCache().snapshotIntervalTicks(), 1, 200),
                clamp(c.sceneCache().maxEntityDistance(), 8, 256),
                clamp(c.sceneCache().maxEntitiesPerSnapshot(), 32, 4096),
                c.sceneCache().captureParticles(), c.sceneCache().freecamNoclipDefault(),
                clamp(c.sceneCache().freecamBaseSpeed(), 0.1d, 16.0d));

        RewindConfig.Advanced adv = new RewindConfig.Advanced(
                clamp(c.advanced().zstdLevel(), 1, 19),
                clamp(c.advanced().maxParallelWorkers(), 0, 16),
                c.advanced().enableDiagnosticsDump(),
                c.advanced().disableCrashRecovery(),
                c.advanced().suppressCompatWarnings(),
                c.advanced().safeModeActive());

        RewindConfig.General gen = new RewindConfig.General(
                c.general().languageOverride(),
                c.general().firstRunCompleted(),
                c.general().outputDirectory(),
                c.general().tempDirectory(),
                c.general().projectsDirectory(),
                c.general().openFolderOnSave(),
                clamp(c.general().safeModeAutoDisableThreshold(), 1, 10));

        return new RewindConfig(gen, cap, sh, audio, enc, hud, ed, sc, c.privacy(), adv);
    }

    private static long clamp(long v, long min, long max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double clamp(double v, double min, double max) {
        return Double.isNaN(v) ? min : Math.max(min, Math.min(max, v));
    }
}
