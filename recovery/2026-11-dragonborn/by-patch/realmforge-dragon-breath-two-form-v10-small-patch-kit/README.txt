REALMFORGE DRAGON BREATH V10 - TWO-FORM FIRE
==========================================

WHAT THIS DOES
The V5 / V9 rounded flame particles and transparency are retained.
High-speed airborne flames use the new long firebolt images, automatically
rotated toward their actual velocity relative to the camera.
When fire reaches blocks, the original round impact flames remain, with
additional mushroom-bloom and rolling ground-fire sprites.
The transition, ember and smoke textures are also installed.

This release uses Minecraft's existing particle renderer, NOT the Photon2
Beam/AraTrail backend. It requires no Photon2 dependency. Photon2-native
connected geometry would be a separate future integration.

V9 2x dragons, matching hitboxes, V5 impact timing and LambDynamicLights
integration are unchanged.

INSTALL (WINDOWS)
1. Extract the zip file.
2. Place realmforge-1.6.2-dragonborn.18-v5-particles-2x-dynamic-light-v9.jar into the extracted folder next to APPLY_PATCH.bat.
3. Double-click APPLY_PATCH.bat.
4. It creates realmforge-1.6.2-dragonborn.18-two-form-breath-v10.jar.
5. Back up your world and existing mod. Remove V9 and install only V10.
6. On multiplayer, install matching Realmforge on server and all clients.

This kit REQUIRES exactly the V9 file, verified by SHA256:
9A1B5356D7611621C15C6BA3B13C3EB7897CF577E1A6D1B880F0934D178C0ECF

The source code and bytecode patcher in developer_source are provided for
maintenance and tests. They are not runtime dependencies or part of the JAR.

LIMITATIONS
* Gameplay rendering and FPS are not verified without Minecraft.
* Entity-specific collision bloom is not a new damage/hit detector; existing
  combat still applies, and new impact visuals are focused on block collisions.
* The dynamic lighting bridge remains optional and needs a supported installed
  client lighting mod; merely having V10 does not guarantee shader light response.
