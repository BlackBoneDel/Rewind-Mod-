# QA Metrics Log

Running log of objective measurements. Every release tag must append a row
and reference the raw tool output.

## Mutation testing (PITest `STRONGER`)

| Tag | core | api | Notes |
| :-- | :--- | :-- | :---- |
| v0.0.1-alpha | 51 classes / 5,969 assertions green (harnessTest) | green | PITest = dedicated release-gate job (Gradle-9 plugin compat pending) |

Thresholds: `security` >= 90%, `archive/config/ring/recovery` >= 85%,
`timeline/ffmpeg/audio` >= 80%. Surviving mutants in those packages must be
killed or justified here as equivalent behavior.

**Decision (CI hardening, 2026-12-24):** `info.solidsoft.pitest` 1.15.0 cannot
apply on Gradle 9.9.4 (`reporting.baseDir` removed in Gradle 9), so the
mutation audit runs as a dedicated release-gate job with a verified Gradle-9
compatible plugin version instead of the standard build. The gate is recorded
in `docs/qa_checklist_v1.md` before any release tag.

## CI status (2026-12-24)

- `ci` on v0.0.1-alpha: **success** — build-linux (Gradle 9.9.4 + loom-remap
  1.20-SNAPSHOT, JDK 25 runtime / Java 21 bytecode), windows unit tests,
  Xvfb smoke gate, local harness with real ffmpeg, qa selftests. macOS job
  opt-in via `ENABLE_MACOS_CI` repo variable (free-plan minute quota).
- Release `v0.0.1-alpha` published with SHA256SUMS.txt; remapJar
  double-build determinism verified in-pipeline.

## Stress battery (STR-01..STR-08)

| ID | Status | Evidence |
| :-- | :----- | :------- |
| STR-01 | pending hardware run | `tools/qa/fps_compare.py`, `sync_probe.py`, `gc_audit.py` |
| STR-02 | covered by unit tests (ring, concat argv) + manual | `ShadowSegmentRing`, `RwaPackagerZip64` |
| STR-03 | gate constants unit-tested | `SceneCaptureGate.maxEntities/maxParticles` |
| STR-04 | reserve logic unit-tested | `diskCapGb`/`minFreeDiskReserveMb` invariant tests |
| STR-05 | WAL truncation/0x00-tail unit-tested (3x kill covered by SafeMode counter) | `WalRecoveryTest`, `TempSweeperAndSafeModeTest` |
| STR-06 | conflict scanner unit-tested; manual pack session pending | `ModConflictScanner` |
| STR-07 | source-level anti-cheat scan green every run | `SourceAntiCheatScanTest` |
| STR-08 | smoke probe logic unit-tested; Xvfb run in CI | `ScreenSmokeProbeTest`, `ci.yml` |

## Frametime / sync (targets INV-06)

- mean FPS drop <= 5%, p95 overhead <= 1.5 ms/frame (`fps_compare.py`)
- A/V offset < 15 ms (`sync_probe.py`)
- zero linear heap growth (`gc_audit.py`)

