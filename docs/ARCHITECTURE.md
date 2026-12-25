# RewindAnything — Architecture

> Companion to `docs/porting_guide_26_1.md`, `docs/API_GUIDE.md` and
> `docs/qa_checklist_v1.md`. This document describes the current code
> organization (v0.0.1-alpha) and the invariant contract between modules.
> The product specification lives in the master plan (V4); where this file
> and the plan disagree, the plan wins and this file must be updated.

## 1. Modules

| Module | Depends on | Contains | Must never import |
| :-- | :-- | :-- | :-- |
| `api` | — | Public integration surface (`RewindApi`, `ApiEvents`, `ApiListenerRegistry`, `SceneSerializerRegistry`, `TimelineMarkerService`) | `net.minecraft`, `com.mojang`, `org.lwjgl`, `fabricmc` |
| `core` | `api` | All engine logic: capture, ring, timeline, ffmpeg, audio, memory, security, diagnostics, recovery, config, util | `net.minecraft`, `com.mojang`, `org.lwjgl`, `fabricmc` |
| `vulkan-bridge` | `core` (types only) | Desktop-duplication capture spike (`VulkanCaptureSpike`) + guard test | `org.lwjgl.opengl`, `net.minecraft`, `com.mojang` |
| `fabric-client` | `core`, `api` | Minecraft glue: entrypoint, keybind wiring, HUD/screens, audio backends, platform adapters | `io.netty`, `net.minecraft.network.*`, `PacketDecoder/Encoder`, `LunarClient` (anti-cheat rules) |

The dependency arrows are enforced at CI time by `ArchAntiCheatTest`
(production sources only, tests exempt) plus a plain source scan for the
forbidden class names. The ArchUnit matchers are **anchored** regexes — do
not widen them.

### Plan-name mapping (audit decisions, 2026-12-24)

The master plan names a few classes that resolve to existing components;
these decisions are final for v0.x:

* **ProcessSupervisor** → implemented as `core/…/ffmpeg/ManagedFfmpegProcess`
  (process lifecycle, `q`-stop graceful stop, pid files for orphan reaping,
  graceful→destroy→destroyForcibly escalation). No separate class is planned.
* **InputActionRouter** → **deferred to v1.4** by the plan itself. The
  current keybind wiring lives in the fabric-client entrypoint; when the
  router arrives it must sit behind `PlatformRenderAdapter` like the rest
  of the input surface.

## 2. Client-only, no-network contract

`fabric.mod.json` declares `"environment": "client"`, a `clientSideOnly`
custom entry, and `noNetworkPackets`. Nothing in any module may register a
network channel or touch `ClientConnection`/`ClientPlayNetworkHandler`
(exceptions are only allowed for *detecting* live-multiplayer state, see
`LiveFreecamGuard`, which compares a connection token to decide whether
scene capture — the offline free camera — is permitted).

## 3. Capture pipeline (core)

```
GL/desktop frames → DirectBufferPool (recycled NV12/RGBA buffers)
                  → RecordingStateMachine (IDLE→RECORDING→PAUSED→STOPPING)
                  → BackpressureController (q ≥ 0.85 ⇒ DROP_OLDEST)
                  → FramePacer (CFR; duplicate-on-starvation via CfrFrameFiller,
                    23.976→66.6 ms slot ⇒ 4× dup @2 per plan table)
                  → DecodedFrameRing (timeline preview + Shadow Rewind buffer)
                  → ffmpeg (ManagedFfmpegProcess + ProgressStateTracker,
                    pid files in temp/ for TempSweeper orphan reaping)
```

* Caps by memory profile (`MemoryBudgets`): LOW 60 s / BALANCED 120 s /
  CREATOR 240 s of ring; `StorageEstimator` gives the per-resolution
  numbers shown in the wizard (720p 5000 MB/h … 2160p 60000 MB/h at 30 fps).
* `ProxySpec` derives the editor preview format per profile (360p LOW,
  540p default, GOP 15, `ultrafast`, `cache/proxy_540p.mkv`).
* `RenderQueueManager` runs export jobs sequentially: hardware encoder
  first, per-job isolation, automatic CPU fallback when the hardware path
  fails or crashes; a job is never silently lost.
* `FfmpegDownloader` + `Ed25519ManifestVerifier` implement the opt-in,
  consent-gated FFmpeg fetch: Ed25519-signed manifest, SHA-256 verified
  artifact, atomic install + chmod, `nonfree` channel always rejected,
  mirror fallback on fetch failure.

## 4. Timeline / editor (core.timeline)

Pure-math module on purpose: every editor behavior is a deterministic
function so it can be property-tested offline.

* `TimelineMath`, `InterpolationMath` (angle unwrap, bezier easing),
  `SpeedRampIntegrator` (variable-speed scrubbing), `SeekDebouncer`
  (300 ms), `CommandStack` (undo/redo, cap 200), `KeyframeTrack`,
  `ProjectDocument` (JSON project persistence), `AudioWaveformBuilder`
  (RMS, cooldown 2 s/5 s), `ResponsiveLayoutCalc` + `TimelineCompositorSpec`
  (layout contract, WCAG-validated palettes via `ColorContrastMath`).

## 5. Fabric layer

`RewindAnythingClient` is a thin entrypoint: it initializes config,
registers keybind actions (Shift+R start/stop, Shift+P pause, F10 shadow
save, M marker, Ctrl+Shift+E gallery/editor — the strings live in
`assets/rewindanything/lang/*.json`), wires HUD, screens, safe mode and the
platform adapter (`PlatformRenderAdapter`, `AdapterContractSimulator` for
headless tests). Phase 2+ rendering glue is intentionally behind the
adapter interface so the engine stays testable without Minecraft.

## 6. Testing pyramid

1. **Unit (offline, dependency-free ECJ harness)** — `tools/localtest/run_tests.sh`
   compiles every `*Test` implementing `dev.rewind.test.Case` with the
   vendored ECJ and reports `N classes passed, M failed, K assertions`.
2. **Property (jqwik)** — `ConfigPropertyFuzzTest` runs only under Gradle
   (excluded from the ECJ harness).
3. **Architecture** — `ArchAntiCheatTest` + source scan (CI only).
4. **Integration (real FFmpeg)** — `FfmpegIntegrationTest` generates
   synthetic WAV/PPM media (`TestMediaGenerator`), muxes a `.mkv` with
   bt709/tv tags and asserts on ffprobe output; skipped cleanly when no
   ffmpeg is present, real in CI (the `local harness` job installs it).
5. **Smoke** — `ScreenSmokeProbe.auditMainScreens` walks the settings /
   gallery / editor screens headlessly (wired via `ScreenSmokeProbeTest`).

## 7. Config & privacy

`RwConfig` + `RwEnums` define the JSON config with schema versioning;
`ConfigSanitizer` rejects dangerous ffmpeg args/flags and confines output
paths to allowed directories. `RewindLogger` anonymizes Windows paths,
usernames, IPv4/IPv6 (rate-limited per category/window) before anything
reaches disk; `DiagnosticsBundle` builds the copy-paste diagnostic with no
identifying data. `SafeModeManager` counts failed startups and degrades
features.
