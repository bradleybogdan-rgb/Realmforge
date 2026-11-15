# Realmforge Dragon Breath particle patch

Target: user-supplied `realmforge-1.6.2-dragonborn.18.jar` (NeoForge 1.21.1).

## Scope
- Preserve existing range, damage, all flight/movement/entity systems, breath timing, and non-fire breath effects.
- Smooth fire sprites with a lifecycle envelope that blooms, flickers asynchronously and fades/shrinks before removal (no largest-frame reset).
- Longer jet and ground flame lifetimes, with independent per-particle phases.
- Add translucent smoke and glowing cinder layers at a bounded low spawn rate.
- Embers have their own client-side physics, continue descending after the attack stops, persist until colliding with terrain and fizzle for ~13 ticks; 300-tick safety limit if they never find a surface.
- Increase existing ground-hazard custom-fire pulse cadence from every 10 ticks to every 5 ticks, without changing damage every 10 ticks or hazard duration.

## Modified binary files
- `DragonBreathEffects.class`: one call after the original plume() emitter to add cinders/smoke.
- `DragonBreathEffects$Plume.class`: particle lifetime, gravity, flicker, color and alpha curves, independent ember lifecycle.
- `DragonBreathHazards.class`: visual emission cadence only (10 -> 5 ticks); damage remains unchanged.
- `DragonBreathEmbers.class`: new lightweight procedural cinder and soot spawner.

No other original JAR entries are changed.

## Verification performed
- JAR ZIP integrity check completed.
- Java bytecode signatures inspected with javap.
- Headless lifecycle simulation: flame contracts and fades; ground fire does not disappear at peak; ember reaches ground, persists after landing then fades; additional particle density bounded.

## Limitations
- This environment does not run Minecraft / NeoForge, so gameplay rendering and compatibility still require an in-game test.
- The private GitHub main branch did not contain the matching Dragonborn source revision; the uploaded compiled JAR was patched directly. No GitHub changes were made.

## Developer source notes
The included `src/com/bannerclaim/ascendancy/dragonborn/DragonBreathEffects.java` is a **build-only outer skeleton** used to compile the replacement `Plume` nested class against API stubs. **Do not replace** the full production `DragonBreathEffects.java` with this file: it deliberately omits existing game logic. Integrate the `Plume` implementation into the current full source when it becomes available. The API stub files under `src/net/minecraft/...` are only for headless compile/test, not for shipping in the mod. Binary patcher files (`PatchEmitter.java`, `PatchHazards.java`) require JDK internal ASM exports flags and the original class files from the uploaded JAR.
