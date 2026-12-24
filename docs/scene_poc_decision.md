# Scene Capture PoC Decision (INV-09, M4.2)

**Decision: the scene layer ships in v1.1 at the earliest.**

Rationale:

1. Reconstructing the world from entity snapshots requires a validated PoC
   (C41) that has not produced a GO verdict yet.
2. Competitive integrity (INV-09) is non-negotiable: SCREEN_PLUS_SCENE is
   forced down to SCREEN_ONLY whenever
   - the PoC verdict is PENDING or NO_GO,
   - the server is on the user's exclusion list, or
   - Safe Mode is active.
3. Snapshot budgets are hard-capped in code (512 entities, 2000 particles,
   64 blocks) so even a GO verdict cannot balloon memory.

Evidence required to revisit: `docs/compat_notes.md` spike verdict,
`ServerExclusionPolicy` behavior on a live session, PM approval.

