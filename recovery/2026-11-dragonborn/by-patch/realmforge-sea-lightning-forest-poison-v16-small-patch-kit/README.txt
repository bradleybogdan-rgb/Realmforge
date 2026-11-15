REALMFORGE V16 - SEA DRAGON CHANNELED LIGHTNING & FOREST POISON
===========================================================

INPUT JAR: realmforge-1.6.2-dragonborn.18-elemental-breath-3x-v15.jar
OUTPUT JAR: realmforge-1.6.2-dragonborn.18-sea-lightning-forest-poison-v16.jar

WINDOWS INSTALL
1. Extract the ZIP fully.
2. Place the exact V15 JAR inside this extracted folder next to APPLY_PATCH.bat.
3. Double-click APPLY_PATCH.bat and confirm SUCCESS.
4. Move the generated V16 JAR into Minecraft's mods folder, replacing V15.
5. Do NOT load V15 and V16 together. Back up your world first.
6. For multiplayer, use the same V16 JAR on server and clients.

CHANGES
* Forest POISON breath: green gas colors, denser alpha on all 3 gas textures,
  larger persistent cloud; poison gameplay remains unchanged.
* Sea STORM breath: one instant connected lightning beam from mouth to raycast hit,
  thin cyan-white core + stronger blue corona, irregular re-forking arcs.
* Channel intensity ramps over 30 ticks, including server-side damage to 1.65x.
* Storm hitbox is narrow (within 2 blocks of beam axis) rather than a cone.
* Storm first hits are no longer delayed by the old 3.2 blocks/tick fire travel time.
* Storm impact uses a single central hit location, and electrified ground has
  a reused ground decal/arc visible up to 200 ticks alongside pre-existing
  server shock damage + movement slow.
* Lightning snap and sustained crack audio use vanilla lightning sound events.
* Dynamic lights are instantly distributed over mouth/entire beam/impact, with
  bright storm luminance and lingering electrified-ground light anchors.
* Fire visuals, dragon 3x scales/collision, 8-chunk detection and existing
  kingdom/attacks outside storm remain unchanged.

OPTIONAL LIGHTS: LambDynamicLights must be installed and enabled for actual
terrain illumination; shader pack rendering can vary.

VERIFICATION: headless unit tests and bytecode/JAR checks passed. No Minecraft
client test was available. This is a compiled candidate, NOT a gameplay-verified
release. If the game crashes, restore V15 and share the crash report.

SOURCE V15 SHA256: E3ACD5CDFA735185C0FB107EFDD376DACA5D3135A037C6795D8D5CEE99D69474
