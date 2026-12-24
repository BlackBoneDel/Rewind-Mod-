# Security Policy — RewindAnything

## Supported versions
| Version | Supported |
|---------|-----------|
| `1.21.11-lts` line | ✅ |
| Older alphas/betas | ❌ (upgrade) |

## Reporting a vulnerability
Email: security@rewindanything.invalid (placeholder until publication) or use
GitHub **Private vulnerability reporting** on this repository. Please include
an anonymized diagnostic bundle (`DiagnosticBundleBuilder` output) if possible.
Do not attach raw recordings.

## Hard guarantees (non-negotiable invariants)
1. **INV-01 — Zero network interception.** The mod never imports or mixins
   into `net.minecraft.network.*`, `io.netty.*`, `Connection`,
   `PacketDecoder/Encoder`, `ClientCommonPacketListenerImpl`. Enforced by
   ArchUnit in CI.
2. **INV-02 — Zero live freecam.** Free camera exists only inside an offline
   playback session guarded by `PlaybackCapabilityToken`.
3. **INV-03 — Shadow Rewind OFF by default.**
4. **INV-05 — No FFmpeg binaries bundled.** Downloads are opt-in,
   Ed25519-manifest + SHA-256 verified, LGPL/GPLv3 channels only, never
   `nonfree`, and every invocation is forced to
   `-protocol_whitelist file,pipe` (blocks libcurl/http/concat attacks).
5. **INV-09 — Competitive safety.** `SCREEN_PLUS_SCENE` is off by default,
   warns about deferred X-Ray, and auto-degrades to `SCREEN_ONLY` on
   excluded server domains.
6. **INV-10 — Supply chain.** GitHub Actions pinned by full commit SHA,
   Dependabot on Gradle + Actions, `zstd-jni >= 1.6.0-2`.

## Import sanitization
`.rwa` archives and `.rwa-proj` projects are validated
(`RwaArchiveValidator` / `ProjectImportSanitizer`): zip-slip, symlinks,
absolute paths, NUL bytes, JSON depth > 16, expansion ratio > 100× and quota
> 50% of free disk are rejected before any file is written.
