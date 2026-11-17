# V7D.5 — architecture-first fortress layout prototype

Base: V7D.4 commit 67efbe1eee13dc2b9ccee73294959ab1b4a81614. Opt-in only; default export and live NPC settlement construction unchanged. Revert this commit to remove the alternate planning mode.

- Reserve the gate-side guard envelope (including the projecting entry) before selecting stairs or packing plots.
- Select the longitudinal 23x13 two-floor hall before the keep and smaller buildings; optionally reserve a 7x7 service annex before routing. Hall role is explicit and its unsupported elevated interfaces remain excluded.
- Offset the primary court and reserve an attached side court; support six deterministic outer outlines including stepped, ridge and clipped profiles. No new inner-gate assembly in this iteration.
- Route around reserved solid envelopes, retain five-/three-wide routes, retain wall link and stair validation. Keep at least one supported wall connection. One layout and one full-fort attempt per requested seed; local candidate placement is bounded. Not a new seed-retry mechanism.
- Full acceptance retains V7D.4 gate/hall/fort checks, seven paired beds, at least 15 other authored fixtures, existing physical audit and explicit reservation checks. Rejected seeds are not exported as schematics.
- New task: `./gradlew exportHoldArchitectureFirst -PholdSeed=1 -PholdAttempts=61 -PholdRegion=ARID --no-configuration-cache`. Standalone Java 21: `bash tools/run_hold_architecture_first.sh`. Add a fifth argument `plan-only` for reservation/circulation/composition testing. CSV records stage of rejection; reservation manifest retains outline and origin.

Manual review and full voxel acceptance are distinct; no acceptance improvement, seed-31 byte equality, full NeoForge compilation, live Minecraft navigation, NPC integration or actual gate operation is asserted without execution. The previous benchmark path is retained unchanged. Compare seeds 1..30 and 32..61 separately from the legacy seed31 benchmark.
