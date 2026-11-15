# V3 Core-Focused Dragon Fire

Target: `realmforge-1.6.2-dragonborn.18.jar` or the matching V2 FX patch.

## Changes
- Existing compiled `DragonBreathEffects.emit` now redirects fire rendering lanes toward the axis with three core lanes, two middle lanes, and two outer lanes. The visual impact ray is adjusted on the client for these lanes; combat/server range, damage and hazard logic are unchanged.
- Main fire particle calls are routed through new `DragonBreathLayers.emitFlow`, which applies a yellow-gold core, orange combustion, and smaller translucent red outer tongues, and adds one small bright core filler.
- Existing V2 `Plume`, embers, and ground hazard visual classes are included unchanged in the patch, to support installation on the original JAR as well as V2.
- Non-FIRE breaths retain their original appearance (the helper bypasses them).

## Tested
- Java bytecode emitter call sites and access patch verified.
- Headless tests: 3:1:1 active core/middle/outer population, cone radial ordering, color-layer separation, non-fire passthrough.
- V2 lifecycle test: contraction/fade and ember grounding/fizzle; smoke count threshold has statistical variance.
- JAR integrity / class hashes checked.

## Limitations
- Rendered preview is conceptual; no in-game Minecraft/NeoForge test has been run.
- Directly patched compiled JAR because matching source for 1.6.2 Dragonborn.18 is not on repository main.
- Main game damage and terrain-fire rules intentionally untouched.
