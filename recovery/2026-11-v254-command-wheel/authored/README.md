# Realmforge V25.4 — Command Wheel / Targets / Patrol Marker

Base: `realmforge-1.6.2-dragonborn.18-command-wheel-v25.3-RENDER-FIX-TEST.jar`
Output: `realmforge-1.6.2-dragonborn.18-command-wheel-targets-v25.4-TEST.jar`
Target: Minecraft 1.21.1 / NeoForge 21.1.x / Java 21

## Changes

- Smaller central wheel text bounds (142 => 101 logical texture units) to prevent clipping into the blue center ring.
- Five evenly spaced main wheel commands: Guard, Stay, Follow, Hunt, Targets. Patrol removed from wheel; use right-click waypoints and close the movement loop to patrol.
- 2048x2048 five-slice background / hover assets, retaining gold capability-specific outer actions and the prior smooth edges.
- First patrol waypoint has a small start ring in Realmforge's existing in-world route preview when the player's selected regiment has a start location. This is **not** a separately implemented Xaero map marker.
- Targets wheel selection cycles through Hostile, Neutral, Hostile + Neutral and any locally saved custom profile names. Cycle past these to enter Customize.
- Custom target editor lists registered non-MISC creature/monster entities grouped by Hostile / Neutral / Peaceful; per-entity rules are Offensive / Defensive / Ignore. Create, copy, rename and delete custom profiles; reset category to built-in defaults.
- Local custom profiles are stored in `<gameDir>/config/realmforge_target_profiles.properties`. Applied regiment target modes and overrides are saved in Realmforge's patrol SavedData; entity companions have policy data saved on their entity NBT.
- New `tg:` packet actions are owner-checked server-side. The targeting rules are used in the regiment fallback-target search and dragon's established `targetAllowed` logic, with an additional guard on nearby owned vanilla tames. Existing kingdom ally checks in the regiment search remain in place.
- Preserves the previously fixed rendering signatures from V25.3, Tab + scroll selection and the V25 route data.

## Important limitations

- The JAR has **not been launched in Minecraft**; test with a backed-up world. Incremental bytecode modifications were validated with ASM, with new Java compiled against offline API *test stubs*, **not** the actual NeoForge dev libraries. Previously fixed API linkage errors demonstrate that a full integration test remains necessary.
- Target policies cannot force an AI system to take actions it doesn't already know how to take. Some third-party tame and follower AI implementations will require adapters; the nearby tame filter stops disallowed targets but does not supply new offensive behavior.
- The editor excludes `MobCategory.MISC` because it contains projectiles, items, and other non-mobs; unusual modded mobs registered there are not exposed.
- An applied named custom profile is a snapshot of overrides sent to the server; renaming or changing a profile afterwards does not retroactively update a regiment without applying it again.
- Custom rules do not override the existing NPC kingdom diplomacy protections or force friendly kingdom mobs to become hostile.
- Multiplayer profile definitions are local to the client. Applied rules on the server persist, but sharing client-defined profile names across machines is not included.
- Existing attack-move/route code is preserved as-is.

## Verification

- All ten patched classes passed ASM `BasicInterpreter` analysis.
- `java -Xverify:all -cp build TestV254` passed 12 category/default-rule, NBT round-trip, five-slice/submenu checks.
- GUI textures validated at RGBA 2048x2048.
- Complete JAR ZIP integrity passed with no duplicate entries (2,263 entries); changed-file audit limited modifications to Realmforge.
- Actual Minecraft GUI launch, network communication, AI and Xaero map interaction **not tested**.

## Rebuilding note

`PatchV254.java` is an incremental bytecode patch (JDK internal ASM); `build_v254.py` assembles the mod from the exact named base JAR and compiled helpers. `draw_five_wheel.py` generates the new artwork. The `stubs/` folder is only for offline compilation / testing and **must not be distributed as mod classes**. Prefer a full NeoForge development build with actual dependencies before production release.

## Installation

Only install one Realmforge `.jar`. Remove V25.3 / older test JARs before testing V25.4. Keep your existing WebGUI 2.0 dependency. Do not test in an unbacked production world.
