## Native multiplayer Dragonborn Codex recovery — November 24, 2026

### Scope
Adds a native read-only Codex screen with a server-authoritative request/snapshot pair. The screen reads the current Dragonborn research view: five chapter plates, field evidence, completion, interpretations, refinement marks, desk coordinates, companion stage/care and activity status. It does not purchase, seal, refine, survey or command anything.

### Compatibility and authority
- No persistent save schema change.
- No new progression or research rules.
- Server validates Dragonborn primary calling, alive status and spectator status before sending a snapshot.
- Snapshot is bounded: five fixed research arrays, five prophecy strings maximum, capped string lengths, and decoder clamps for numeric research values.
- /ascendancy codex and desk interaction retain the optional WebGUI attempt, then fall back to the native screen when that bridge cannot open.
- Client refresh requests are read-only; the server recomputes the view from its current persistent research data and applies a 10-tick request cooldown, cleared on logout.

### Provenance
Recovered UI design cues from the archived feature/dragonborn-wyrmheart-v01 Codex screen, but deliberately did not port its DragonbornGraph purchase/unlock actions. The native screen uses current DragonCodex.CHAPTERS and Dragonborn.view() instead, avoiding the stale branch's discovery/progression dependency.

### Validation
- Static audit: 27 source-contract predicates.
- Python 3.13 source-contract audit; 27 predicate checks manually cross-verified against exact fetched branch sources. Java 21 synthetic API-stub compilation and snapshot codec round-trip/array defensive-copy/decoder-bounds harness passed.
- NOT VERIFIED: full Java/NeoForge compile, client classloading, payload codec execution, screen rendering or multiplayer playtest. GitHub Actions has repeatedly failed before runner assignment.

### Rollback
Remove DragonCodexNetwork.java, DragonCodexScreen.java, the audit, workflow and dated change record, and revert the small ProgressSync, AscendancyCommands and Dragonborn.interactBlock wiring changes. No save migration.


### Audit harness maintenance — November 24, 2026

- Correct the self-test's stale printed count (it claimed 21 despite 27 predicates).
- Self-test now asserts the expected predicate count, unique labels, and boolean predicate shape, and prints the actual count.
- The source-contract workflow executes self-test before the full audit. No production, save, payload or runtime behavior changes.


### Payload protocol compatibility — November 24, 2026

- Bumped the shared `ProgressSync` registrar from protocol `11` to `12` because the native Codex adds two non-optional payload IDs.
- The committed source-contract audit now requires version 12 and rejects the prior value; the audit count is 28.
- Updated client and server are required for this Codex integration. Older payload-set compatibility is not implemented or tested.
