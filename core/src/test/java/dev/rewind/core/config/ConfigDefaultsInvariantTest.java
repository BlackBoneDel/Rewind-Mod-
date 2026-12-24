package dev.rewind.core.config;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;

/** TC-F0-M2-02: defaults honor INV-03 (shadow OFF), INV-07, INV-09 (scene OFF). */
public final class ConfigDefaultsInvariantTest implements Case {
    @Override
    public void run() {
        RewindConfig c = RewindConfig.defaults();

        // INV-03
        Mini.isTrue(!c.shadowRewind().enabled(), "INV-03: shadowRewind.enabled == false by default");
        Mini.eqLong(600L, c.shadowRewind().bufferDurationSeconds(), "INV-03: shadow buffer 600s (10 min)");

        // INV-09
        Mini.isTrue(!c.sceneCache().enabled(), "INV-09: sceneCache.enabled == false by default");
        Mini.eq(0, c.sceneCache().excludedServerDomains().size(), "excluded domains default empty");
        Mini.isTrue(c.sceneCache().showCompetitiveWarning(), "competitive warning shown");

        // defaults aligned with the plan
        Mini.eq(RwEnums.CaptureMode.SCREEN_ONLY, c.capture().defaultMode(), "default mode SCREEN_ONLY");
        Mini.eq(60, c.capture().targetFps(), "targetFps 60");
        Mini.eq(RwEnums.ColorStandard.BT709_TV, c.encoding().colorStandard(), "BT.709 tv default");
        Mini.eq(RwEnums.FfmpegChannel.LGPL_RECOMMENDED, c.encoding().ffmpegChannel(), "LGPL recommended");
        Mini.eq(RwEnums.DiskAudioCodec.FLAC, c.audio().game().captureFormat(), "FLAC default");
        Mini.isTrue(!c.audio().mic().enabled(), "mic OFF by default");
        Mini.isTrue(!c.audio().voiceChat().enabled(), "voice chat OFF by default");
        Mini.isTrue(c.audio().game().enabled(), "game audio ON by default");
        Mini.isTrue(c.capture().recordFromMenus(), "recordFromMenus true");
        Mini.eq(100, c.audio().game().gainPercent(), "game gain 100%");
        Mini.eq(250, c.audio().mic().pttReleaseTailMs(), "ptt tail 250ms");
        Mini.eq(RwEnums.ScrubAudio.MUTE, c.audio().playbackBehavior().onScrub(), "scrub mutes");
        Mini.eq(2, c.shadowRewind().segmentLengthSeconds(), "2s segments");
        Mini.eq(10, c.shadowRewind().diskCapGb(), "10 GB disk cap");
        Mini.eq(1024, c.shadowRewind().minFreeDiskReserveMb(), "1 GB reserve");
        Mini.isTrue(c.hud().excludeOwnHudFromCapture(), "HUD excluded from capture (C08)");
        Mini.eq(540, c.editor().proxyHeight(), "proxy 540p");
        Mini.eq(RwEnums.LayoutMode.AUTO, c.editor().layoutMode(), "layout AUTO");
        Mini.eq(30, c.editor().autoSaveProjectSeconds(), "autosave 30s");
        Mini.eq(512, c.sceneCache().maxEntitiesPerSnapshot(), "512 entities cap");
        Mini.eq(3, c.advanced().zstdLevel(), "zstd level 3");
        Mini.isTrue(c.advanced().enableDiagnosticsDump(), "diagnostics on");
        Mini.eq(2, c.general().safeModeAutoDisableThreshold(), "safe mode threshold 2");

        // schema version
        Mini.eq(1L, c.toJsonMap().get("schemaVersion"), "schemaVersion 1");

        // INV-07: every group serializes every field (round trip equality)
        RewindConfig rt = RewindConfig.fromJson(c.toJson());
        Mini.eq(c.toJson(), rt.toJson(), "full config round trip is exact");
    }
}
