# Changelog — RewindAnything

All notable changes are documented here. Format based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]
### Added — Phase 0 (`v0.0.1-alpha`, plan V4.0)
- M0.1: multi-project Gradle/Loom scaffold (`:core`, `:api`, `:vulkan-bridge`,
  `:fabric-client`), `net.fabricmc.fabric-loom-remap` for MC 1.21.11,
  reproducible archives, supply-chain policy (Actions pinned by SHA,
  Dependabot, `zstd-jni >= 1.6.0-2`), `PlatformRenderAdapter` contract,
  ArchUnit anti-cheat guard (INV-01), CI matrix (Ubuntu/Windows/macOS ARM64).
- M0.2: `RewindConfig` v1 (schemaVersion 1) with full option surface,
  JSON engine with depth limits, strict `ConfigSanitizer`
  (`-protocol_whitelist file,pipe`, libcurl-safe), config migrators with
  `.bak` backups, `GlobalMemoryBudgetManager` (LOW/BALANCED/CREATOR),
  i18n keys (`en_us`, `es_es`).
- M0.3: security guards (`PlaybackCapabilityToken`, `LiveFreecamGuard`,
  `ServerExclusionPolicy`, `CompetitiveSafetyPolicy`), `SafeModeGuard`,
  `OsDesktopAdapter` (Windows/macOS/Linux/Wayland/Flatpak/Steam Deck),
  diagnostics (anonymized logger, bundle builder, conflict scanner).
- M0.4: 6-level QA pyramid (unit, property/fuzz, mutation, FFmpeg
  integration, Xvfb smoke, `tools/qa/` kit: sync_probe, fps_compare, gc_audit).
### Added — Phase 1 core engine
- M1.1: FFmpeg manager (Ed25519 manifest verification, dual LGPL/GPLv3
  channels, `-progress pipe:1` progress with `out_time_us`, BT.709 capture
  command builder with `-protocol_whitelist file,pipe`, remux `.mkv->.mp4`).
- M1.2: capture math layer (FramePacer CFR, CfrFrameFiller, ResolutionAdapter
  letterbox, DirectBufferPool under memory budget, backpressure controller).
- M1.3: audio DSP layer (AvSyncClock, ClockSkewEstimator, mic jitter
  compensator, mic resampler, PTT gate, gain limiter, atempo chains,
  audio export planner, ducking envelope).
- M1.4: `.rwa-dir` workspace writer, ZIP64 `.rwa` packager (STORED+SHA-256),
  hardened `RwaArchiveValidator`, recording state machine.
- M1.5A: proxy spec, `DecodedFrameRing`, `SeekDebouncer`, waveform builder.
- M1.5B: `TimelineMath`, `TimelineCompositorSpec`, `ExportJobBuilder`
  (BT.709 export), responsive layout calc.
### Added — Phase 2+ engine modules
- M2.1: Shadow Rewind ring (autonomous `.mkv` segments, pin tracking,
  storage estimator, single-encode fanout).
- M2.2: crash recovery WAL (JSONL + CRC32 + 0x00 tolerance), temp sweeper.
- M2.3: gallery index service, safe file ops, project migration backups.
- M3.x: NLE project document, undo/redo command stack, speed ramp
  integrator, keyframe tracks/curves, FFmpeg filter compiler (OFL fonts,
  `fontfile=` escaping), local event detector.
- M4.x: hardware encoder mapper, target-size bitrate calc, render queue
  planner, voice-chat track plumbing hooks (core side).
- Phase 5: repo audits, release package, Modrinth 2026 disclosures docs.

## [0.0.1-alpha] — 2026-12-24
Initial engineering foundation (Phases 0–5 engine + governance).
