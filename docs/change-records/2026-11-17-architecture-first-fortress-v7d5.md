# V7D.5 — architecture-first fortress layout prototype

Base: V7D.4 commit 67efbe1eee13dc2b9ccee73294959ab1b4a81614. Opt-in only; default export and live NPC settlement construction unchanged. Revert this commit to remove the alternate planning mode.

- Reserve the gate-side guard envelope (including the projecting entry) before selecting stairs or packing plots.
- Select the longitudinal 23x13 two-floor hall before the keep and smaller buildings; optionally reserve a 7x7 service annex before routing. Hall role is explicit and its unsupported elevated interfaces remain excluded.
- Offset the primary court and reserve an attached side court; support six deterministic outer outlines including stepped, ridge and clipped profiles. No new inner-gate assembly in this iteration.
- Route around reserved solid envelopes, retain five-/three-wide routes, retain wall link and stair validation. Keep at least one supported wall connection. One layout and one full-fort attempt per requested seed; local candidate placement is bounded. Not a new seed-retry mechanism.
- Full acceptance retains V7D.4 gate/hall/fort checks, seven paired beds, at least 15 other authored fixtures, existing physical audit and explicit reservation checks. Rejected seeds are not exported as schematics.
- New task: `./gradlew exportHoldArchitectureFirst -PholdSeed=1 -PholdAttempts=61 -PholdRegion=ARID --no-configuration-cache`. Standalone Java 21: `bash tools/run_hold_architecture_first.sh`. Add a fifth argument `plan-only` for reservation/circulation/composition testing. CSV records stage of rejection; reservation manifest retains outline and origin.

Manual review and full voxel acceptance are distinct; no acceptance improvement, seed-31 byte equality, full NeoForge compilation, live Minecraft navigation, NPC integration or actual gate operation is asserted without execution. The previous benchmark path is retained unchanged. Compare seeds 1..30 and 32..61 separately from the legacy seed31 benchmark.

## Local smoke-test evidence — 2026-11-17

Java 21 compilation of whitespace/comment-normalized copies of committed HoldLayoutPlan.java and HoldCirculationPlan.java succeeded (normalized FNV-1a fingerprints 7766bd27 and b0423b82 respectively, verified against b093fd6e21ce580c954cc3c93a7b8295ade10026). A separate local harness checked seeds 1–61 with no seed substitution, deterministic plan equality, gate width/count, stairs, five plots, guard/hall/annex/court reservations, and route widths/intersections. Packing: 60/61; connected reservation checks: 55/61. Excluding legacy benchmark seed 31: 59/60 packing, 54/60 connected. Connected families: stepped 10, courtyard 10, offset 9, gatehouse 9, polygon 9, ridge 8; 19 connected plans with annexes. Seed 31 passed planning and circulation for the new opt-in path; it is not a byte-equivalence test of the previous benchmark.

Composition, spatial, and full-fort audit execution remain unverified. GitHub Actions run 44141406425 failed with no reported job steps or artifacts, and log download returned 404. Cause unknown. Do not compare the 54 planning passes directly to the 5/60 V7D.4 full-fort acceptances. No new schematic or installable mod JAR is certified.
