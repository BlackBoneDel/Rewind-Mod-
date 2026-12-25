# Changelog — RewindAnything

All notable changes are documented here. Format based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### v0.0.2-alpha (2026-12-24) — plan-conformance audit

- Full re-audit against master plan V4.0: all plan-named classes now exist —
  `FfmpegDownloader` (consent-gated, Ed25519-signed manifest, SHA-256,
  atomic install, nonfree always rejected), `RenderQueueManager` (sequential
  queue, HW→CPU fallback, per-job isolation), `ProxySpec` (360p LOW / 540p,
  GOP 15, ultrafast), `TestMediaGenerator` (deterministic WAV/PPM/NV12),
  `ColorContrastMath` (WCAG AA, colorblind palettes).
- Audit decisions documented (`docs/ARCHITECTURE.md`): ProcessSupervisor ≡
  `ManagedFfmpegProcess`; InputActionRouter deferred to v1.4 per plan.
- README keybinds aligned to plan defaults (Shift+R / Shift+P / F10 / M /
  Ctrl+Shift+E) — F8/F9 contradicted plan, code comments and lang files.
- `docs/ARCHITECTURE.md` created (was referenced but missing);
  `docs/MODRINTH_PAGE.md` store-page draft (ES/EN).
- Fixed real bug found by new jqwik property fuzzing:
  `ConfigSanitizer.isInsideDirectory` now resolves relative candidates
  against the authorized root as its contract states.
- Level-4 integration: real-ffmpeg .mkv mux with bt709/tv tags asserted on
  ffprobe output (runs in CI, skips locally without ffmpeg).
- CI hardening: client-smoke job pins temurin 21 (default image JDK could
  not compile -source 17); harness FAIL lines surface as ::error::
  annotations; de-flaked `ManagedFfmpegProcessTest` with a sleep child.
- Local harness: 57 classes / 6,038 assertions green (was 51 / 5,969).

### v0.0.1-alpha (2026-12-24)

- Multi-module build (:core :api :vulkan-bridge :fabric-client) compiles green
  on CI with real Gradle 9.9.4 + fabric-loom-remap **1.20-SNAPSHOT** (plan's
  2.0.0-alpha.9 does not resolve — corrected per CI evidence, V4-01).
- Gradle runtime on JDK 25 (loom 1.20.2 requirement); bytecode target stays
  Java 21 (--release 21) for Minecraft 1.21.11.
- 51-class offline test suite (~6k assertions) runs in CI via harnessTest and
  on all runners; ArchUnit anti-cheat rules enforce INV-01.
- PITest moved out of the standard build (info.solidsoft.pitest 1.15.0 is
  incompatible with Gradle 9) — release-gate job pending Gradle-9-compatible
  plugin version (see docs/qa_metrics.md).
- macOS ARM64 CI job is opt-in via the ENABLE_MACOS_CI repository variable
  (free-plan macOS minute quota).
- fabric-client jar bundles :core/:api/zstd-jni 1.6.0-2 via jar-in-jar; loader
  >= 0.20.1; environment client-only.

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
