# V19 lightning and ground-audio source-contract fixture — 2026-11-24

## Scope and provenance
This fixture executes the archived `DragonLightningV19Tests.java` against the exact current main-branch blobs of:
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonLightningV19Visual.java` (blob `5f42f9b51e751515897637fa9b5e6f500293af01`)
- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioV19.java` (blob `1ccde87849bbb896390db96ac6270413931c5916`)

The archived test source is `recovery/2026-11-dragonborn/by-patch/Realmforge-V19-Thunder-Lightning-Patch/developer_source/DragonLightningV19Tests.java` (blob `e9d37399115fd6c3da80ce93047f02ac1e096666`). The main-source blob hashes were confirmed by `git hash-object` in the temporary checkout-equivalent fixture.

## Reproduction
Run `bash recovery/v19-source-contract-2026-11-24/verify.sh` on Java 21.

The harness supplies synthetic stubs for Minecraft API types and `DragonBreathLightningV16`'s ribbon sink. It records geometry endpoints and sound calls. This verifies the V19 source's deterministic geometry policy and audio policy in isolation, including:
- bounded narrow beam, segment count, mouth start, strike endpoint and jagged trunk
- connected ground arcs constrained to near-ground height
- storm particle suppression, poison isolation and coalesced per-chunk audio cooldown at 54/55 ticks

## Limitations
The stubs do **not** verify actual Minecraft/NeoForge linkage, GPU vertex rendering, particle registration, sounds.json/resource loading, server/client runtime, performance, or the original V16 ribbon implementation. The full Gradle/NeoForge build and in-world tests remain required. No production files, registry, save, packet, or gameplay changes are included.

## Rollback
Remove this fixture directory. It does not alter save or network compatibility.
