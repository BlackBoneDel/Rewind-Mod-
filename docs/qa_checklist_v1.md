# QA Checklist v1.0.0-rc1

- [ ] `tools/localtest/run_tests.sh` green (51 classes) — reproducible, no network
- [ ] CI green: `ci.yml` (SHA-pinned actions, ECJ + real Gradle job)
- [ ] PITest thresholds met (`security` >= 90%, `archive/config/ring/recovery` >= 85%,
      `timeline/ffmpeg/audio` >= 80%) or survivors justified in `docs/qa_metrics.md`
- [ ] STR-01 run recorded: fps_compare p95 <= 1.5 ms, mean drop <= 5%,
      sync_probe < 15 ms, gc_audit zero linear growth
- [ ] STR-04 disk-full stop: HUD warning, clean stop, previous clip intact
- [ ] STR-05 crash recovery 3x: >= 95% segments recovered, Safe Mode after 2 crashes
- [ ] STR-07 anti-cheat session: zero Netty hooks, zero live freecam, exclusion list works
- [ ] STR-08 Xvfb smoke + Flatpak matrix: no double applyBlur, bt709 color OK
- [ ] `SourceAntiCheatScanTest` clean (INV-01 everywhere)
- [ ] Modrinth flags set: AI-generated code, external system interactions evaluated
- [ ] Icon/banners human-made (no AI imagery)
- [ ] `docs/compat_notes.md` verdicts updated; release notes drafted

