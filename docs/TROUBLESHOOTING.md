# Troubleshooting

## FFmpeg not found / download blocked

RewindAnything never bundles FFmpeg (INV-05). Install it:

- **Windows**: download a GPL or LGPL build, or let the mod fetch a
  verified release (Ed25519 signature checked) into its own directory.
- **Linux**: `sudo apt install ffmpeg` (Flatpak sandboxes need
  `flatpak-spawn --host` — the mod falls back automatically).
- **macOS**: `brew install ffmpeg`.

LGPL vs GPL channel: the LGPL build ships `libopenh264`/`libsvtav1`;
`libx264`/`libx265` require the GPL build. Pick the channel in Settings >
Encoding.

## Optimus / hybrid GPUs

If the active renderer is the iGPU while NVENC lives on the dGPU, the
encoder matcher falls back to the CPU encoder and logs a warning. Force the
dGPU for Minecraft (Windows Graphics Settings) for hardware encoding.

## VulkanMod

The `:vulkan-bridge` is experimental by default. If capture misbehaves,
disable the bridge flag; RewindAnything then records via the OpenGL path.
The bridge must never run with a mod version outside the tested range.

## Flatpak

The sandbox hides host utilities. Folder opening, trash and FFmpeg access
go through `flatpak-spawn --host`. If your Flatpak denies it, grant
`--talk-name=org.freedesktop.Flatpak`.

## Safe Mode

After 2 abnormal startup terminations the mod starts with recording
disabled (`startup.lock`, threshold 2). Clear it from Settings after fixing
the cause.

## ReplayMod / Flashback

They hook the same render surface. Running them together with
RewindAnything is unsupported; the diagnostics bundle flags CRITICAL
conflicts. Choose one recorder.

## A/V drift > 15 ms

Enable Settings > Audio > sync > enableClockSkewCompensation (default on).
Long Bluetooth microphone chains can still drift; prefer USB.

