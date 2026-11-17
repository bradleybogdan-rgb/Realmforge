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

## Construction validation follow-up — 2026-11-17

Code commit `9343c49c22d58d0b9027e86863fe39776b6d62c1`. The preceding smoke-test evidence is historical. Reserve gate frame/guard shoulders; keep stairs out of gate and tower envelopes; prevent routing through solid rising stairs; protect actual entrance corridors from stairs and partitions; accept only direct supported defensive wall wings. Changes target opt-in authored mode.

Executed Java 21 standalone tests: 54/61 composition passed; 53/61 complete fort accepted with 53 distinct signatures. On the same additional seeds 1–30 and 32–61, V7D.5 passes 52/60 versus V7D.4 5/60. Exact committed audit harness rerun reproduced all accepted exports byte-for-byte. No substitute seeds. All 53 independently parsed and audited (door pairing, 371 paired beds, fixtures, recorded routes, stair facing, grounded solids, block entities). Families: OFFSET 10, COURTYARD 9, RIDGE 9, GATEHOUSE 9, STEPPED 8, POLYGON 8. Rejections: 17/24/28/51 circulation; 29/53 packing; 50 enclosure obstructs navigation; 59 unsupported wall interface. No failed schematic accepted.

Legacy: 32 meshes, 2,440,821 assertions passed; legacy seed 31 unchanged SHA-256 851bf342c70d5df863bc286f47abffa79cc874d919d2d126d6669f7618773579. New opt-in seed 31 intentionally yields a courtyard layout. Matched-camera block previews inspected; some yards remain underused. Standalone Java 21 tests are not NeoForge compilation or Minecraft/NPC runtime testing. Shared-wall clusters, elevated galleries and subdivided wards remain outstanding. CI not claimed passing. Main unchanged.
