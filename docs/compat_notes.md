# Compatibility Notes

Decision log for external-mod and platform interactions. Every feature flag
or PoC verdict is recorded here.

## VulkanMod staging capture (M2.4-PoC)

- Status: **NOT_RUN** (no VulkanMod in CI sandbox). The bridge module
  `:vulkan-bridge` is isolated (no `org.lwjgl.opengl`, no Minecraft classes —
  enforced by `ArchAntiCheatTest` and the runtime guard).
- Spike checklist: staging `VkBuffer` (host-visible coherent),
  `vkCmdCopyImageToBuffer`, layout barriers
  (COLOR_ATTACHMENT -> TRANSFER -> restore), BGRA/sRGB color correctness,
  swapchain recreation on F11/resize.
- Verdict rules: all checks pass -> **GO**; >= 70% -> **EXPERIMENTAL**
  (opt-in flag, never silent); otherwise **NO_GO**. Record the outcome in
  `docs/scene_poc_decision.md` and tag releases accordingly.

## Scene capture PoC (INV-09)

- Scene layer (SCREEN_PLUS_SCENE) activates only when the PoC verdict is
  **GO**, the server is not excluded by `ServerExclusionPolicy`, and Safe
  Mode is off. Otherwise the mod degrades to SCREEN_ONLY. See
  `docs/scene_poc_decision.md`.

## Audio loopback

- `alcLoopbackOpenDeviceSOFT` availability must be validated per platform;
  when another voice mod holds the device the planner yields to the OS app
  loopback, then disables. F3+T re-engage only when the device is free again.

## Recorder-mod conflicts (C45)

- ReplayMod and Flashback are **CRITICAL** conflicts (same render-hook
  surface). The diagnostics bundle reports them and Safe Mode suppresses
  recording hooks.

## Windows font loading (C33)

- drawtext is always given `fontfile=` (fontconfig disabled); Windows paths
  are escaped as `C\:/...` for the filter graph.

