# Porting Guide — Minecraft 26.1+ (V4-01)

The primary target is Minecraft `1.21.11` with the obfuscated mappings and
the **`net.fabricmc.fabric-loom-remap`** plugin (`modImplementation` /
`remapJar`).

For the unobfuscated **26.1+** line a separate module `:fabric-26-1` ports
`PlatformRenderAdapter` using:

| Aspect | 1.21.11 (today) | 26.1+ |
| :-- | :-- | :-- |
| Loom plugin id | `net.fabricmc.fabric-loom-remap` | `net.fabricmc.fabric-loom` |
| Loom / Gradle | **1.20-SNAPSHOT** (CI-verified; plan's 2.0.0-alpha.9 does not resolve) / 9.9.4 | 1.15+ / Gradle 9.4+ |
| JVM | 21 | **25** (Gradle JVM minimum) |
| Dependency scope | `modImplementation` | `implementation` |
| Packaging | `remapJar` | `jar` |
| Fabric API module | `fabric-api` (mod dependency) | `fabric-api` |

Steps:

1. Create `:fabric-26-1` mirroring `:fabric-client` package structure; only
   the adapter implementations and Mixins differ.
2. Keep `:core`, `:api`, `:vulkan-bridge` untouched — they are pure Java and
   shared verbatim.
3. Run `ArchAntiCheatTest` on both modules; the anti-cheat invariants
   (INV-01) apply unchanged.
4. Validate the `FrameCapturePlanner` action matrix against the new window
   lifecycle (`TC-F4-M3-02`) before tagging.

