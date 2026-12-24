package dev.rewind.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * RewindConfig v1 — immutable, schemaVersion 1 (plan V4.0 §M0.2).
 *
 * Invariants enforced here and by {@link ConfigValidator}:
 *  - INV-03: shadowRewind.enabled defaults to false.
 *  - INV-07: every user-facing option is present and configurable.
 *  - INV-09: sceneCache.enabled defaults to false (competitive safety).
 *
 * Instances are value objects; the client keeps the live copy inside an
 * {@link java.util.concurrent.atomic.AtomicReference} and swaps it atomically.
 */
public record RewindConfig(
        General general,
        Capture capture,
        ShadowRewind shadowRewind,
        Audio audio,
        Encoding encoding,
        Hud hud,
        Editor editor,
        SceneCache sceneCache,
        Privacy privacy,
        Advanced advanced) {

    public static final int SCHEMA_VERSION = 1;

    /* ----------------------------- groups ----------------------------- */

    public record General(
            String languageOverride,
            boolean firstRunCompleted,
            String outputDirectory,
            String tempDirectory,
            String projectsDirectory,
            boolean openFolderOnSave,
            int safeModeAutoDisableThreshold) {

        static General defaults() {
            return new General("", false, "", "", "", true, 2);
        }

        static General from(Map<String, Object> m) {
            return new General(
                    Json.asString(m.get("languageOverride"), ""),
                    Json.asBool(m.get("firstRunCompleted"), false),
                    Json.asString(m.get("outputDirectory"), ""),
                    Json.asString(m.get("tempDirectory"), ""),
                    Json.asString(m.get("projectsDirectory"), ""),
                    Json.asBool(m.get("openFolderOnSave"), true),
                    (int) Json.asLong(m.get("safeModeAutoDisableThreshold"), 2L));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("languageOverride", languageOverride);
            m.put("firstRunCompleted", firstRunCompleted);
            m.put("outputDirectory", outputDirectory);
            m.put("tempDirectory", tempDirectory);
            m.put("projectsDirectory", projectsDirectory);
            m.put("openFolderOnSave", openFolderOnSave);
            m.put("safeModeAutoDisableThreshold", (long) safeModeAutoDisableThreshold);
            return m;
        }
    }

    public record Capture(
            RwEnums.CaptureMode defaultMode,
            boolean recordFromMenus,
            RwEnums.LoadingScreenBehavior loadingScreenBehavior,
            int targetFps,
            double resolutionScale,
            int customWidth,
            int customHeight,
            RwEnums.CaptureBackend captureBackend,
            RwEnums.GpuShaderMode useGpuNv12Shader,
            RwEnums.ManualStartOverShadow manualStartOverShadow,
            long maxRecordingDurationSeconds,
            long maxFileSizeMb,
            RwEnums.MemoryProfile memoryProfile) {

        static Capture defaults() {
            return new Capture(RwEnums.CaptureMode.SCREEN_ONLY, true,
                    RwEnums.LoadingScreenBehavior.RECORD_AS_IS, 60, 1.0d, 0, 0,
                    RwEnums.CaptureBackend.AUTO, RwEnums.GpuShaderMode.AUTO,
                    RwEnums.ManualStartOverShadow.SNAP_PREVIOUS_KEYFRAME,
                    0L, 0L, RwEnums.MemoryProfile.AUTO);
        }

        static Capture from(Map<String, Object> m) {
            return new Capture(
                    Json.asEnum(m.get("defaultMode"), RwEnums.CaptureMode.class, RwEnums.CaptureMode.SCREEN_ONLY),
                    Json.asBool(m.get("recordFromMenus"), true),
                    Json.asEnum(m.get("loadingScreenBehavior"), RwEnums.LoadingScreenBehavior.class,
                            RwEnums.LoadingScreenBehavior.RECORD_AS_IS),
                    (int) Json.asLong(m.get("targetFps"), 60L),
                    Json.asDouble(m.get("resolutionScale"), 1.0d),
                    (int) Json.asLong(m.get("customWidth"), 0L),
                    (int) Json.asLong(m.get("customHeight"), 0L),
                    Json.asEnum(m.get("captureBackend"), RwEnums.CaptureBackend.class, RwEnums.CaptureBackend.AUTO),
                    Json.asEnum(m.get("useGpuNv12Shader"), RwEnums.GpuShaderMode.class, RwEnums.GpuShaderMode.AUTO),
                    Json.asEnum(m.get("manualStartOverShadow"), RwEnums.ManualStartOverShadow.class,
                            RwEnums.ManualStartOverShadow.SNAP_PREVIOUS_KEYFRAME),
                    Json.asLong(m.get("maxRecordingDurationSeconds"), 0L),
                    Json.asLong(m.get("maxFileSizeMb"), 0L),
                    Json.asEnum(m.get("memoryProfile"), RwEnums.MemoryProfile.class, RwEnums.MemoryProfile.AUTO));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("defaultMode", defaultMode.name());
            m.put("recordFromMenus", recordFromMenus);
            m.put("loadingScreenBehavior", loadingScreenBehavior.name());
            m.put("targetFps", (long) targetFps);
            m.put("resolutionScale", resolutionScale);
            m.put("customWidth", (long) customWidth);
            m.put("customHeight", (long) customHeight);
            m.put("captureBackend", captureBackend.name());
            m.put("useGpuNv12Shader", useGpuNv12Shader.name());
            m.put("manualStartOverShadow", manualStartOverShadow.name());
            m.put("maxRecordingDurationSeconds", maxRecordingDurationSeconds);
            m.put("maxFileSizeMb", maxFileSizeMb);
            m.put("memoryProfile", memoryProfile.name());
            return m;
        }
    }

    public record ShadowRewind(
            boolean enabled,
            long bufferDurationSeconds,
            int ramHotBufferMb,
            int diskCapGb,
            int minFreeDiskReserveMb,
            RwEnums.FifoCleanupPolicy fifoCleanupPolicy,
            int segmentLengthSeconds,
            boolean pauseInMenusWhenShadow) {

        static ShadowRewind defaults() {
            return new ShadowRewind(false, 600L, 192, 10, 1024,
                    RwEnums.FifoCleanupPolicy.OLDEST_UNPINNED, 2, false);
        }

        static ShadowRewind from(Map<String, Object> m) {
            return new ShadowRewind(
                    Json.asBool(m.get("enabled"), false),
                    Json.asLong(m.get("bufferDurationSeconds"), 600L),
                    (int) Json.asLong(m.get("ramHotBufferMb"), 192L),
                    (int) Json.asLong(m.get("diskCapGb"), 10L),
                    (int) Json.asLong(m.get("minFreeDiskReserveMb"), 1024L),
                    Json.asEnum(m.get("fifoCleanupPolicy"), RwEnums.FifoCleanupPolicy.class,
                            RwEnums.FifoCleanupPolicy.OLDEST_UNPINNED),
                    (int) Json.asLong(m.get("segmentLengthSeconds"), 2L),
                    Json.asBool(m.get("pauseInMenusWhenShadow"), false));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("enabled", enabled);
            m.put("bufferDurationSeconds", bufferDurationSeconds);
            m.put("ramHotBufferMb", (long) ramHotBufferMb);
            m.put("diskCapGb", (long) diskCapGb);
            m.put("minFreeDiskReserveMb", (long) minFreeDiskReserveMb);
            m.put("fifoCleanupPolicy", fifoCleanupPolicy.name());
            m.put("segmentLengthSeconds", (long) segmentLengthSeconds);
            m.put("pauseInMenusWhenShadow", pauseInMenusWhenShadow);
            return m;
        }
    }

    public record GameAudio(
            boolean enabled,
            RwEnums.GameAudioBackend backend,
            RwEnums.DiskAudioCodec captureFormat,
            int gainPercent,
            int sampleRate,
            boolean yieldDeviceToOtherMod) {

        static GameAudio defaults() {
            return new GameAudio(true, RwEnums.GameAudioBackend.AUTO, RwEnums.DiskAudioCodec.FLAC,
                    100, 48000, true);
        }

        static GameAudio from(Map<String, Object> m) {
            return new GameAudio(
                    Json.asBool(m.get("enabled"), true),
                    Json.asEnum(m.get("backend"), RwEnums.GameAudioBackend.class, RwEnums.GameAudioBackend.AUTO),
                    Json.asEnum(m.get("captureFormat"), RwEnums.DiskAudioCodec.class, RwEnums.DiskAudioCodec.FLAC),
                    (int) Json.asLong(m.get("gainPercent"), 100L),
                    (int) Json.asLong(m.get("sampleRate"), 48000L),
                    Json.asBool(m.get("yieldDeviceToOtherMod"), true));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("enabled", enabled);
            m.put("backend", backend.name());
            m.put("captureFormat", captureFormat.name());
            m.put("gainPercent", (long) gainPercent);
            m.put("sampleRate", (long) sampleRate);
            m.put("yieldDeviceToOtherMod", yieldDeviceToOtherMod);
            return m;
        }
    }

    public record MicAudio(
            boolean enabled,
            String deviceName,
            RwEnums.DiskAudioCodec captureFormat,
            int gainPercent,
            boolean pushToTalk,
            int pttReleaseTailMs,
            boolean noiseSuppression,
            boolean separateTrack) {

        static MicAudio defaults() {
            return new MicAudio(false, "DEFAULT", RwEnums.DiskAudioCodec.FLAC, 100,
                    false, 250, false, true);
        }

        static MicAudio from(Map<String, Object> m) {
            return new MicAudio(
                    Json.asBool(m.get("enabled"), false),
                    Json.asString(m.get("deviceName"), "DEFAULT"),
                    Json.asEnum(m.get("captureFormat"), RwEnums.DiskAudioCodec.class, RwEnums.DiskAudioCodec.FLAC),
                    (int) Json.asLong(m.get("gainPercent"), 100L),
                    Json.asBool(m.get("pushToTalk"), false),
                    (int) Json.asLong(m.get("pttReleaseTailMs"), 250L),
                    Json.asBool(m.get("noiseSuppression"), false),
                    Json.asBool(m.get("separateTrack"), true));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("enabled", enabled);
            m.put("deviceName", deviceName);
            m.put("captureFormat", captureFormat.name());
            m.put("gainPercent", (long) gainPercent);
            m.put("pushToTalk", pushToTalk);
            m.put("pttReleaseTailMs", (long) pttReleaseTailMs);
            m.put("noiseSuppression", noiseSuppression);
            m.put("separateTrack", separateTrack);
            return m;
        }
    }

    public record VoiceChatAudio(
            boolean enabled,
            boolean simpleVoiceChatHook,
            boolean plasmoVoiceHook,
            boolean separateTrack) {

        static VoiceChatAudio defaults() {
            return new VoiceChatAudio(false, true, true, true);
        }

        static VoiceChatAudio from(Map<String, Object> m) {
            return new VoiceChatAudio(
                    Json.asBool(m.get("enabled"), false),
                    Json.asBool(m.get("simpleVoiceChatHook"), true),
                    Json.asBool(m.get("plasmoVoiceHook"), true),
                    Json.asBool(m.get("separateTrack"), true));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("enabled", enabled);
            m.put("simpleVoiceChatHook", simpleVoiceChatHook);
            m.put("plasmoVoiceHook", plasmoVoiceHook);
            m.put("separateTrack", separateTrack);
            return m;
        }
    }

    public record AudioSync(
            boolean enableClockSkewCompensation,
            int driftThresholdMs) {

        static AudioSync defaults() {
            return new AudioSync(true, 15);
        }

        static AudioSync from(Map<String, Object> m) {
            return new AudioSync(
                    Json.asBool(m.get("enableClockSkewCompensation"), true),
                    (int) Json.asLong(m.get("driftThresholdMs"), 15L));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("enableClockSkewCompensation", enableClockSkewCompensation);
            m.put("driftThresholdMs", (long) driftThresholdMs);
            return m;
        }
    }

    public record PlaybackBehavior(
            RwEnums.ScrubAudio onScrub,
            RwEnums.SlowMoAudio onSlowMo,
            RwEnums.ReverseAudio onReverse) {

        static PlaybackBehavior defaults() {
            return new PlaybackBehavior(RwEnums.ScrubAudio.MUTE,
                    RwEnums.SlowMoAudio.PRESERVE_PITCH, RwEnums.ReverseAudio.MUTE);
        }

        static PlaybackBehavior from(Map<String, Object> m) {
            return new PlaybackBehavior(
                    Json.asEnum(m.get("onScrub"), RwEnums.ScrubAudio.class, RwEnums.ScrubAudio.MUTE),
                    Json.asEnum(m.get("onSlowMo"), RwEnums.SlowMoAudio.class, RwEnums.SlowMoAudio.PRESERVE_PITCH),
                    Json.asEnum(m.get("onReverse"), RwEnums.ReverseAudio.class, RwEnums.ReverseAudio.MUTE));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("onScrub", onScrub.name());
            m.put("onSlowMo", onSlowMo.name());
            m.put("onReverse", onReverse.name());
            return m;
        }
    }

    public record Audio(
            GameAudio game,
            MicAudio mic,
            VoiceChatAudio voiceChat,
            AudioSync sync,
            PlaybackBehavior playbackBehavior) {

        static Audio defaults() {
            return new Audio(GameAudio.defaults(), MicAudio.defaults(),
                    VoiceChatAudio.defaults(), AudioSync.defaults(), PlaybackBehavior.defaults());
        }

        static Audio from(Map<String, Object> m) {
            return new Audio(
                    GameAudio.from(Json.asMap(m.get("game"))),
                    MicAudio.from(Json.asMap(m.get("mic"))),
                    VoiceChatAudio.from(Json.asMap(m.get("voiceChat"))),
                    AudioSync.from(Json.asMap(m.get("sync"))),
                    PlaybackBehavior.from(Json.asMap(m.get("playbackBehavior"))));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("game", game.toMap());
            m.put("mic", mic.toMap());
            m.put("voiceChat", voiceChat.toMap());
            m.put("sync", sync.toMap());
            m.put("playbackBehavior", playbackBehavior.toMap());
            return m;
        }
    }

    public record Encoding(
            String ffmpegPath,
            RwEnums.FfmpegChannel ffmpegChannel,
            RwEnums.Container defaultContainer,
            RwEnums.VideoCodec videoCodec,
            RwEnums.HwAccel hwAccel,
            RwEnums.QualityPreset qualityPreset,
            int crfOrCq,
            long bitrateKbps,
            RwEnums.ColorStandard colorStandard,
            boolean separateAudioTracks,
            String customFfmpegArgs) {

        static Encoding defaults() {
            return new Encoding("", RwEnums.FfmpegChannel.LGPL_RECOMMENDED, RwEnums.Container.MP4,
                    RwEnums.VideoCodec.AUTO, RwEnums.HwAccel.AUTO, RwEnums.QualityPreset.BALANCED,
                    20, 0L, RwEnums.ColorStandard.BT709_TV, true, "");
        }

        static Encoding from(Map<String, Object> m) {
            return new Encoding(
                    Json.asString(m.get("ffmpegPath"), ""),
                    Json.asEnum(m.get("ffmpegChannel"), RwEnums.FfmpegChannel.class,
                            RwEnums.FfmpegChannel.LGPL_RECOMMENDED),
                    Json.asEnum(m.get("defaultContainer"), RwEnums.Container.class, RwEnums.Container.MP4),
                    Json.asEnum(m.get("videoCodec"), RwEnums.VideoCodec.class, RwEnums.VideoCodec.AUTO),
                    Json.asEnum(m.get("hwAccel"), RwEnums.HwAccel.class, RwEnums.HwAccel.AUTO),
                    Json.asEnum(m.get("qualityPreset"), RwEnums.QualityPreset.class,
                            RwEnums.QualityPreset.BALANCED),
                    (int) Json.asLong(m.get("crfOrCq"), 20L),
                    Json.asLong(m.get("bitrateKbps"), 0L),
                    Json.asEnum(m.get("colorStandard"), RwEnums.ColorStandard.class,
                            RwEnums.ColorStandard.BT709_TV),
                    Json.asBool(m.get("separateAudioTracks"), true),
                    Json.asString(m.get("customFfmpegArgs"), ""));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ffmpegPath", ffmpegPath);
            m.put("ffmpegChannel", ffmpegChannel.name());
            m.put("defaultContainer", defaultContainer.name());
            m.put("videoCodec", videoCodec.name());
            m.put("hwAccel", hwAccel.name());
            m.put("qualityPreset", qualityPreset.name());
            m.put("crfOrCq", (long) crfOrCq);
            m.put("bitrateKbps", bitrateKbps);
            m.put("colorStandard", colorStandard.name());
            m.put("separateAudioTracks", separateAudioTracks);
            m.put("customFfmpegArgs", customFfmpegArgs);
            return m;
        }
    }

    public record Hud(
            boolean indicatorVisible,
            RwEnums.HudStyle indicatorStyle,
            boolean excludeOwnHudFromCapture,
            RwEnums.HudPosition position,
            int customX,
            int customY,
            int scalePercent,
            long showDiskWarningMb,
            boolean showShadowBufferBar,
            boolean soundCueOnStartStopSave,
            boolean toastNotifications) {

        static Hud defaults() {
            return new Hud(true, RwEnums.HudStyle.DOT_TIMER, true, RwEnums.HudPosition.TOP_RIGHT,
                    0, 0, 100, 2048L, true, true, true);
        }

        static Hud from(Map<String, Object> m) {
            return new Hud(
                    Json.asBool(m.get("indicatorVisible"), true),
                    Json.asEnum(m.get("indicatorStyle"), RwEnums.HudStyle.class, RwEnums.HudStyle.DOT_TIMER),
                    Json.asBool(m.get("excludeOwnHudFromCapture"), true),
                    Json.asEnum(m.get("position"), RwEnums.HudPosition.class, RwEnums.HudPosition.TOP_RIGHT),
                    (int) Json.asLong(m.get("customX"), 0L),
                    (int) Json.asLong(m.get("customY"), 0L),
                    (int) Json.asLong(m.get("scalePercent"), 100L),
                    Json.asLong(m.get("showDiskWarningMb"), 2048L),
                    Json.asBool(m.get("showShadowBufferBar"), true),
                    Json.asBool(m.get("soundCueOnStartStopSave"), true),
                    Json.asBool(m.get("toastNotifications"), true));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("indicatorVisible", indicatorVisible);
            m.put("indicatorStyle", indicatorStyle.name());
            m.put("excludeOwnHudFromCapture", excludeOwnHudFromCapture);
            m.put("position", position.name());
            m.put("customX", (long) customX);
            m.put("customY", (long) customY);
            m.put("scalePercent", (long) scalePercent);
            m.put("showDiskWarningMb", showDiskWarningMb);
            m.put("showShadowBufferBar", showShadowBufferBar);
            m.put("soundCueOnStartStopSave", soundCueOnStartStopSave);
            m.put("toastNotifications", toastNotifications);
            return m;
        }
    }

    public record Editor(
            RwEnums.Theme theme,
            RwEnums.ColorblindPalette colorblindPalette,
            RwEnums.LayoutMode layoutMode,
            boolean autoGenerateProxies,
            int proxyHeight,
            boolean timelineSnap,
            int autoSaveProjectSeconds) {

        static Editor defaults() {
            return new Editor(RwEnums.Theme.DARK_MODERN, RwEnums.ColorblindPalette.NONE,
                    RwEnums.LayoutMode.AUTO, true, 540, true, 30);
        }

        static Editor from(Map<String, Object> m) {
            return new Editor(
                    Json.asEnum(m.get("theme"), RwEnums.Theme.class, RwEnums.Theme.DARK_MODERN),
                    Json.asEnum(m.get("colorblindPalette"), RwEnums.ColorblindPalette.class,
                            RwEnums.ColorblindPalette.NONE),
                    Json.asEnum(m.get("layoutMode"), RwEnums.LayoutMode.class, RwEnums.LayoutMode.AUTO),
                    Json.asBool(m.get("autoGenerateProxies"), true),
                    (int) Json.asLong(m.get("proxyHeight"), 540L),
                    Json.asBool(m.get("timelineSnap"), true),
                    (int) Json.asLong(m.get("autoSaveProjectSeconds"), 30L));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("theme", theme.name());
            m.put("colorblindPalette", colorblindPalette.name());
            m.put("layoutMode", layoutMode.name());
            m.put("autoGenerateProxies", autoGenerateProxies);
            m.put("proxyHeight", (long) proxyHeight);
            m.put("timelineSnap", timelineSnap);
            m.put("autoSaveProjectSeconds", (long) autoSaveProjectSeconds);
            return m;
        }
    }

    public record SceneCache(
            boolean enabled,
            boolean showCompetitiveWarning,
            List<String> excludedServerDomains,
            int snapshotIntervalTicks,
            double maxEntityDistance,
            int maxEntitiesPerSnapshot,
            boolean captureParticles,
            boolean freecamNoclipDefault,
            double freecamBaseSpeed) {

        static SceneCache defaults() {
            return new SceneCache(false, true, List.of(), 20, 64.0d, 512,
                    true, true, 1.0d);
        }

        static SceneCache from(Map<String, Object> m) {
            List<String> domains = new ArrayList<>();
            for (Object o : Json.asList(m.get("excludedServerDomains"))) {
                if (o instanceof String s && !s.isBlank()) {
                    domains.add(s.trim().toLowerCase());
                }
            }
            return new SceneCache(
                    Json.asBool(m.get("enabled"), false),
                    Json.asBool(m.get("showCompetitiveWarning"), true),
                    List.copyOf(domains),
                    (int) Json.asLong(m.get("snapshotIntervalTicks"), 20L),
                    Json.asDouble(m.get("maxEntityDistance"), 64.0d),
                    (int) Json.asLong(m.get("maxEntitiesPerSnapshot"), 512L),
                    Json.asBool(m.get("captureParticles"), true),
                    Json.asBool(m.get("freecamNoclipDefault"), true),
                    Json.asDouble(m.get("freecamBaseSpeed"), 1.0d));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("enabled", enabled);
            m.put("showCompetitiveWarning", showCompetitiveWarning);
            m.put("excludedServerDomains", excludedServerDomains);
            m.put("snapshotIntervalTicks", (long) snapshotIntervalTicks);
            m.put("maxEntityDistance", maxEntityDistance);
            m.put("maxEntitiesPerSnapshot", (long) maxEntitiesPerSnapshot);
            m.put("captureParticles", captureParticles);
            m.put("freecamNoclipDefault", freecamNoclipDefault);
            m.put("freecamBaseSpeed", freecamBaseSpeed);
            return m;
        }
    }

    public record Privacy(
            boolean hidePlayerNamesPreCapture,
            boolean hidePrivateChatPreCapture,
            boolean hideScoreboardPreCapture,
            boolean includeSingleplayerSeed,
            boolean anonymizeServerLabelOnExport,
            boolean requireVoiceConsentBanner) {

        static Privacy defaults() {
            return new Privacy(false, false, false, false, false, false);
        }

        static Privacy from(Map<String, Object> m) {
            return new Privacy(
                    Json.asBool(m.get("hidePlayerNamesPreCapture"), false),
                    Json.asBool(m.get("hidePrivateChatPreCapture"), false),
                    Json.asBool(m.get("hideScoreboardPreCapture"), false),
                    Json.asBool(m.get("includeSingleplayerSeed"), false),
                    Json.asBool(m.get("anonymizeServerLabelOnExport"), false),
                    Json.asBool(m.get("requireVoiceConsentBanner"), false));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("hidePlayerNamesPreCapture", hidePlayerNamesPreCapture);
            m.put("hidePrivateChatPreCapture", hidePrivateChatPreCapture);
            m.put("hideScoreboardPreCapture", hideScoreboardPreCapture);
            m.put("includeSingleplayerSeed", includeSingleplayerSeed);
            m.put("anonymizeServerLabelOnExport", anonymizeServerLabelOnExport);
            m.put("requireVoiceConsentBanner", requireVoiceConsentBanner);
            return m;
        }
    }

    public record Advanced(
            int zstdLevel,
            int maxParallelWorkers,
            boolean enableDiagnosticsDump,
            boolean disableCrashRecovery,
            boolean suppressCompatWarnings,
            boolean safeModeActive) {

        static Advanced defaults() {
            return new Advanced(3, 0, true, false, false, false);
        }

        static Advanced from(Map<String, Object> m) {
            return new Advanced(
                    (int) Json.asLong(m.get("zstdLevel"), 3L),
                    (int) Json.asLong(m.get("maxParallelWorkers"), 0L),
                    Json.asBool(m.get("enableDiagnosticsDump"), true),
                    Json.asBool(m.get("disableCrashRecovery"), false),
                    Json.asBool(m.get("suppressCompatWarnings"), false),
                    Json.asBool(m.get("safeModeActive"), false));
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("zstdLevel", (long) zstdLevel);
            m.put("maxParallelWorkers", (long) maxParallelWorkers);
            m.put("enableDiagnosticsDump", enableDiagnosticsDump);
            m.put("disableCrashRecovery", disableCrashRecovery);
            m.put("suppressCompatWarnings", suppressCompatWarnings);
            m.put("safeModeActive", safeModeActive);
            return m;
        }
    }

    /* ----------------------------- instance ----------------------------- */

    public static RewindConfig defaults() {
        return new RewindConfig(General.defaults(), Capture.defaults(), ShadowRewind.defaults(),
                Audio.defaults(), Encoding.defaults(), Hud.defaults(), Editor.defaults(),
                SceneCache.defaults(), Privacy.defaults(), Advanced.defaults());
    }

    public Map<String, Object> toJsonMap() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", (long) SCHEMA_VERSION);
        root.put("general", general.toMap());
        root.put("capture", capture.toMap());
        root.put("shadowRewind", shadowRewind.toMap());
        root.put("audio", audio.toMap());
        root.put("encoding", encoding.toMap());
        root.put("hud", hud.toMap());
        root.put("editor", editor.toMap());
        root.put("sceneCache", sceneCache.toMap());
        root.put("privacy", privacy.toMap());
        root.put("advanced", advanced.toMap());
        return root;
    }

    public String toJson() {
        return Json.write(toJsonMap());
    }

    public String toJsonPretty() {
        return Json.writePretty(toJsonMap());
    }

    /** Parse strict JSON text into a config; unknown keys are ignored, bad types fall back to defaults. */
    public static RewindConfig fromJson(String text) {
        Object root = Json.parse(text);
        if (!(root instanceof Map)) {
            throw new Json.JsonException("config root must be an object");
        }
        return fromJsonMap(Json.asMap(root));
    }

    public static RewindConfig fromJsonMap(Map<String, Object> root) {
        return new RewindConfig(
                General.from(Json.asMap(root.get("general"))),
                Capture.from(Json.asMap(root.get("capture"))),
                ShadowRewind.from(Json.asMap(root.get("shadowRewind"))),
                Audio.from(Json.asMap(root.get("audio"))),
                Encoding.from(Json.asMap(root.get("encoding"))),
                Hud.from(Json.asMap(root.get("hud"))),
                Editor.from(Json.asMap(root.get("editor"))),
                SceneCache.from(Json.asMap(root.get("sceneCache"))),
                Privacy.from(Json.asMap(root.get("privacy"))),
                Advanced.from(Json.asMap(root.get("advanced"))));
    }

    /** Never throws: corrupt config text yields a safe default copy (Safe Mode friendly). */
    public static Optional<RewindConfig> tryFromJson(String text) {
        try {
            return Optional.of(fromJson(text));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /* ----------------------------- mutators ----------------------------- */

    public RewindConfig withShadowRewind(ShadowRewind sr) {
        return new RewindConfig(general, capture, sr, audio, encoding, hud, editor, sceneCache, privacy, advanced);
    }

    public RewindConfig withAdvanced(Advanced a) {
        return new RewindConfig(general, capture, shadowRewind, audio, encoding, hud, editor, sceneCache, privacy, a);
    }

    public RewindConfig withGeneral(General g) {
        return new RewindConfig(g, capture, shadowRewind, audio, encoding, hud, editor, sceneCache, privacy, advanced);
    }

    public RewindConfig withSceneCache(SceneCache sc) {
        return new RewindConfig(general, capture, shadowRewind, audio, encoding, hud, editor, sc, privacy, advanced);
    }
}
