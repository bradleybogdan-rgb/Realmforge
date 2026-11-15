REALMFORGE 1.6.2 DRAGON BREATH V4 -- FLOW AND BLENDING PATCH

Windows instructions:
1. Extract this ZIP completely (right-click > Extract All).
2. COPY exactly one of these JARs to the extracted folder beside APPLY_PATCH.bat:
   - realmforge-1.6.2-dragonborn.18-firebreath-core-v3.jar (preferred)
   - realmforge-1.6.2-dragonborn.18-firebreath-fx-patch-v2.jar
   - realmforge-1.6.2-dragonborn.18.jar
3. Double-click APPLY_PATCH.bat. The script validates the input and patch entries.
4. It generates: realmforge-1.6.2-dragonborn.18-firebreath-flow-v4.jar
5. Back up the existing Realmforge mod, remove the old JAR from your mods
   folder, and put in the new V4 JAR. Never install two Realmforge versions.
6. Launch NeoForge Minecraft 1.21.1, test the effect, and monitor FPS.

Effects:
- Main particles are emitted from the mouth at ~2.35–3.85 blocks/tick.
- 3 offset gold core streams, 2 orange streams, 2 thinner red edge streams.
- Independent per-lane emission rates and sub-tick positional jitter.
- Longer-lasting high-speed particles; independent falling embers.
- Softer alpha edges on all 6 existing fire/plume sprite textures.
- Existing ground impacts, fire hazard duration, damage and non-fire breaths preserved.
- The current custom particles use alpha blending, not a new additive render pass.

This is a binary patch of the user's matching compiled mod version. It has been
checked with headless Java tests and ZIP integrity only; no live Minecraft
rendering or full modpack compatibility test was possible here.
