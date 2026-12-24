# AI Disclosure (C02, V4-05, Modrinth 2026 rules)

RewindAnything is developed **with substantial AI assistance under human
direction**. This page exists to comply with the Modrinth 2026 disclosure
rules (section 6.1) and to be honest with users.

## What AI did

- Authored the multi-module Gradle scaffold, the pure-Java `:core` pipeline
  (config, capture planning, FFmpeg argv building, audio DSP, shadow ring,
  recovery, archive, timeline), the `:api` embedding surface, the
  `:vulkan-bridge` guard and the `:fabric-client` planner/simulator scaffold.
- Wrote the unit test suite (51 test classes, ~6,000 assertions) and the
  local compile harness (`tools/localtest/`).
- Drafted documentation, CI workflows and the QA measurement kit
  (`tools/qa/`).

## What humans did and still do

- Product direction, feature selection, invariant definition
  (INV-01..INV-10) and review of every architectural decision.
- Review and validation of generated code before each release tag.
- **All artwork**: the mod icon, banners and screenshots are created or
  captured by humans. **No AI-generated imagery is shipped or uploaded**
  (Modrinth section 6.2).
- Manual gameplay validation of every milestone, including anti-cheat
  sandbox sessions (STR-07).

## Policy

- Every release marks the applicable Modrinth flags
  (`AI-generated code`) and evaluates `Contains external system interactions`
  (on-demand FFmpeg download, OS audio monitoring, trash operations).
- Reproducibility: the full build and test suite run from source without any
  network access to proprietary services.

