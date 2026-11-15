REALMFORGE V19 — JAGGED SEA DRAGON LIGHTNING AND GROUND ARC AUDIO
==================================================================

REQUIRES: Minecraft 1.21.1 NeoForge, EXACT V18 Realmforge build.
Input: realmforge-1.6.2-dragonborn.18-sea-lightning-visibility-v18.jar
Input SHA256: A33B7AF6F08154AB338F25CB68CD0B0BDDC580BE80F43EC5EEE919FFE4643861

HOW TO INSTALL
1. Extract all ZIP contents to a folder.
2. Copy your V18 JAR (realmforge-1.6.2-dragonborn.18-sea-lightning-visibility-v18.jar) into that folder.
3. Double-click APPLY_PATCH.bat.
4. Copy the generated realmforge-1.6.2-dragonborn.18-sea-lightning-v19.jar into your Minecraft mods folder.
5. Remove V18: do NOT install both.
6. Back up your world and match the mod version on multiplayer server/client.

WHAT V19 CHANGES
- Sea dragon central lightning is thin, irregularly jagged, and forked.
- Keeps an instant mouth-to-impact path, not a traveling particle jet.
- Reduces V18's broad full-length fallback particles so bolt no longer looks like a solid beam.
- Replaces big blue sparkly ground decal with connected crawling electric arcs.
- Suppresses vanilla ELECTRIC_SPARK particles in STORM ground hazards only.
- Uses your supplied thunder as the dragon lightning-breath attack sound.
- Uses your supplied electrocution clip at the charged ground, with per-area cooldown to avoid sound stacking.
- Audio is mono OGG so 3D positional attenuation functions correctly.
- Preserves fire and poison visuals, 3x dragon sizes, all damage/range/ground-shock effects.

LIMITATIONS
This is a bytecode-and-assets patch with offline structural tests. It has NOT been
run in a Minecraft client, so visual presentation, audio level, and mod compatibility
still require live testing. Ground arcs follow the existing impact area and may still
need adjustment to fit complex terrain height changes.

AUDIO SOURCE
Thunder and electrocute assets are supplied by the user; license/redistribution
status of those clips has not been independently verified.
