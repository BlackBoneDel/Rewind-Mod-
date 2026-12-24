# RewindAnything

**[Download v0.0.1-alpha](https://github.com/BlackBoneDel/Rewind-Mod-/releases/tag/v0.0.1-alpha)** —
Fabric `1.21.11` client mod jar (`fabric-client-0.0.1-alpha.jar`, bundles
`:core`/`:api`/zstd via jar-in-jar; loader >= 0.20.1).

**OBS-style screen recording + Lunar-style editor, inside Minecraft.**
A client-side-only Fabric mod for **Minecraft 1.21.11** — record the whole
screen (menus, other windows, your desktop) *plus* an optional in-world
scene layer, then edit with a real timeline: speed ramps, keyframes,
blur boxes, vertical reframing, and local event markers.

```
   ┌──────────────────────────── RewindAnything ───────────────────────────┐
   │  :core (pure Java)          :api (embedding)      :vulkan-bridge      │
   │  capture · ffmpeg · audio   events · markers      VulkanMod PoC guard │
   │  ring · recovery · archive  isolation                                 │
   │        └────────────── :fabric-client (1.21.11) ──────────┘           │
   └───────────────────────────────────────────────────────────────────────┘
```

## Highlights

- **Screen + Scene capture modes.** SCREEN_ONLY always works;
  SCREEN_PLUS_SCENE additionally reconstructs the world from entity
  snapshots — gated by a hardware PoC verdict, a per-server exclusion list
  and Safe Mode (INV-09).
- **Shadow Rewind (optional, off by default).** A rolling 10-minute buffer
  of 2-second segments; press F10 to save the last moments. Zstd-compressed,
  disk-capped, FIFO-cleaned, with pin/unpin.
- **OBS-grade FFmpeg pipeline.** NVENC/AMF/QSV/VideoToolbox detection,
  LGPL (`libopenh264`) vs GPL (`libx264`) channel awareness, bt709/tv color
  stack, CFR pacing with duplicate-frame filler, target-size bitrate math.
  FFmpeg is **never bundled** — verified Ed25519-signed download or your own
  install (INV-05).
- **Editor.** 200-step undo, waveform thumbnails, seek debouncing, decoded
  frame ring for instant scrubbing, export presets 720p→4K and 9:16.
- **Anti-cheat safe by construction.** Zero packet interception, zero live
  freecam in multiplayer, zero network classes in the module graph (INV-01,
  INV-02, enforced by ArchUnit + a source-level scanner on every run).
- **Honest diagnostics.** Anonymized logs (paths, IPs, servers), rate
  limiting, crash recovery WAL with 0x00-tail tolerance, Safe Mode after
  repeated crashes.

## Anti-Cheat Safe

RewindAnything never reads, hooks or modifies network traffic. The module
graph is checked in CI: no `io.netty`, no `net.minecraft.network`, no packet
classes — and `:vulkan-bridge` additionally never touches OpenGL. Offline
playback camera features (freecam/orbit in your own worlds and exports)
require an internally-issued capability token that **cannot** exist while
connected to a remote server. Competitive servers can be excluded per
domain; the scene layer then degrades to SCREEN_ONLY.

## Licenses

| Component | License |
| :-- | :-- |
| RewindAnything code | **MIT** |
| FFmpeg (user-provided, never bundled) | LGPL-2.1 or GPLv3 (your channel choice) |
| OpenH264 (binary downloaded by user) | Cisco BSD-2 + patent caveats |
| Fonts used by the editor UI | **SIL OFL 1.1** |

See `LICENSE`, `NOTICE` and `SECURITY.md`.

## AI transparency

Developed with AI assistance under human direction — full disclosure and
policy in [`docs/AI_DISCLOSURE.md`](docs/AI_DISCLOSURE.md). All artwork is
human-made; no AI-generated images are shipped.

## Installation

1. Install **Fabric Loader >= 0.20.1** for Minecraft **1.21.11**.
2. Drop the mod jar into `mods/`. (Fabric API recommended.)
3. Have FFmpeg on `PATH`, or let the mod fetch a signed build on first use.
4. Default keys: **Shift+R** record, **F10** save shadow clip,
   **Ctrl+Shift+E** editor (all configurable).

## Shortcuts

| Key | Action |
| :-- | :-- |
| Shift+R | Start/stop recording |
| Shift+P | Pause/resume recording |
| F10 | Save last N seconds (Shadow Rewind) |
| M (in editor) | Drop marker at playhead |
| Ctrl+Shift+E | Open gallery/editor |
| F3+T | Reload resources (audio device re-engage after other mods yield) |

## Building

```bash
./gradlew build          # full multi-module build (network + real toolchain)
tools/localtest/run_tests.sh   # offline pure-Java test harness (51 classes)
tools/qa/sync_probe.py --video rec.mp4
tools/qa/fps_compare.py --video baseline.mp4,recorded.mp4
tools/qa/gc_audit.py --log gc.log
```

## Documentation

- [`docs/API_GUIDE.md`](docs/API_GUIDE.md) — embedding API
- [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md) — FFmpeg, Optimus, Flatpak, Safe Mode
- [`docs/compat_notes.md`](docs/compat_notes.md) — VulkanMod PoC, conflicts, loopback audio
- [`docs/porting_guide_26_1.md`](docs/porting_guide_26_1.md) — Minecraft 26.1+ port plan
- [`docs/qa_metrics.md`](docs/qa_metrics.md) / [`docs/qa_checklist_v1.md`](docs/qa_checklist_v1.md)
- [`docs/scene_poc_decision.md`](docs/scene_poc_decision.md)

Español: [`README_ES.md`](README_ES.md)

