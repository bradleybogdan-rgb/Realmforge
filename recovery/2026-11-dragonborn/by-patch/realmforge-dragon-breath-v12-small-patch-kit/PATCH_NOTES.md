# Realmforge V12 – continuous inferno and expanded lighting

## Scope
- New `DragonBreathV12Continuity.class`: extra high-velocity narrow mouth-fired flames and pre-impact curl particles.
- `DragonBreathEffects.class`: one client-only invocation added after the preserved V5 emitter.
- `DragonBreathV10Sprites.class`: more frequent middle-speed curling transitions, reliable rounded bloom at impact, keep V11 firebolt orientation.
- `DragonBreathLdlLighting.class` and two nested classes: up to 9 reusable light anchors instead of 6. Five stream anchors along the advancing front; no torches or placed blocks.

## Unchanged
- V5 damage pulses / world hazards and server combat code
- 2x dragon growth-stage sizes, rendering, hitboxes, collision, attack code
- V5 round fire and V10 elongated texture PNGs
- Existing original client plume physics and V11 90-degree alignment fix
- LambDynamicLights optional client initializer / bridge

## Limitations
- This is still the vanilla/NeoForge particle renderer, not Photon2-native connected geometry.
- Actual rendering and dynamic-light shader compatibility must be tested in Minecraft.
